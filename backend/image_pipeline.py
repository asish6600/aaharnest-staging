"""Central AaharNest product-image pipeline.

upload/backfill → private original → enhancement (AI with safety checks, or
classic correction fallback) → quality checks → square/landscape derivatives
with a composited AaharNest watermark (WebP + AVIF + JPEG) → admin review →
publish. Originals are never overwritten; nothing is published without approval.
"""
import asyncio
import base64
import hashlib
import io
import logging
import os
import uuid

import numpy as np
import requests
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont, ImageOps, ImageStat

import storage
from db import db
from studio_security import now_iso

logger = logging.getLogger("aaharnest.images")

ENH_AI_VERSION = "ai-workersai-v1"  # cached "ai-gemini-v1" bases from the old build stay valid (see LEGACY_AI_VERSIONS)
LEGACY_AI_VERSIONS = ("ai-gemini-v1",)
ENH_CLASSIC_VERSION = "classic-v1"
SQUARE = {"1200": 1200, "800": 800, "400": 400, "160": 160}
AVIF_SIZES = ("800", "400")
WM_DEFAULT = {"position": "bottom-right", "scale": 1.0, "opacity": 0.72, "version": 1}
POSITIONS = ("bottom-right", "bottom-left", "top-right", "top-left")
MIN_SIDE, WARN_SIDE = 300, 800
_HERE = os.path.dirname(__file__)
LOGO = os.path.join(_HERE, "assets", "aaharnest-mark.png")
FONT = "/usr/share/fonts/truetype/freefont/FreeSerifBold.ttf"
PRIVATE = f"{storage.APP_NAME}/private"


# ------------------------------------------------------------------ helpers
def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def dhash(img: Image.Image) -> str:
    g = img.convert("L").resize((9, 8), Image.LANCZOS)
    a = np.asarray(g, dtype=np.int16)
    bits = (a[:, 1:] > a[:, :-1]).flatten()
    return "%016x" % int("".join("1" if b else "0" for b in bits), 2)


def hamming(a: str, b: str) -> int:
    return bin(int(a, 16) ^ int(b, 16)).count("1")


def open_image(data: bytes) -> Image.Image:
    im = Image.open(io.BytesIO(data))
    im.verify()
    im = Image.open(io.BytesIO(data))
    im = ImageOps.exif_transpose(im)  # honour camera rotation, then EXIF is dropped on re-encode
    if im.mode in ("RGBA", "LA", "P"):
        im = im.convert("RGBA")
        bg = Image.new("RGB", im.size, (255, 255, 255))
        bg.paste(im, mask=im.split()[-1])
        return bg
    return im.convert("RGB")


def blur_score(img: Image.Image) -> float:
    g = img.convert("L")
    g.thumbnail((512, 512))
    return float(np.asarray(g.filter(ImageFilter.FIND_EDGES), dtype=np.float32).var())


def quality_checks(img: Image.Image) -> dict:
    w, h = img.size
    flags = []
    if min(w, h) < WARN_SIDE:
        flags.append(f"Low resolution ({w}×{h}px) — {WARN_SIDE}px or more recommended")
    ratio = w / h
    if ratio < 0.6 or ratio > 1.8:
        flags.append(f"Unusual aspect ratio ({ratio:.2f}) — product will be padded to a square")
    b = blur_score(img)
    if b < 60:
        flags.append("Image looks blurry or soft")
    return {"width": w, "height": h, "aspect": round(ratio, 3), "sharpness": round(b, 1), "flags": flags}


# ------------------------------------------------------------------ enhancement
def classic_enhance(img: Image.Image) -> Image.Image:
    """Deterministic, conservative: limited gray-world white balance, gentle
    contrast/brightness, light unsharp mask. Never redraws pixels."""
    arr = np.asarray(img, dtype=np.float32)
    means = arr.reshape(-1, 3).mean(0)
    gains = np.clip(means.mean() / np.maximum(means, 1), 0.93, 1.07)
    arr = np.clip(arr * gains, 0, 255).astype(np.uint8)
    out = Image.fromarray(arr)
    lum = ImageStat.Stat(out.convert("L")).mean[0]
    if lum < 110:
        out = ImageEnhance.Brightness(out).enhance(min(1.12, 120 / max(lum, 1)))
    out = ImageEnhance.Contrast(out).enhance(1.05)
    return out.filter(ImageFilter.UnsharpMask(radius=1.2, percent=45, threshold=3))


def structural_check(orig: Image.Image, enh: Image.Image) -> dict:
    """Reject AI output that moved, added or removed content, or shifted colour."""
    ar_o, ar_e = orig.width / orig.height, enh.width / enh.height
    if abs(ar_o - ar_e) / ar_o > 0.03:
        return {"ok": False, "reason": "AI changed the framing/aspect ratio", "corr": None, "shift": None}
    a = orig.convert("L").resize((256, 256)).filter(ImageFilter.FIND_EDGES)
    b = enh.convert("L").resize((256, 256)).filter(ImageFilter.FIND_EDGES)
    x, y = np.asarray(a, dtype=np.float32).ravel(), np.asarray(b, dtype=np.float32).ravel()
    corr = float(np.corrcoef(x, y)[0, 1]) if x.std() and y.std() else 0.0
    co = np.asarray(orig.resize((64, 64)), dtype=np.float32).reshape(-1, 3).mean(0)
    ce = np.asarray(enh.resize((64, 64)), dtype=np.float32).reshape(-1, 3).mean(0)
    shift = float(np.abs(co - ce).max())
    ok = corr >= 0.72 and shift <= 28
    reason = None if ok else ("AI altered product details" if corr < 0.72 else "AI shifted product colours")
    return {"ok": ok, "reason": reason, "corr": round(corr, 3), "shift": round(shift, 1)}


AI_PROMPT = (
    "Retouch this real product photograph very conservatively, like a careful photo editor. "
    "Only correct exposure, brightness, contrast and white balance, reduce noise and apply light sharpening. "
    "Do NOT redraw, replace, add, remove or move anything. Keep the product, packaging shape and size, every printed "
    "label, word, number, weight, logo and certification mark exactly as they are. Keep the same colours (no "
    "stylising), the same background, composition, framing and aspect ratio. Return only the corrected photo."
)


async def ai_enhance(img: Image.Image, rec_id: str) -> Image.Image:
    """Conservative retouch through the configured image provider (Cloudflare Workers AI).

    The result is never trusted on its own: process() runs structural_check() against the
    original and discards anything that moved, added, removed or recoloured content.
    Raises when the provider is unavailable → deterministic classic correction is used.
    """
    import ai_provider
    if not ai_provider.image_enabled():
        raise ai_provider.AIUnavailable("AI image provider not configured")
    src = img.copy()
    src.thumbnail((508, 508))  # Workers AI FLUX.2 reference inputs must be < 512×512
    buf = io.BytesIO()
    src.save(buf, "JPEG", quality=92)
    data = await asyncio.wait_for(ai_provider.edit_image(buf.getvalue(), AI_PROMPT, img.width, img.height), timeout=180)
    out = Image.open(io.BytesIO(data)).convert("RGB")
    return out


# ------------------------------------------------------------------ watermark + derivatives
def _edge_color(img: Image.Image) -> tuple:
    a = np.asarray(img.resize((64, 64)), dtype=np.uint8)
    border = np.concatenate([a[0], a[-1], a[:, 0], a[:, -1]])
    return tuple(int(v) for v in np.median(border, axis=0))


def _fit(img: Image.Image, w: int, h: int) -> Image.Image:
    """Contain inside w×h. Gentle upscaling (≤1.5×, Lanczos) instead of padding small photos."""
    s = min(w / img.width, h / img.height)
    s = min(s, 1.5)
    return img.resize((max(1, round(img.width * s)), max(1, round(img.height * s))), Image.LANCZOS)


def square_canvas(img: Image.Image, side: int) -> Image.Image:
    """Contain (never crop or stretch) the photo on a square canvas padded with its own edge colour."""
    canvas = Image.new("RGB", (side, side), _edge_color(img))
    im = _fit(img, side, side)
    canvas.paste(im, ((side - im.width) // 2, (side - im.height) // 2))
    return canvas


def landscape_canvas(img: Image.Image, w=1200, h=675) -> Image.Image:
    canvas = Image.new("RGB", (w, h), _edge_color(img))
    im = _fit(img, w, h)
    canvas.paste(im, ((w - im.width) // 2, (h - im.height) // 2))
    return canvas


def apply_watermark(img: Image.Image, cfg: dict) -> tuple[Image.Image, dict]:
    W, H = img.size
    scale = max(0.6, min(1.6, float(cfg.get("scale", 1.0))))
    opacity = max(0.65, min(0.8, float(cfg.get("opacity", 0.72))))
    pos = cfg.get("position") if cfg.get("position") in POSITIONS else "bottom-right"
    mark_h = max(10, int(min(W, H) * 0.052 * scale))
    font = ImageFont.truetype(FONT, max(8, int(mark_h * 0.78)))
    text = "AaharNest"
    tw = int(font.getlength(text))
    gap = max(3, mark_h // 4)
    pad = max(3, mark_h // 3)
    bw, bh = mark_h + gap + tw + pad * 2, mark_h + pad * 2
    margin = int(min(W, H) * 0.035)
    x = W - bw - margin if pos.endswith("right") else margin
    y = H - bh - margin if pos.startswith("bottom") else margin
    region = img.crop((x, y, x + bw, y + bh)).convert("L")
    lum, std = ImageStat.Stat(region).mean[0], ImageStat.Stat(region).stddev[0]
    light = lum >= 140
    color = (23, 75, 54) if light else (255, 255, 255)
    backing = std > 42 or 110 < lum < 160
    layer = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    if backing:
        d.rounded_rectangle((0, 0, bw - 1, bh - 1), radius=bh // 2,
                            fill=(255, 255, 255, 120) if light else (7, 40, 28, 110))
    logo = Image.open(LOGO).convert("RGBA").resize((mark_h, mark_h), Image.LANCZOS)
    layer.alpha_composite(logo, (pad, pad))
    d.text((pad + mark_h + gap, pad + mark_h / 2), text, font=font, fill=color + (255,), anchor="lm")
    alpha = layer.split()[-1].point(lambda v: int(v * opacity))
    layer.putalpha(alpha)
    out = img.convert("RGBA")
    out.alpha_composite(layer, (x, y))
    # visibility: contrast of text colour vs background (WCAG-style luminance ratio)
    bg_l = (lum / 255) ** 2.2
    fg_l = (color[0] * 0.2126 + color[1] * 0.7152 + color[2] * 0.0722) / 255
    fg_l = fg_l ** 2.2
    ratio = (max(bg_l, fg_l) + 0.05) / (min(bg_l, fg_l) + 0.05)
    return out.convert("RGB"), {"position": pos, "scale": scale, "opacity": opacity, "backing": backing,
                                "contrast": round(ratio, 2), "visible": ratio >= 2.2 or backing}


def _encode(img: Image.Image, fmt: str) -> bytes:
    buf = io.BytesIO()
    if fmt == "webp":
        img.save(buf, "WEBP", quality=80, method=5)
    elif fmt == "avif":
        img.save(buf, "AVIF", quality=55)
    else:
        img.save(buf, "JPEG", quality=85, optimize=True, progressive=True)
    return buf.getvalue()


MIME = {"webp": "image/webp", "avif": "image/avif", "jpg": "image/jpeg"}


def render_derivatives(base: Image.Image, cfg: dict, rec_id: str, n: int) -> tuple[dict, dict]:
    """Returns ({name: url}, watermark info). Every published derivative carries the watermark."""
    urls, wm_info = {}, None
    jobs = [(k, square_canvas(base, s)) for k, s in SQUARE.items()] + [("l1200", landscape_canvas(base))]
    for name, canvas in jobs:
        marked, info = apply_watermark(canvas, cfg)
        if name == "1200":
            wm_info = info
        fmts = ["webp"] + (["avif"] if name in AVIF_SIZES else []) + (["jpg"] if name == "1200" else [])
        for f in fmts:
            path = f"{storage.APP_NAME}/img/{rec_id}/v{n}/{name}.{f}"
            res = storage.put_object(path, _encode(marked, f), MIME[f])
            urls[f"{name}_{f}"] = f"/api/files/{res.get('path', path)}"
    return urls, wm_info


# ------------------------------------------------------------------ config
async def watermark_config() -> dict:
    doc = await db.app_config.find_one({"key": "watermark"}, {"_id": 0}) or {}
    return {**WM_DEFAULT, **(doc.get("value") or {})}


def _put_private(path: str, data: bytes, ctype: str) -> str:
    return storage.put_object(path, data, ctype).get("path", path)


def _get(path: str) -> bytes:
    return storage.get_object(path)[0]


# ------------------------------------------------------------------ worker
async def _log(rec_id: str, action: str, by: str = "system", **extra):
    await db.product_images.update_one({"id": rec_id}, {"$push": {"history": {"at": now_iso(), "by": by, "action": action, **extra}},
                                                         "$set": {"updated_at": now_iso()}})


async def process(rec: dict):
    rec_id, job = rec["id"], rec.get("job") or {"kind": "full"}
    kind = job.get("kind", "full")
    # 1) original (download catalogue images on first run; never overwritten afterwards)
    if not rec.get("original_path"):
        if rec["source_url"].startswith("/api/files/"):
            data = (await asyncio.to_thread(storage.get_object, rec["source_url"][len("/api/files/"):]))[0]
        elif rec["source_url"].startswith("/api/media/"):
            import media
            data = await asyncio.to_thread(media.read, rec["source_url"][len("/api/media/"):])
        else:
            r = await asyncio.to_thread(requests.get, rec["source_url"], timeout=60)
            r.raise_for_status()
            data = r.content
        ext = "png" if data[:4] == b"\x89PNG" else "jpg"
        path = await asyncio.to_thread(_put_private, f"{PRIVATE}/originals/{rec_id}.{ext}", data, "image/png" if ext == "png" else "image/jpeg")
        img = open_image(data)
        await db.product_images.update_one({"id": rec_id}, {"$set": {
            "original_path": path, "sha256": sha256(data), "dhash": dhash(img),
            "original_meta": {"width": img.width, "height": img.height, "bytes": len(data), "format": ext}}})
        rec = await db.product_images.find_one({"id": rec_id}, {"_id": 0})
    original = open_image(await asyncio.to_thread(_get, rec["original_path"]))
    q = quality_checks(original)
    if min(original.size) < MIN_SIDE:
        raise ValueError(f"Image is too small ({original.width}×{original.height}px). Minimum is {MIN_SIDE}px.")
    flags = list(q["flags"])

    # 2) enhancement base (cached per enhancement version — never re-runs AI unless asked)
    enh = rec.get("enhancement") or {}
    if kind == "original":
        base, enh_info = original, {"mode": "original", "version": "none"}
    elif kind == "render" and enh.get("path"):
        base = open_image(await asyncio.to_thread(_get, enh["path"])) if enh.get("mode") != "original" else original
        enh_info = enh
    elif kind != "regenerate" and enh.get("version") in (ENH_AI_VERSION, ENH_CLASSIC_VERSION, *LEGACY_AI_VERSIONS) and enh.get("path"):
        base = open_image(await asyncio.to_thread(_get, enh["path"]))
        enh_info = enh
    else:
        enh_info = {"mode": "classic", "version": ENH_CLASSIC_VERSION}
        base = None
        try:
            cand = await ai_enhance(original, rec_id)
            check = structural_check(original, cand)
            enh_info["check"] = check
            if check["ok"]:
                if cand.size != original.size and max(original.size) <= 1600:
                    cand = cand.resize(original.size, Image.LANCZOS)
                base = cand
                enh_info.update({"mode": "ai", "version": ENH_AI_VERSION})
                flags.append("AI-enhanced — compare carefully with the original before approving")
            else:
                flags.append(f"AI result discarded: {check['reason']} — used careful photo correction instead")
        except Exception as e:  # AI unavailable → deterministic correction
            logger.warning(f"AI enhance failed for {rec_id}: {e}")
            flags.append("AI enhancement unavailable — used careful photo correction instead")
        if base is None:
            base = classic_enhance(original)
        buf = io.BytesIO()
        base.save(buf, "JPEG", quality=95)
        enh_info["path"] = await asyncio.to_thread(_put_private, f"{PRIVATE}/enhanced/{rec_id}-{uuid.uuid4().hex[:6]}.jpg", buf.getvalue(), "image/jpeg")
        enh_info["created_at"] = now_iso()

    # 3) watermark + derivatives (new version every time; old versions kept)
    cfg = {**(await watermark_config()), **(rec.get("wm_override") or {})}
    n = len(rec.get("versions") or []) + 1
    urls, wm = await asyncio.to_thread(render_derivatives, base, cfg, rec_id, n)
    if not wm["visible"]:
        flags.append("Watermark may be hard to see on this background")
    version = {"n": n, "created_at": now_iso(), "kind": kind, "enhancement_mode": enh_info["mode"],
               "enhancement_version": enh_info["version"], "watermark_version": cfg.get("version"), "watermark": wm,
               "derivatives": urls, "quality": {**q, "flags": flags}, "status": "ready"}
    await db.product_images.update_one({"id": rec_id}, {
        "$set": {"status": "review", "enhancement": enh_info, "current_version": n, "flags": flags, "error": None, "job": None},
        "$push": {"versions": version}})
    await _log(rec_id, f"processed ({kind})", version=n)


async def _work_once() -> bool:
    rec = await db.product_images.find_one_and_update({"status": "queued"}, {"$set": {"status": "processing", "processing_at": now_iso()}},
                                                      sort=[("queued_at", 1)], projection={"_id": 0})
    if not rec:
        return False
    try:
        await process(rec)
    except Exception as e:
        logger.exception(f"image {rec['id']} failed")
        await db.product_images.update_one({"id": rec["id"]}, {"$set": {"status": "failed", "error": str(e)[:300], "job": None}})
        await _log(rec["id"], "failed", error=str(e)[:300])
    return True


async def worker(slot: int):
    while True:
        try:
            if not await _work_once():
                await asyncio.sleep(3)
        except Exception as e:
            logger.warning(f"image worker {slot}: {e}")
            await asyncio.sleep(5)


async def start_workers(n: int = 2):
    # anything left mid-flight by a restart goes back in the queue
    await db.product_images.update_many({"status": "processing"}, {"$set": {"status": "queued"}})
    await db.product_images.create_index("id", unique=True)
    await db.product_images.create_index("sha256")
    await db.product_images.create_index([("status", 1), ("queued_at", 1)])
    await db.product_images.create_index("product_slugs")
    for i in range(n):
        _WORKERS.append(asyncio.create_task(worker(i)))


_WORKERS: list = []


async def stop_workers():
    """Cancel the queue workers on shutdown. A job interrupted mid-flight stays
    'processing' and start_workers() puts it back in the queue on next boot."""
    for t in _WORKERS:
        t.cancel()
    for t in _WORKERS:
        try:
            await t
        except (asyncio.CancelledError, Exception):
            pass
    _WORKERS.clear()


async def enqueue(rec_id: str, kind: str, by: str):
    await db.product_images.update_one({"id": rec_id}, {"$set": {"status": "queued", "queued_at": now_iso(), "job": {"kind": kind}, "error": None}})
    await _log(rec_id, f"queued ({kind})", by=by)


# ------------------------------------------------------------------ publishing
async def rebuild_gallery(slug: str):
    """Product gallery = per slot, the published pipeline image, else the legacy image."""
    p = await db.products.find_one({"slug": slug}, {"_id": 0, "image": 1, "images": 1, "legacy_images": 1})
    if not p:
        return
    legacy = p.get("legacy_images")
    if legacy is None:
        legacy = {"image": p.get("image"), "images": p.get("images") or ([p["image"]] if p.get("image") else [])}
        await db.products.update_one({"slug": slug}, {"$set": {"legacy_images": legacy}})
    recs = await db.product_images.find({"product_slugs": slug, "published_version": {"$ne": None}}, {"_id": 0}).to_list(100)
    by_slot = {}
    for r in sorted(recs, key=lambda r: r.get("published_at") or ""):
        by_slot[r.get("slot", 0)] = r
    slots = sorted(set(range(len(legacy["images"]))) | set(by_slot))
    images, image_set = [], []
    for s in slots:
        r = by_slot.get(s)
        if r:
            v = next(v for v in r["versions"] if v["n"] == r["published_version"])
            d = v["derivatives"]
            images.append(d["1200_webp"])
            image_set.append({k: d.get(k) for k in ("160_webp", "400_webp", "800_webp", "1200_webp", "400_avif", "800_avif", "1200_jpg", "l1200_webp")})
        elif s < len(legacy["images"]):
            images.append(legacy["images"][s])
            image_set.append(None)
    if not images:
        return
    primary = image_set[0]["800_webp"] if image_set and image_set[0] else images[0]
    await db.products.update_one({"slug": slug}, {"$set": {"image": primary, "images": images, "image_set": image_set, "updated_at": now_iso()}})
