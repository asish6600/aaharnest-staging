"""Import the AaharNest branded product photography (one unique photo per product/SKU).

Source photos are vendored in backend/assets/brand_photos/<product-id>.webp so they ship
with the code and the import is reproducible on the VPS. For each product this script:

  1. builds square (160/400/800/1200 WebP + 400/800 AVIF + 1200 JPEG) and landscape
     (1200x675 WebP) derivatives with the existing image_pipeline helpers, stored through
     storage.put_object (local disk or S3, whatever STORAGE_BACKEND says);
  2. verifies every derivative reads back from storage;
  3. records it in product_images (source "brand-photo-2026", slot 0) and publishes it with
     the same supersede + rebuild_gallery flow Studio's approve endpoint uses. The previous
     image stays in products.legacy_images (fallback) and on disk - nothing is deleted;
  4. writes memory/product_image_mapping.md + backend/assets/brand_photos/mapping.json.

Usage (from backend/):
  python scripts/import_brand_photos.py fetch     # one-off: download generated photos into assets/brand_photos
  python scripts/import_brand_photos.py import    # build derivatives, verify, publish, write report (idempotent)
  python scripts/import_brand_photos.py rollback  # restore every product's legacy image
"""
import asyncio
import io
import json
import sys
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from dotenv import load_dotenv  # noqa: E402

load_dotenv(Path(__file__).resolve().parents[1] / ".env")

import requests  # noqa: E402
from PIL import Image  # noqa: E402

import image_pipeline as ip  # noqa: E402
import storage  # noqa: E402
from db import db  # noqa: E402
from studio_security import now_iso  # noqa: E402

HERE = Path(__file__).resolve().parents[1] / "assets" / "brand_photos"
TSV = HERE / "generated.tsv"
GEN_BASE = "https://static.prod-images.emergentagent.com/jobs/f77636e1-2841-4421-a3d2-31424d01ba0a/images/"
SOURCE = "brand-photo-2026"
REPORT = Path(__file__).resolve().parents[2] / "memory" / "product_image_mapping.md"


def _rows() -> list[tuple[str, str]]:
    return [tuple(line.split("\t")) for line in TSV.read_text().splitlines() if line.strip()]


def fetch():
    for slug, h in _rows():
        out = HERE / f"{slug}.webp"
        if out.exists():
            continue
        r = requests.get(f"{GEN_BASE}{h}.jpeg", timeout=60)
        r.raise_for_status()
        Image.open(io.BytesIO(r.content)).convert("RGB").save(out, "WEBP", quality=90, method=6)
        print("fetched", slug)


def _derivatives(img: Image.Image, rid: str) -> dict:
    urls = {}
    jobs = [(k, ip.square_canvas(img, s)) for k, s in ip.SQUARE.items()] + [("l1200", ip.landscape_canvas(img))]
    for name, canvas in jobs:
        fmts = ["webp"] + (["avif"] if name in ip.AVIF_SIZES else []) + (["jpg"] if name == "1200" else [])
        for f in fmts:
            path = f"{storage.APP_NAME}/img/{rid}/v1/{name}.{f}"
            res = storage.put_object(path, ip._encode(canvas, f), ip.MIME[f])
            stored = res.get("path", path)
            data, _ = storage.get_object(stored)  # verify read-back
            if not data:
                raise RuntimeError(f"verify failed for {stored}")
            urls[f"{name}_{f}"] = f"/api/files/{stored}"
    return urls


async def do_import():
    rows = _rows()
    report = []
    for slug, _h in rows:
        p = await db.products.find_one({"slug": slug}, {"_id": 0, "id": 1, "name": 1, "pack_size": 1, "image": 1, "legacy_images": 1})
        if not p:
            report.append({"id": slug, "name": "?", "old": "", "new": "", "status": "Failed - product not found"})
            continue
        old = (p.get("legacy_images") or {}).get("image") or p.get("image")
        src = HERE / f"{slug}.webp"
        existing = await db.product_images.find_one({"source": SOURCE, "product_slugs": slug, "published_version": 1}, {"_id": 0})
        if existing:
            d = existing["versions"][0]["derivatives"]
        else:
            if not src.exists():
                report.append({"id": p["id"], "name": p["name"], "old": old, "new": "", "status": "Pending - source photo missing"})
                continue
            raw = src.read_bytes()
            img = ip.open_image(raw)
            rid = uuid.uuid4().hex
            orig_path = storage.put_object(f"{ip.PRIVATE}/originals/{rid}.webp", raw, "image/webp").get("path")
            d = await asyncio.to_thread(_derivatives, img, rid)
            q = ip.quality_checks(img)
            ts = now_iso()
            await db.product_images.update_many(
                {"product_slugs": slug, "slot": 0, "published_version": {"$ne": None}},
                {"$set": {"published_version": None, "status": "superseded"}})
            await db.product_images.insert_one({
                "id": rid, "product_slugs": [slug], "slot": 0, "source": SOURCE, "source_url": f"assets/brand_photos/{slug}.webp",
                "original_path": orig_path, "sha256": ip.sha256(raw), "dhash": ip.dhash(img),
                "original_meta": {"width": img.width, "height": img.height, "bytes": len(raw), "format": "webp"},
                "uploaded_by": "brand-photo-import", "created_at": ts, "updated_at": ts, "status": "published",
                "current_version": 1, "published_version": 1, "approved_by": "brand-photo-import", "approved_at": ts, "published_at": ts,
                "enhancement": {"mode": "original", "version": "none"}, "flags": [], "job": None,
                "versions": [{"n": 1, "created_at": ts, "kind": "original", "enhancement_mode": "original", "enhancement_version": "none",
                              "watermark_version": None, "watermark": None, "derivatives": d,
                              "quality": q, "status": "approved"}],
                "history": [{"at": ts, "by": "brand-photo-import", "action": "imported branded photo, verified & published"}]})
        await ip.rebuild_gallery(slug)
        after = await db.products.find_one({"slug": slug}, {"_id": 0, "image": 1})
        ok = after and after.get("image") == d["800_webp"]
        report.append({"id": p["id"], "name": f"{p['name']} ({p.get('pack_size')})", "old": old, "new": d["800_webp"],
                       "status": "Verified" if ok else "Uploaded - gallery not updated"})
        print(report[-1]["status"], slug)
    await _remap_tiles()
    _write_report(report)


async def _remap_tiles():
    """Category tiles and campaign banners reuse product photos: point every reference to an old
    product image at the new photo of the same product (landscape crop for banners). The previous
    value is kept in legacy_image_refs."""
    old2new = {}
    async for p in db.products.find({"legacy_images": {"$ne": None}, "image_set.0": {"$ne": None}},
                                    {"_id": 0, "legacy_images": 1, "image": 1, "image_set": 1, "variant_primary": 1}):
        old = p["legacy_images"].get("image")
        if old and (old not in old2new or p.get("variant_primary")):
            old2new[old] = (p["image"], p["image_set"][0].get("l1200_webp") or p["image"])
    for col in ("categories", "campaigns"):
        async for d in db[col].find({}):
            sets, refs = {}, dict(d.get("legacy_image_refs") or {})
            for k, v in d.items():
                if isinstance(v, str) and v in old2new:
                    sets[k] = old2new[v][1] if ("banner" in k or "hero" in k) else old2new[v][0]
                    refs[k] = v
            if sets:
                await db[col].update_one({"_id": d["_id"]}, {"$set": {**sets, "legacy_image_refs": refs}})
                print("remapped", col, d.get("slug") or d.get("name") or d["_id"], list(sets))


def _write_report(rows):
    (HERE / "mapping.json").write_text(json.dumps(rows, indent=1))
    lines = ["# Product image mapping - AaharNest branded photography", "",
             f"Generated {now_iso()} by backend/scripts/import_brand_photos.py. Old images are kept in "
             "products.legacy_images and on disk (fallback / rollback).", "",
             f"Total: {len(rows)} | Verified: {sum(r['status'] == 'Verified' for r in rows)}", "",
             "| Product ID | Product Name | Old Image | New Image | Status |", "|---|---|---|---|---|"]
    lines += [f"| {r['id']} | {r['name']} | {r['old']} | {r['new']} | {r['status']} |" for r in rows]
    REPORT.parent.mkdir(exist_ok=True)
    REPORT.write_text("\n".join(lines) + "\n")
    print("report:", REPORT)


async def rollback():
    async for p in db.products.find({"legacy_images": {"$ne": None}}, {"_id": 0, "slug": 1, "legacy_images": 1}):
        await db.product_images.update_many({"source": SOURCE, "product_slugs": p["slug"]},
                                            {"$set": {"published_version": None, "status": "superseded"}})
        lg = p["legacy_images"]
        await db.products.update_one({"slug": p["slug"]}, {"$set": {"image": lg["image"], "images": lg["images"], "image_set": [None] * len(lg["images"])}})
        print("restored", p["slug"])
    for col in ("categories", "campaigns"):
        async for d in db[col].find({"legacy_image_refs": {"$ne": None}}):
            await db[col].update_one({"_id": d["_id"]}, {"$set": d["legacy_image_refs"], "$unset": {"legacy_image_refs": ""}})


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "import"
    if cmd == "fetch":
        fetch()
    elif cmd == "rollback":
        asyncio.run(rollback())
    else:
        asyncio.run(do_import())
