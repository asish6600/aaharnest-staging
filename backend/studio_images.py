"""Admin Studio — product image pipeline routes (/api/studio/images)."""
import asyncio
import io
import uuid

from fastapi import APIRouter, Depends, File, Form, HTTPException, Request, UploadFile
from fastapi.responses import Response
from pydantic import BaseModel, Field

import image_pipeline as ip
import storage
from db import db
from studio_security import audit, now_iso, require_perm

router = APIRouter(prefix="/api/studio/images")
PERM = "products.manage"
_MAGIC = {"jpg": [b"\xff\xd8\xff"], "jpeg": [b"\xff\xd8\xff"], "png": [b"\x89PNG\r\n\x1a\n"], "webp": [b"RIFF"]}


def _who(staff):
    return staff.get("email") or staff.get("id")


async def _get(rec_id: str) -> dict:
    r = await db.product_images.find_one({"id": rec_id}, {"_id": 0})
    if not r:
        raise HTTPException(status_code=404, detail="Image not found.")
    return r


def _public(r: dict) -> dict:
    r.pop("original_path", None)
    if r.get("enhancement"):
        r["enhancement"] = {k: v for k, v in r["enhancement"].items() if k != "path"}
    return r


@router.get("")
async def list_images(status: str = "", product: str = "", page: int = 1, staff=Depends(require_perm(PERM))):
    q: dict = {}
    if status:
        q["status"] = {"$in": status.split(",")}
    if product:
        q["product_slugs"] = product
    total = await db.product_images.count_documents(q)
    rows = await db.product_images.find(q, {"_id": 0}).sort("updated_at", -1).skip((max(page, 1) - 1) * 24).limit(24).to_list(24)
    names = {p["slug"]: p["name"] async for p in db.products.find({"slug": {"$in": [s for r in rows for s in r["product_slugs"]]}}, {"_id": 0, "slug": 1, "name": 1})}
    for r in rows:
        r["product_names"] = [names.get(s, s) for s in r["product_slugs"]]
        _public(r)
    stats = {s["_id"]: s["n"] for s in await db.product_images.aggregate([{"$group": {"_id": "$status", "n": {"$sum": 1}}}]).to_list(20)}
    return {"items": rows, "total": total, "page": page, "page_size": 24, "stats": stats}


@router.get("/settings/watermark")
async def get_wm(staff=Depends(require_perm(PERM))):
    return await ip.watermark_config()


class WMIn(BaseModel):
    position: str = "bottom-right"
    scale: float = Field(default=1.0, ge=0.6, le=1.6)
    opacity: float = Field(default=0.72, ge=0.65, le=0.8)


@router.put("/settings/watermark")
async def set_wm(body: WMIn, request: Request, staff=Depends(require_perm(PERM))):
    if body.position not in ip.POSITIONS:
        raise HTTPException(status_code=400, detail="Unknown watermark position.")
    before = await ip.watermark_config()
    value = {**body.model_dump(), "version": int(before.get("version", 1)) + 1}
    await db.app_config.update_one({"key": "watermark"}, {"$set": {"value": value}}, upsert=True)
    await audit("images.watermark_config_updated", actor=staff, request=request, target_type="settings", target_id="watermark", before=before, after=value)
    return value


@router.post("/regenerate-watermarks")
async def regenerate_watermarks(request: Request, staff=Depends(require_perm(PERM))):
    """Re-render every published image with the current watermark — reuses the stored
    enhanced base, so no re-upload and no new AI cost. New versions await approval."""
    n = 0
    async for r in db.product_images.find({"published_version": {"$ne": None}, "status": {"$nin": ["queued", "processing"]}}, {"_id": 0, "id": 1}):
        await ip.enqueue(r["id"], "render", _who(staff))
        n += 1
    await audit("images.watermarks_regenerated", actor=staff, request=request, target_type="images", meta={"count": n})
    return {"queued": n}


@router.post("/backfill")
async def backfill(request: Request, staff=Depends(require_perm(PERM))):
    """Queue every existing catalogue image once (identical URLs shared by pack sizes are processed once)."""
    known = {r["source_url"] for r in await db.product_images.find({"source_url": {"$ne": None}}, {"_id": 0, "source_url": 1}).to_list(5000)}
    groups: dict = {}
    async for p in db.products.find({}, {"_id": 0, "slug": 1, "image": 1, "images": 1, "legacy_images": 1}):
        imgs = (p.get("legacy_images") or {}).get("images") or p.get("images") or ([p["image"]] if p.get("image") else [])
        for i, url in enumerate(imgs):
            if url and url not in known and not url.startswith("/api/files/aaharnest/img/"):
                groups.setdefault(url, {"slot": i, "slugs": []})["slugs"].append(p["slug"])
    for url, g in groups.items():
        rid = uuid.uuid4().hex
        await db.product_images.insert_one({
            "id": rid, "product_slugs": g["slugs"], "slot": g["slot"], "source": "catalogue", "source_url": url,
            "original_path": None, "uploaded_by": _who(staff), "created_at": now_iso(), "updated_at": now_iso(),
            "status": "queued", "queued_at": now_iso(), "job": {"kind": "full"}, "versions": [], "published_version": None,
            "history": [{"at": now_iso(), "by": _who(staff), "action": "queued from existing catalogue"}]})
    await audit("images.backfill_queued", actor=staff, request=request, target_type="images", meta={"count": len(groups)})
    return {"queued": len(groups)}


async def _validate(f: UploadFile) -> tuple[bytes, str]:
    from studio_ops import validate_upload
    data = await f.read()
    ext = validate_upload(f.filename, data, _MAGIC, 15)
    try:
        img = ip.open_image(data)
    except Exception:
        raise HTTPException(status_code=400, detail=f"'{f.filename}' is not a readable image.")
    if min(img.size) < ip.MIN_SIDE:
        raise HTTPException(status_code=400, detail=f"'{f.filename}' is too small ({img.width}×{img.height}px). Minimum {ip.MIN_SIDE}px.")
    return data, ext


async def _create(data: bytes, ext: str, filename: str, slugs: list[str], slot: int, staff, replaces: str | None = None) -> dict:
    img = ip.open_image(data)
    rid = uuid.uuid4().hex
    path = await asyncio.to_thread(ip._put_private, f"{ip.PRIVATE}/originals/{rid}.{ext}", data, storage.MIME_TYPES.get(ext, "image/jpeg"))
    rec = {
        "id": rid, "product_slugs": slugs, "slot": slot, "source": "upload", "source_url": None, "original_filename": filename,
        "original_path": path, "sha256": ip.sha256(data), "dhash": ip.dhash(img),
        "original_meta": {"width": img.width, "height": img.height, "bytes": len(data), "format": ext},
        "uploaded_by": _who(staff), "created_at": now_iso(), "updated_at": now_iso(), "replaces": replaces,
        "status": "queued", "queued_at": now_iso(), "job": {"kind": "full"}, "versions": [], "published_version": None,
        "history": [{"at": now_iso(), "by": _who(staff), "action": "uploaded"}],
    }
    await db.product_images.insert_one(dict(rec))
    return rec


async def _duplicates(data: bytes) -> list[dict]:
    h = ip.sha256(data)
    dh = ip.dhash(ip.open_image(data))
    out = []
    async for r in db.product_images.find({"status": {"$ne": "rejected"}, "dhash": {"$exists": True}}, {"_id": 0, "id": 1, "sha256": 1, "dhash": 1, "product_slugs": 1}):
        if r.get("sha256") == h:
            out.append({"id": r["id"], "products": r["product_slugs"], "match": "identical file"})
        elif r.get("dhash") and ip.hamming(r["dhash"], dh) <= 5:
            out.append({"id": r["id"], "products": r["product_slugs"], "match": "visually similar"})
    return out[:5]


@router.post("/upload")
async def upload(request: Request, product_slug: str = Form(...), allow_duplicate: bool = Form(False), as_primary: bool = Form(False),
                 files: list[UploadFile] = File(...), staff=Depends(require_perm(PERM))):
    """Single or bulk upload; every file automatically enters the pipeline."""
    p = await db.products.find_one({"slug": product_slug}, {"_id": 0, "slug": 1, "images": 1, "legacy_images": 1})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found.")
    if len(files) > 20:
        raise HTTPException(status_code=400, detail="Upload up to 20 images at a time.")
    used = [r.get("slot", 0) async for r in db.product_images.find({"product_slugs": product_slug}, {"_id": 0, "slot": 1})]
    next_slot = max(used + [len((p.get("legacy_images") or {}).get("images") or p.get("images") or []) - 1]) + 1
    results = []
    for f in files:
        try:
            data, ext = await _validate(f)
        except HTTPException as e:
            results.append({"file": f.filename, "status": "invalid", "detail": e.detail})
            continue
        dups = await _duplicates(data)
        if dups and not allow_duplicate:
            results.append({"file": f.filename, "status": "duplicate", "duplicates": dups})
            continue
        rec = await _create(data, ext, f.filename, [product_slug], 0 if as_primary and not results else next_slot, staff)
        if not (as_primary and not results):
            next_slot += 1
        results.append({"file": f.filename, "status": "queued", "id": rec["id"]})
        await audit("images.uploaded", actor=staff, request=request, target_type="product", target_id=product_slug,
                    meta={"image_id": rec["id"], "sha256": rec["sha256"], "original": rec["original_path"]})
    return {"results": results}


@router.get("/{rec_id}")
async def detail(rec_id: str, staff=Depends(require_perm(PERM))):
    r = await _get(rec_id)
    r["has_enhanced"] = bool((r.get("enhancement") or {}).get("path"))
    names = {p["slug"]: p["name"] async for p in db.products.find({"slug": {"$in": r["product_slugs"]}}, {"_id": 0, "slug": 1, "name": 1})}
    r["product_names"] = [names.get(s, s) for s in r["product_slugs"]]
    return _public(r)


@router.get("/{rec_id}/file/{kind}")
async def private_file(rec_id: str, kind: str, staff=Depends(require_perm(PERM))):
    """Originals and enhanced bases are private — only signed-in catalogue staff can view them."""
    r = await _get(rec_id)
    path = r.get("original_path") if kind == "original" else (r.get("enhancement") or {}).get("path") if kind == "enhanced" else None
    if not path:
        raise HTTPException(status_code=404, detail="Not available yet.")
    data, ctype = await asyncio.to_thread(storage.get_object, path)
    return Response(content=data, media_type=ctype, headers={"Cache-Control": "private, no-store"})


class VersionIn(BaseModel):
    version: int | None = None
    reason: str = Field(default="", max_length=300)


@router.post("/{rec_id}/approve")
async def approve(rec_id: str, body: VersionIn, request: Request, staff=Depends(require_perm(PERM))):
    r = await _get(rec_id)
    n = body.version or r.get("current_version")
    v = next((v for v in r.get("versions") or [] if v["n"] == n), None)
    if not v or r["status"] in ("queued", "processing"):
        raise HTTPException(status_code=409, detail="This image has no finished version to approve.")
    for x in r["versions"]:
        if x["status"] == "approved" and x["n"] != n:
            x["status"] = "superseded"
    v["status"] = "approved"
    await db.product_images.update_one({"id": rec_id}, {"$set": {
        "versions": r["versions"], "published_version": n, "status": "published", "approved_by": _who(staff),
        "approved_at": now_iso(), "published_at": now_iso()}})
    # anything else in this gallery slot (incl. a replaced image) stops being published
    others = {"product_slugs": {"$in": r["product_slugs"]}, "slot": r.get("slot", 0), "id": {"$ne": rec_id}, "published_version": {"$ne": None}}
    await db.product_images.update_many(others, {"$set": {"published_version": None, "status": "superseded"}})
    for s in r["product_slugs"]:
        await ip.rebuild_gallery(s)
    await ip._log(rec_id, "approved & published", by=_who(staff), version=n)
    await audit("images.published", actor=staff, request=request, target_type="product", target_id=",".join(r["product_slugs"]),
                meta={"image_id": rec_id, "version": n, "enhancement": v["enhancement_version"], "watermark": v["watermark_version"]})
    return {"ok": True, "published_version": n}


@router.post("/{rec_id}/reject")
async def reject(rec_id: str, body: VersionIn, request: Request, staff=Depends(require_perm(PERM))):
    r = await _get(rec_id)
    was_published = r.get("published_version") is not None
    await db.product_images.update_one({"id": rec_id}, {"$set": {"status": "rejected", "published_version": None, "reject_reason": body.reason}})
    if was_published:
        for s in r["product_slugs"]:
            await ip.rebuild_gallery(s)  # falls back to the previous/legacy image for this slot
    await ip._log(rec_id, "rejected", by=_who(staff), reason=body.reason)
    await audit("images.rejected", actor=staff, request=request, target_type="image", target_id=rec_id, meta={"reason": body.reason})
    return {"ok": True}


async def _requeue(rec_id: str, kind: str, request: Request, staff, **wm):
    r = await _get(rec_id)
    if r["status"] in ("queued", "processing"):
        raise HTTPException(status_code=409, detail="This image is already being processed.")
    if not r.get("original_path") and kind != "full":
        raise HTTPException(status_code=409, detail="The original hasn't been stored yet.")
    if wm:
        await db.product_images.update_one({"id": rec_id}, {"$set": {"wm_override": wm}})
    keep = "published" if r.get("published_version") else None
    await ip.enqueue(rec_id, kind, _who(staff))
    if keep:  # stays live on its approved version while the new one is prepared
        await db.product_images.update_one({"id": rec_id}, {"$set": {"was_published": True}})
    await audit(f"images.{kind}_requested", actor=staff, request=request, target_type="image", target_id=rec_id, meta=wm or None)
    return {"ok": True, "queued": kind}


@router.post("/{rec_id}/regenerate")
async def regenerate(rec_id: str, request: Request, staff=Depends(require_perm(PERM))):
    return await _requeue(rec_id, "regenerate", request, staff)


@router.post("/{rec_id}/restore-original")
async def restore_original(rec_id: str, request: Request, staff=Depends(require_perm(PERM))):
    """Original photo + watermark, no enhancement (also the manual fallback after a failure)."""
    return await _requeue(rec_id, "original", request, staff)


class WMOverride(BaseModel):
    position: str = "bottom-right"
    scale: float = Field(default=1.0, ge=0.6, le=1.6)


@router.post("/{rec_id}/watermark")
async def adjust_watermark(rec_id: str, body: WMOverride, request: Request, staff=Depends(require_perm(PERM))):
    if body.position not in ip.POSITIONS:
        raise HTTPException(status_code=400, detail="Unknown watermark position.")
    return await _requeue(rec_id, "render", request, staff, position=body.position, scale=body.scale)


@router.post("/{rec_id}/retry")
async def retry(rec_id: str, request: Request, staff=Depends(require_perm(PERM))):
    return await _requeue(rec_id, "full", request, staff)


@router.post("/{rec_id}/replace")
async def replace(rec_id: str, request: Request, file: UploadFile = File(...), staff=Depends(require_perm(PERM))):
    """New photo for the same gallery slot. The current image stays live until the new one is approved."""
    r = await _get(rec_id)
    data, ext = await _validate(file)
    rec = await _create(data, ext, file.filename, r["product_slugs"], r.get("slot", 0), staff, replaces=rec_id)
    await audit("images.replacement_uploaded", actor=staff, request=request, target_type="image", target_id=rec_id, meta={"new_image_id": rec["id"]})
    return {"id": rec["id"]}
