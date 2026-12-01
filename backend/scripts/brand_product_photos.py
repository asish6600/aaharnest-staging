#!/usr/bin/env python3
"""Branded AaharNest product photography (Cloudflare Workers AI + exact logo compositing).

Per product family (variant_group) it generates, with the configured image provider:
  1. pack shot  — category-appropriate packaging (oils: food-grade PET plastic bottle, never glass)
                  with a BLANK front label; the exact approved logo (frontend/public/brand/logo-stack.png),
                  product name and pack size are then composited onto that label by code, so the logo
                  is never redrawn by the AI. One label per pack size, same base photo per family.
  2. label close-up — crop of the pack shot (same packaging, guaranteed consistent)
  3. texture    — macro of the product itself (no packaging, no text)
  4. in use     — the product in a home kitchen (no packaging, no text)

No FSSAI numbers, certifications, nutrition or claims are printed — only brand, name, pack size.

  python scripts/brand_product_photos.py --slugs cold-pressed-sesame-oil          # preview files only
  python scripts/brand_product_photos.py --all --apply                             # generate + set as main images

--apply backs up each product's previous image/images/image_set into `migration_backups`
(reason "branded-photos") before switching; nothing is deleted.
"""
import argparse
import asyncio
import io
import json
import re
import sys
import textwrap
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(HERE))
from dotenv import load_dotenv  # noqa: E402

load_dotenv(HERE / ".env")
import os  # noqa: E402

import numpy as np  # noqa: E402
from PIL import Image, ImageDraw, ImageFilter, ImageFont  # noqa: E402
from pymongo import MongoClient  # noqa: E402

import ai_provider  # noqa: E402
import storage  # noqa: E402

LOGO = Image.open(HERE.parent / "frontend/public/brand/logo-stack.png").convert("RGBA")
FONT_B = "/usr/share/fonts/truetype/freefont/FreeSansBold.ttf"
FONT_R = "/usr/share/fonts/truetype/freefont/FreeSans.ttf"
FOREST, CREAM, GOLD = (23, 75, 50), (250, 249, 245), (196, 140, 40)
OUT = HERE / "branded_preview"
QUOTA = {"hit": False}
NEG = "No text, no letters, no words, no logo, no brand marks anywhere in the image."


def packaging(p: dict) -> str:
    c, n = p["category"], p["name"].lower()
    if c == "cold-pressed-oils" or "oil" in n:
        return "food-grade translucent PET plastic bottle (not glass) with a secure screw cap, filled with the oil"
    if "ghee" in n or "honey" in n or c == "natural-sweeteners" and "jaggery" not in n:
        return "food-grade plastic jar with a screw lid"
    if c == "combos":
        return "premium kraft cardboard gift box, closed"
    if c in ("organic-spices", "masala-blends", "organic-flours", "organic-tea"):
        return "premium matte stand-up resealable pouch with a zip top"
    return "food-grade matte stand-up resealable pouch with a zip top and a small clear window showing the contents"


def ingredient(p: dict) -> str:
    n = re.sub(r"\b(organic|cold[- ]pressed|premium|natural|pure|odisha|odia)\b", "", p["name"], flags=re.I)
    return re.sub(r"\s+", " ", re.sub(r"\(.*?\)", "", n)).strip() or p["name"]


def prompts(p: dict) -> list[str]:
    ing = ingredient(p)
    pack = (f"Professional commercial e-commerce product photograph. One single {packaging(p)} for {ing}, standing upright, "
            "front-facing, perfectly centered, straight-on eye-level camera; the package occupies the middle third of the frame. "
            "The front of the package carries one large plain blank off-white rectangular label, completely empty. "
            f"Beside it a small ceramic bowl of {ing}. Soft natural window light, realistic soft shadow, warm beige linen surface, "
            f"softly blurred warm kitchen background, photorealistic, high resolution. {NEG}")
    texture = f"Extreme close-up macro food photograph of {ing}, rich natural texture and colour, soft daylight, shallow depth of field, photorealistic. No packaging. {NEG}"
    use = (f"Professional food photograph of {ing} being used in a traditional Odia home kitchen — a freshly cooked dish made with it in a "
           f"brass or clay vessel, warm natural light, rustic wooden table, photorealistic. No packaging. {NEG}")
    return [pack, texture, use]


def find_label(img: Image.Image):
    """Locate the blank label: bright, low-texture area near the centre. Falls back to a centred box."""
    W, H = img.size
    g = np.asarray(img.convert("L"), dtype=np.float32)
    blur = np.asarray(img.convert("L").filter(ImageFilter.BoxBlur(6)), dtype=np.float32)
    var = np.asarray(Image.fromarray(np.abs(g - blur).astype(np.uint8)).filter(ImageFilter.BoxBlur(8)), dtype=np.float32)
    m = (g > 175) & (var < 6)
    x0, x1, y0, y1 = int(W * .28), int(W * .72), int(H * .18), int(H * .88)
    sub = m[y0:y1, x0:x1]
    cols = np.where(sub.mean(0) > .35)[0]
    rows = np.where(sub.mean(1) > .35)[0]
    if len(cols) > W * .08 and len(rows) > H * .08:
        bx0, bx1, by0, by1 = x0 + cols[0], x0 + cols[-1], y0 + rows[0], y0 + rows[-1]
        if (bx1 - bx0) < W * .45 and (by1 - by0) < H * .6:
            return bx0, by0, bx1, by1
    w, h = int(W * .24), int(H * .28)
    return W // 2 - w // 2, int(H * .5) - h // 2, W // 2 + w // 2, int(H * .5) + h // 2


def label(w: int, h: int, name: str, size: str) -> Image.Image:
    lab = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(lab)
    r = max(6, w // 14)
    d.rounded_rectangle([0, 0, w - 1, h - 1], r, fill=CREAM + (255,), outline=FOREST + (255,), width=max(2, w // 90))
    pad = int(w * .08)
    lw = w - 2 * pad
    logo = LOGO.copy()
    logo.thumbnail((lw, int(h * .36)))
    lab.alpha_composite(logo, ((w - logo.width) // 2, pad))
    y = pad + logo.height + int(h * .05)
    d.line([(pad * 2, y), (w - pad * 2, y)], fill=GOLD + (255,), width=max(1, w // 160))
    y += int(h * .04)
    fs = max(10, int(w * .1))
    for _ in range(6):
        font = ImageFont.truetype(FONT_B, fs)
        lines = textwrap.wrap(name, width=max(6, int(lw / (fs * .55))))[:3]
        th = len(lines) * fs * 1.15
        if th < h * .34 and all(d.textlength(t, font=font) <= lw for t in lines):
            break
        fs = int(fs * .88)
    for t in lines:
        d.text(((w - d.textlength(t, font=font)) / 2, y), t, font=font, fill=FOREST + (255,))
        y += fs * 1.15
    sf = ImageFont.truetype(FONT_R, max(9, int(fs * .78)))
    if size:
        d.text(((w - d.textlength(size, font=sf)) / 2, h - pad - sf.size), f"{size}", font=sf, fill=(37, 41, 35, 255))
    return lab


def composite(base: Image.Image, name: str, size: str) -> tuple[Image.Image, tuple]:
    img = base.convert("RGBA")
    x0, y0, x1, y1 = find_label(img)
    w, h = int((x1 - x0) * .94), int((y1 - y0) * .94)
    w, h = max(w, int(img.width * .16)), max(h, int(img.height * .18))
    h = min(h, int(w * 1.45))
    cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
    lab = label(w, h, name, size)
    shadow = Image.new("RGBA", (w + 16, h + 16), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([8, 10, w + 6, h + 8], max(6, w // 14), fill=(0, 0, 0, 55))
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(5)), (cx - w // 2 - 8, cy - h // 2 - 8))
    img.alpha_composite(lab, (cx - w // 2, cy - h // 2))
    return img.convert("RGB"), (cx - w // 2, cy - h // 2, cx + w // 2, cy + h // 2)


def jpeg(im: Image.Image) -> bytes:
    b = io.BytesIO()
    im.save(b, "JPEG", quality=88, optimize=True, progressive=True)
    return b.getvalue()


async def gen(prompt: str) -> Image.Image:
    for i in range(3):
        try:
            data = await ai_provider.edit_image(None, prompt, 1024, 1024, timeout=150)
            return Image.open(io.BytesIO(data)).convert("RGB")
        except Exception as e:
            if i == 2 or "daily free allocation" in str(e) or "quota" in str(e).lower():
                QUOTA["hit"] = QUOTA["hit"] or "daily free allocation" in str(e)
                raise
            await asyncio.sleep(5 * (i + 1))
            print("  retry", type(e).__name__, str(e)[:100], flush=True)


async def family(db, members: list[dict], apply: bool, sem: asyncio.Semaphore, report: dict):
    lead = next((m for m in members if m.get("variant_primary")), members[0])
    key = lead.get("variant_group") or lead["slug"]
    async with sem:
        if QUOTA["hit"]:
            report["failed"].append({"family": key, "error": "skipped: Cloudflare daily quota reached — re-run with --skip-done"})
            return
        try:
            pack, texture, use = await asyncio.gather(*(gen(pp) for pp in prompts(lead)))
            tex_u = storage.put_object(f"aaharnest/products/branded/{key}/texture.jpg", jpeg(texture), "image/jpeg")["path"]
            use_u = storage.put_object(f"aaharnest/products/branded/{key}/in-use.jpg", jpeg(use), "image/jpeg")["path"]
            for m in members:
                shot, box = composite(pack, m["name"], m.get("pack_size") or "")
                x0, y0, x1, y1 = box
                pw, ph = (x1 - x0) * .55, (y1 - y0) * .45
                crop = shot.crop((max(0, x0 - pw), max(0, y0 - ph), min(shot.width, x1 + pw), min(shot.height, y1 + ph))).resize((1024, 1024), Image.LANCZOS)
                main_u = storage.put_object(f"aaharnest/products/branded/{key}/{m['slug']}-pack.jpg", jpeg(shot), "image/jpeg")["path"]
                lab_u = storage.put_object(f"aaharnest/products/branded/{key}/{m['slug']}-label.jpg", jpeg(crop), "image/jpeg")["path"]
                urls = [f"/api/files/{u}" for u in (main_u, lab_u, tex_u, use_u)]
                if not apply:
                    OUT.mkdir(exist_ok=True)
                    shot.save(OUT / f"{m['slug']}-pack.jpg"); crop.save(OUT / f"{m['slug']}-label.jpg")
                    texture.save(OUT / f"{key}-texture.jpg"); use.save(OUT / f"{key}-in-use.jpg")
                else:
                    old = db.products.find_one({"slug": m["slug"]}, {"_id": 0, "image": 1, "images": 1, "image_set": 1})
                    db.migration_backups.insert_one({"collection": "products", "doc_id": m["slug"], "original": old,
                                                     "reason": "branded-photos", "at": datetime.now(timezone.utc)})
                    db.products.update_one({"slug": m["slug"]}, {"$set": {"image": urls[0], "images": urls, "branded_photos": True},
                                                                 "$unset": {"image_set": ""}})
                report["done"].append(m["slug"])
            print(f"ok {key} ({len(members)})", flush=True)
        except Exception as e:
            report["failed"].append({"family": key, "error": f"{type(e).__name__}: {str(e)[:160]}"})
            print(f"FAIL {key}: {e}", flush=True)


async def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--slugs", nargs="*")
    ap.add_argument("--all", action="store_true")
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--skip-done", action="store_true", help="skip products already switched to branded photos")
    ap.add_argument("--concurrency", type=int, default=2)
    a = ap.parse_args()
    if not ai_provider.image_enabled():
        sys.exit("Image provider not configured (CLOUDFLARE_ACCOUNT_ID / CLOUDFLARE_API_TOKEN).")
    db = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
    q = {} if a.all else {"slug": {"$in": a.slugs or []}}
    prods = list(db.products.find(q, {"_id": 0, "slug": 1, "name": 1, "category": 1, "pack_size": 1, "variant_group": 1, "variant_primary": 1, "branded_photos": 1}))
    if a.skip_done:
        prods = [p for p in prods if not p.get("branded_photos")]
    fams: dict = {}
    for p in prods:
        fams.setdefault(p.get("variant_group") or p["slug"], []).append(p)
    if not a.all:  # include siblings so every pack size shares one packaging
        for k in list(fams):
            fams[k] = list(db.products.find({"variant_group": k}, {"_id": 0, "slug": 1, "name": 1, "category": 1, "pack_size": 1, "variant_group": 1, "variant_primary": 1})) or fams[k]
    print(f"{len(fams)} families / {sum(len(v) for v in fams.values())} products; apply={a.apply}", flush=True)
    report = {"done": [], "failed": []}
    sem = asyncio.Semaphore(a.concurrency)
    await asyncio.gather(*(family(db, m, a.apply, sem, report) for m in fams.values()))
    (HERE / "branded_photos_report.json").write_text(json.dumps(report, indent=2))
    print(f"done={len(report['done'])} failed={len(report['failed'])}", flush=True)


if __name__ == "__main__":
    asyncio.run(main())
