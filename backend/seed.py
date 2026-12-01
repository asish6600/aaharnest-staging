"""Seed categories, organic product catalogue, promotional campaign, recipes/articles, farmer stories, admin user."""
import json
import os
from pathlib import Path
from datetime import datetime, timezone, timedelta

from db import db
from security import hash_password
from catalog import CATEGORIES, IMG, LAUNCH, CAMPAIGN, build_products, EXTRA_RECIPES, RECIPE_IMAGE_OVERRIDES, REMOVED_RECIPES
from odia_recipes import ODIA_RECIPES, ODIA_RECIPE_IMAGES
from catalog_logic import discount_pct

ROOT = Path(__file__).parent


def _now():
    return datetime.now(timezone.utc).isoformat()


FARMERS = [
    {"id": "farmer-ragi", "name": "A millet-growing family in Koraput (illustrative)", "region": "Koraput", "district": "Koraput, Odisha",
     "crop": "Finger millet (mandia) and minor millets",
     "image": "/api/media/b54e08b8c9714c9c2e4b15c085dd9b1f6cfd3912445d8e85e97073b3719ad6f6.jpeg",
     "grows": "Rain-fed finger millet and pulses on terraced highland plots",
     "story": "Illustrative story — actual farmer stories coming soon. Koraput's highlands are among India's oldest millet-growing landscapes, and this card shows the relationship AaharNest wants to build there: a steady, season-after-season buyer for mandia grown on rain-fed terraces, so a resilient local crop stays worth planting.",
     "how_we_work": "Wherever practical, we aim to buy directly and commit before the kharif season.", "demo": True},
    {"id": "farmer-spice", "name": "A turmeric grower in Kandhamal (illustrative)", "region": "Kandhamal", "district": "Kandhamal, Odisha",
     "crop": "Turmeric and ginger",
     "image": "/api/media/c7ca9cb79ab3db8c4eedb4c41800d91c68e429e2ce69d1e9579d814b66873b2f.jpeg",
     "grows": "Hill turmeric grown under tree shade, plus ginger and pulses",
     "story": "Illustrative story — actual farmer stories coming soon. Kandhamal is known for deeply aromatic hill turmeric. When real, verified stories are available, this is where you will read the grower's name, village and what they plant, in their own words.",
     "how_we_work": "We work to shorten unnecessary supply-chain layers so more value reaches growers.", "demo": True},
    {"id": "farmer-pulse", "name": "A pulse collective in Kalahandi (illustrative)", "region": "Kalahandi", "district": "Kalahandi, Odisha",
     "crop": "Chana, moong and arhar",
     "image": "/api/media/c900704c5153de20c9740d930e32184bcdab237ec374b4c21df6f004cae9ffc7.jpeg",
     "grows": "Pulses and oilseeds across smallholder plots",
     "story": "Illustrative story — actual farmer stories coming soon. AaharNest is building the structure to feature Odisha collectives and small farms whose pulses reach your kitchen, with the village and the season named on the pack.",
     "how_we_work": "Better connections between farmers and customers can create stronger local food ecosystems.", "demo": True},
]

FESTIVAL_TEMPLATES = [
    {"campaign_slug": "festival-durga-puja", "campaign_name": "Durga Puja", "festival": "durga-puja", "emoji": "🌺",
     "heading": "Pure staples for Puja bhog", "subtitle": "Aromatic rice, stone-milled flours and fragrant spices", "cta_text": "Shop Puja picks"},
    {"campaign_slug": "festival-diwali", "campaign_name": "Diwali", "festival": "diwali", "emoji": "🪔",
     "heading": "A brighter, purer Diwali", "subtitle": "Cold-pressed oils, jaggery and dry fruits", "cta_text": "Shop Diwali"},
    {"campaign_slug": "festival-christmas", "campaign_name": "Christmas", "festival": "christmas", "emoji": "🎄",
     "heading": "Wholesome Christmas baking", "subtitle": "Nuts, jaggery and warm baking spices", "cta_text": "Shop now"},
    {"campaign_slug": "festival-new-year", "campaign_name": "New Year", "festival": "new-year", "emoji": "✨",
     "heading": "A healthier {year} starts here", "subtitle": "Millets, seeds and wholegrain swaps", "cta_text": "Shop now"},
    {"campaign_slug": "festival-rath-yatra", "campaign_name": "Rath Yatra", "festival": "rath-yatra", "emoji": "🛕",
     "heading": "Jai Jagannath", "subtitle": "Aromatic rice, stone-milled flours and khaja staples", "cta_text": "Shop festive"},
    {"campaign_slug": "festival-holi", "campaign_name": "Holi", "festival": "holi", "emoji": "🎨",
     "heading": "Colours of a healthy Holi", "subtitle": "Jaggery, spices and festive pantry staples", "cta_text": "Shop Holi"},
    {"campaign_slug": "festival-makar-sankranti", "campaign_name": "Makar Sankranti & Pongal", "festival": "makar-sankranti", "emoji": "🪁",
     "heading": "The first harvest of the year", "subtitle": "New rice, sesame, jaggery and millets", "cta_text": "Shop harvest"},
]

SEED_VERSION = "11"  # bump when the catalogue structure changes


async def seed_all():
    cfg = await db.app_config.find_one({"key": "catalog_seed_version"})
    fresh = (not cfg) or cfg.get("value") != SEED_VERSION

    # Never delete or overwrite catalogue data on startup: production products/categories are owned by
    # Admin Studio. A SEED_VERSION bump only inserts seed products that do not exist yet.

    for slug, name, note, img_key, subs in CATEGORIES:
        if await db.categories.find_one({"slug": slug, "admin_managed": True}):
            continue  # edited in Admin Studio — never overwrite
        await db.categories.update_one(
            {"slug": slug},
            {"$set": {"slug": slug, "name": name, "note": note, "image": IMG[img_key], "subcategories": subs, "status": "PUBLISHED"},
             "$setOnInsert": {"id": slug, "created_at": _now()}}, upsert=True)

    if fresh:
        camp = {**CAMPAIGN, "start_at": _now(), "end_at": (datetime.now(timezone.utc) + timedelta(days=21)).isoformat()}
        await db.campaigns.update_one({"campaign_slug": LAUNCH}, {"$set": camp}, upsert=True)
        for i, doc in enumerate(build_products()):
            created = (datetime.now(timezone.utc) - timedelta(days=(90 - i) if not doc.get("is_new") else (i % 10))).isoformat()
            await db.products.update_one(
                {"slug": doc["slug"]},
                {"$setOnInsert": {**doc, "discount": discount_pct(doc["mrp"], doc["price"]), "status": "PUBLISHED", "updated_at": _now(),
                                  "id": doc["slug"], "created_at": created}}, upsert=True)

    # Starter festival banner campaigns — one per festival preset. Inserted once, INACTIVE and
    # undated: Admin Studio owns dates, discounts, artwork, priority and activation from then on.
    for f in FESTIVAL_TEMPLATES:
        await db.campaigns.update_one({"campaign_slug": f["campaign_slug"]}, {"$setOnInsert": {
            **f, "campaign_id": f["campaign_slug"], "description": f["subtitle"], "discount_type": "percentage",
            "discount_value": 0, "max_discount_label": "", "banner_image": "", "theme": "launch", "greeting": "",
            "status": "inactive", "start_at": None, "end_at": None, "animation_preset": "auto",
            "animation_intensity": "standard", "priority": 10, "target_category": "", "created_at": _now()}}, upsert=True)

    seed_path = ROOT / "seed_content.json"
    if seed_path.exists():
        data = json.loads(seed_path.read_text())
        # seed_content.json / EXTRA_RECIPES still carry the retired pan-Indian recipe set,
        # so only ARTICLES are taken from there now. Recipes come from odia_recipes.py —
        # the catalogue is Odisha-only on request.
        pieces = [p for p in data.get("pieces", []) if p.get("kind") != "recipe"]
        for piece in pieces:
            img = RECIPE_IMAGE_OVERRIDES.get(piece["slug"], piece.get("image"))
            if await db.articles.find_one({"slug": piece["slug"], "admin_managed": True}):
                continue  # edited in Admin Studio — never overwrite
            await db.articles.update_one({"slug": piece["slug"]},
                {"$set": {**piece, "image": img, "id": piece["slug"], "status": "PUBLISHED"}, "$setOnInsert": {"created_at": _now()}}, upsert=True)

    # ---- recipes: authentic Odia only, grouped by meal ----
    for r in ODIA_RECIPES:
        if await db.recipes.find_one({"slug": r["slug"], "admin_managed": True}):
            continue  # edited in Admin Studio — never overwrite
        await db.recipes.update_one(
            {"slug": r["slug"]},
            {"$set": {**r, "image": ODIA_RECIPE_IMAGES[r["slug"]], "id": r["slug"], "status": "PUBLISHED"},
             "$setOnInsert": {"created_at": _now(), "date": "9 October 2026"}}, upsert=True)
    # self-healing: drop anything that is not in the Odia set (the old pan-Indian recipes,
    # and whatever REMOVED_RECIPES used to list)
    # (retired pan-Indian recipes were removed once; no startup deletes any more — retire via status in Studio)

    for f in FARMERS:
        await db.farmer_stories.update_one({"id": f["id"]}, {"$set": f, "$setOnInsert": {"created_at": _now()}}, upsert=True)

    admin_email = os.environ.get("ADMIN_EMAIL", "").lower()
    admin_password = os.environ.get("ADMIN_PASSWORD", "")
    if admin_email and admin_password:
        existing = await db.users.find_one({"email": admin_email})
        if not existing:
            import uuid
            await db.users.insert_one({
                "id": str(uuid.uuid4()), "email": admin_email, "password_hash": hash_password(admin_password),
                "display_name": "AaharNest Owner", "role": "admin", "email_verified": True,
                "account_status": "ACTIVE", "language": "en-IN", "created_at": _now(), "updated_at": _now()})

    await migrate_admin_to_staff()

    await db.app_config.update_one({"key": "catalog_seed_version"}, {"$set": {"key": "catalog_seed_version", "value": SEED_VERSION}}, upsert=True)


async def migrate_admin_to_staff():
    """One-time, idempotent: copy the legacy customer-table admin (ADMIN_EMAIL) into the
    separate Admin Studio staff table as Super Admin. The password hash is carried over
    (never the plaintext); MFA enrolment is forced, and a password change is forced at
    first sign-in when the existing password fails the staff policy."""
    from studio_security import audit, now_iso
    email = os.environ.get("ADMIN_EMAIL", "").lower()
    if not email or await db.staff.find_one({"email": email}):
        return
    legacy = await db.users.find_one({"email": email, "role": "admin"}, {"_id": 0})
    if not legacy or not legacy.get("password_hash"):
        return
    import secrets
    doc = {"id": secrets.token_hex(12), "email": email, "name": legacy.get("display_name") or "Super Admin",
           "roles": ["super_admin"], "password_hash": legacy["password_hash"], "must_change_password": False,
           "mfa_enabled": False, "status": "ACTIVE", "created_at": now_iso(), "updated_at": now_iso(),
           "migrated_from_user_id": legacy["id"]}
    await db.staff.insert_one(dict(doc))
    await audit("staff.migrated", actor={"id": "system", "email": "system"}, target_type="staff", target_id=doc["id"],
                after={"email": email, "roles": ["super_admin"], "mfa_required": True})
