"""All API routes for AaharNest."""
import os
import httpx
import re
import uuid
import asyncio
import logging
from datetime import datetime, timezone, timedelta

from fastapi import APIRouter, Depends, HTTPException, Request, Response, UploadFile, File
from fastapi.responses import Response as FileResponse
from pydantic import BaseModel, EmailStr, Field

import storage
import search_engine
import loyalty
import mobile_verify
import payments

from db import db
from security import (
    hash_password, verify_password, generate_otp, hash_otp, verify_otp,
    create_session, revoke_session, revoke_all_sessions, set_auth_cookies,
    clear_auth_cookies, get_current_user, get_optional_user, verify_csrf,
    rate_limit, client_ip, GUEST_COOKIE, ensure_csrf_cookie, get_admin_user,
)
from emailer import send_email, otp_email_html, invoice_customer_email_html, invoice_admin_email_html
from invoice import build_invoice_pdf, invoice_number
from catalog_logic import (present_product, available_stock, live_deal_exclusion, now_utc, SORTS,
                           price_from_mrp, discount_pct, combo_pricing, low_stock,
                           DEFAULT_LOW_STOCK_THRESHOLD)
from admin_routes import resolve_combo_members

logger = logging.getLogger("aaharnest.routes")

router = APIRouter(prefix="/api")


def now_iso():
    return datetime.now(timezone.utc).isoformat()


def public_user(u: dict) -> dict:
    return {
        "id": u["id"], "email": u["email"], "display_name": u.get("display_name"),
        # `city` is editable via PUT /me/profile, so it has to be serialised back or the
        # Account form loses it on reload (it saved, but never returned).
        "city": u.get("city"),
        "role": u.get("role", "customer"), "email_verified": u.get("email_verified", False),
        "language": u.get("language", "en-IN"), "account_status": u.get("account_status", "ACTIVE"),
        "deletion_date": u.get("deletion_date"),
        "mobile": u.get("mobile"), "mobile_verified": bool(u.get("mobile_verified")),
    }


# ============================= AUTH =============================
class EmailIn(BaseModel):
    email: EmailStr


class CheckOut(BaseModel):
    exists: bool
    has_password: bool


@router.post("/auth/check")
async def auth_check(body: EmailIn, request: Request):
    rate_limit(f"check:{client_ip(request)}", 30, 60)
    email = body.email.lower()
    user = await db.users.find_one({"email": email}, {"_id": 0})
    exists = user is not None and user.get("account_status") != "DELETED"
    has_password = bool(user and user.get("password_hash"))
    return {"exists": exists, "has_password": has_password}


class OtpRequest(BaseModel):
    email: EmailStr


@router.post("/auth/otp/request")
async def otp_request(body: OtpRequest, request: Request):
    email = body.email.lower()
    ip = client_ip(request)
    rate_limit(f"otpreq:{ip}", 10, 60)
    rate_limit(f"otpreq:{email}", 5, 300)

    # resend cooldown
    last = await db.auth_otps.find_one({"email": email}, sort=[("created_at", -1)])
    if last:
        created = last.get("created_at")
        try:
            created_dt = datetime.fromisoformat(created)
        except Exception:
            created_dt = None
        if created_dt and (datetime.now(timezone.utc) - created_dt).total_seconds() < 60:
            raise HTTPException(status_code=429, detail="Please wait a moment before requesting another code.")

    code = generate_otp()
    # invalidate previous
    await db.auth_otps.delete_many({"email": email})
    await db.auth_otps.insert_one({
        "email": email, "otp_hash": hash_otp(code), "attempts": 0,
        "created_at": now_iso(),
        "expires_at": datetime.now(timezone.utc) + timedelta(minutes=10),
    })
    try:
        await send_email(to=email, subject="Your AaharNest verification code", html=otp_email_html(code))
    except httpx.HTTPStatusError as e:
        await db.auth_otps.delete_many({"email": email})
        if e.response.status_code == 422:
            raise HTTPException(status_code=400, detail="We couldn't deliver a code to this email address. Please check it and try again.")
        raise HTTPException(status_code=503, detail="We couldn't send the code right now. Please try again shortly.")
    except Exception:
        await db.auth_otps.delete_many({"email": email})
        raise HTTPException(status_code=503, detail="We couldn't send the code right now. Please try again shortly.")
    return {"status": "sent", "message": "If this email can receive mail, a 6-digit code is on its way."}


class OtpVerify(BaseModel):
    email: EmailStr
    code: str = Field(min_length=6, max_length=6)
    name: str | None = None


@router.post("/auth/otp/verify")
async def otp_verify(body: OtpVerify, request: Request, response: Response):
    email = body.email.lower()
    rate_limit(f"otpver:{client_ip(request)}", 20, 60)
    rec = await db.auth_otps.find_one({"email": email}, sort=[("created_at", -1)])
    if not rec:
        raise HTTPException(status_code=400, detail="This code has expired. Please request a new one.")
    if rec.get("attempts", 0) >= 5:
        await db.auth_otps.delete_many({"email": email})
        raise HTTPException(status_code=429, detail="Too many attempts. Please request a new code.")
    if not verify_otp(rec["otp_hash"], body.code):
        await db.auth_otps.update_one({"_id": rec["_id"]}, {"$inc": {"attempts": 1}})
        raise HTTPException(status_code=400, detail="That code didn't match. Please check and try again.")
    await db.auth_otps.delete_many({"email": email})

    user = await db.users.find_one({"email": email}, {"_id": 0})
    is_new_user = user is None
    if not user:
        user = {
            "id": str(uuid.uuid4()), "email": email, "display_name": (body.name or "").strip() or None,
            "role": "customer", "email_verified": True, "account_status": "ACTIVE",
            "language": "en-IN", "created_at": now_iso(), "updated_at": now_iso(),
        }
        await db.users.insert_one(dict(user))
    else:
        updates = {"email_verified": True, "updated_at": now_iso()}
        if user.get("account_status") == "DELETION_PENDING":
            updates["account_status"] = "ACTIVE"
            updates["deletion_date"] = None
        if body.name and not user.get("display_name"):
            updates["display_name"] = body.name.strip()
        await db.users.update_one({"id": user["id"]}, {"$set": updates})
        user = await db.users.find_one({"id": user["id"]}, {"_id": 0})

    token = await create_session(user["id"])
    set_auth_cookies(response, token)
    await _merge_guest_cart(request, user["id"])
    if is_new_user:
        try:
            from emailer import welcome_email_html
            subject, html = welcome_email_html(user.get("display_name"))
            await send_email(to=user["email"], subject=subject, html=html)
        except Exception:
            pass
    return {"user": public_user(user)}


class LoginIn(BaseModel):
    email: EmailStr
    password: str


@router.post("/auth/login")
async def login(body: LoginIn, request: Request, response: Response):
    email = body.email.lower()
    ip = client_ip(request)
    rate_limit(f"login:{ip}:{email}", 8, 300)
    rate_limit(f"login-acct:{email}", 20, 900)  # per-account cap regardless of IP (brute-force lockout)
    user = await db.users.find_one({"email": email}, {"_id": 0})
    generic = "Incorrect email or password."
    if not user or not user.get("password_hash") or not verify_password(user["password_hash"], body.password):
        raise HTTPException(status_code=401, detail=generic)
    if user.get("account_status") == "DELETION_PENDING":
        await db.users.update_one({"id": user["id"]}, {"$set": {"account_status": "ACTIVE", "deletion_date": None}})
        user["account_status"] = "ACTIVE"
    token = await create_session(user["id"])
    set_auth_cookies(response, token)
    await _merge_guest_cart(request, user["id"])
    return {"user": public_user(user)}


@router.post("/auth/logout")
async def logout(request: Request, response: Response):
    token = request.cookies.get("an_session")
    if token:
        await revoke_session(token)
    clear_auth_cookies(response)
    return {"status": "ok"}


@router.post("/auth/logout-all")
async def logout_all(request: Request, response: Response, user=Depends(get_current_user)):
    verify_csrf(request)
    await revoke_all_sessions(user["id"])
    clear_auth_cookies(response)
    return {"status": "ok"}


@router.get("/auth/me")
async def me(user=Depends(get_current_user)):
    return {"user": public_user(user)}


@router.post("/auth/password/forgot")
async def password_forgot(body: EmailIn, request: Request):
    # reuse OTP mechanism as the secure reset channel
    email = body.email.lower()
    rate_limit(f"forgot:{email}", 3, 600)
    user = await db.users.find_one({"email": email}, {"_id": 0})
    if user:
        code = generate_otp()
        await db.auth_otps.delete_many({"email": email})
        await db.auth_otps.insert_one({
            "email": email, "otp_hash": hash_otp(code), "attempts": 0, "purpose": "reset",
            "created_at": now_iso(), "expires_at": datetime.now(timezone.utc) + timedelta(minutes=10),
        })
        try:
            await send_email(to=email, subject="Reset your AaharNest password", html=otp_email_html(code))
        except Exception:
            pass
    return {"status": "ok", "message": "If an account exists for this email, we've sent a reset code."}


class ResetIn(BaseModel):
    email: EmailStr
    code: str = Field(min_length=6, max_length=6)
    new_password: str = Field(min_length=8)


@router.post("/auth/password/reset")
async def password_reset(body: ResetIn, request: Request):
    email = body.email.lower()
    rate_limit(f"reset:{client_ip(request)}", 15, 300)
    rec = await db.auth_otps.find_one({"email": email}, sort=[("created_at", -1)])
    if not rec or not verify_otp(rec["otp_hash"], body.code):
        if rec:
            await db.auth_otps.update_one({"_id": rec["_id"]}, {"$inc": {"attempts": 1}})
        raise HTTPException(status_code=400, detail="That reset code is invalid or has expired.")
    await db.auth_otps.delete_many({"email": email})
    user = await db.users.find_one({"email": email}, {"_id": 0})
    if user:
        await db.users.update_one({"id": user["id"]}, {"$set": {"password_hash": hash_password(body.new_password), "updated_at": now_iso()}})
        await revoke_all_sessions(user["id"])
    return {"status": "ok", "message": "Password updated. Please sign in."}


# ============================= CATALOG =============================
@router.get("/categories")
async def list_categories():
    cats = await db.categories.find({"status": "PUBLISHED"}, {"_id": 0}).to_list(100)
    # live counts — one listed product per variant group, same rule as /products
    rows = await db.products.aggregate([
        {"$match": {"status": "PUBLISHED", "variant_primary": {"$ne": False}}},
        {"$group": {"_id": "$category", "n": {"$sum": 1}}},
    ]).to_list(200)
    counts = {r["_id"]: r["n"] for r in rows}
    for c in cats:
        c["product_count"] = counts.get(c["slug"], 0)
    cfg = await db.app_config.find_one({"key": "featured_categories"}, {"_id": 0}) or {}
    live = {c["slug"] for c in cats}
    featured = [s for s in (cfg.get("value") or ["organic-millets-grains"]) if s in live][:3]
    return {"categories": cats, "featured": featured}


def _strip_product(p: dict) -> dict:
    p.pop("_id", None)
    return p


@router.get("/products")
async def list_products(category: str | None = None, subcategory: str | None = None, q: str | None = None,
                        featured: bool | None = None, offers: bool | None = None, sort: str | None = None,
                        combo: bool | None = None, todays_deal: bool | None = None,
                        bestseller: bool | None = None, new_arrival: bool | None = None,
                        min_price: int | None = None, max_price: int | None = None,
                        min_discount: int | None = None, in_stock: bool | None = None,
                        pack_size: str | None = None, brand: str | None = None, min_rating: float | None = None,
                        dietary: str | None = None, organic: bool | None = None, product_type: str | None = None,
                        slugs: str | None = None, limit: int | None = None, campaign: str | None = None):
    now = now_utc()
    query: dict = {"status": "PUBLISHED"}
    if slugs:
        # e.g. "recently viewed" — return exactly these products, in the given order
        wanted = [s for s in slugs.split(",") if s][:20]
        docs = await db.products.find({"status": "PUBLISHED", "slug": {"$in": wanted}}, {"_id": 0}).to_list(20)
        by = {d["slug"]: d for d in docs}
        return {"products": [present_product(by[s], now) for s in wanted if s in by]}
    # extra pack sizes are sibling products — only the primary variant is listed
    query["variant_primary"] = {"$ne": False}
    if category:
        query["category"] = category
    if subcategory:
        query["subcategory"] = {"$in": subcategory.split(",")}
    if featured or bestseller:
        query["featured"] = True
    if offers:
        query["campaign_slug"] = {"$ne": None}
    if campaign:
        query["campaign_slug"] = campaign  # one campaign's selected products (festival banner CTA)
    # Combo Boxes appear only on the Combo page / combo filter
    query["is_combo"] = True if combo else {"$ne": True}
    if todays_deal:
        query["is_todays_deal"] = True
        query["deal_visible"] = True
    else:
        # Live Today's Deals are exclusive to the Today's Deals page; hidden/ended deals fall back to the Shop at regular price
        query.update(live_deal_exclusion(now))
    if new_arrival:
        query["is_new"] = True
    if in_stock:
        # a manual out-of-stock override counts as out of stock even with units on hand
        query["stock"] = {"$gt": 0}
        query["out_of_stock"] = {"$ne": True}
    if min_price is not None or max_price is not None:
        pr = {}
        if min_price is not None:
            pr["$gte"] = int(min_price)
        if max_price is not None:
            pr["$lte"] = int(max_price)
        query["price"] = pr
    if min_discount is not None:
        query["discount"] = {"$gte": int(min_discount)}
    if pack_size:
        query["pack_size"] = {"$in": pack_size.split(",")}
    if brand:
        query["brand"] = {"$in": brand.split(",")}
    if min_rating is not None:
        query["rating"] = {"$gte": float(min_rating)}
    if dietary:
        query["dietary"] = {"$all": dietary.split(",")}
    if organic:
        query["organic_status"] = True
    if product_type:
        query["product_type"] = {"$in": product_type.split(",")}
    if q is not None and q.strip():
        # Tiered, deterministic ranking (see search_engine.py). An explicit sort
        # still wins; otherwise results keep relevance order.
        ranked = await search_engine.rank_products(q, query)
        if sort in SORTS and sort not in ("recommended", "relevance"):
            key, direction = SORTS[sort][0]
            ranked.sort(key=lambda p: (p.get(key) is None, p.get(key) or 0), reverse=direction == -1)
        products = [present_product(p, now) for p in ranked]
        if limit:
            products = products[: int(limit)]
        return {"products": products}
    cursor = db.products.find(query, {"_id": 0})
    if sort in SORTS:
        cursor = cursor.sort(SORTS[sort])
    elif not (todays_deal or featured or bestseller):
        cursor = cursor.sort(SORTS["recommended"])
    products = [present_product(p, now) for p in await cursor.to_list(400)]
    if todays_deal:
        products.sort(key=lambda p: p.get("deal_order", 0))
    elif (featured or bestseller) and not sort:
        products.sort(key=lambda p: (p.get("top_seller_rank") or 999, -(p.get("sales_count") or 0)))
    if limit:
        products = products[: int(limit)]
    return {"products": products}


@router.get("/catalog/facets")
async def catalog_facets(category: str | None = None):
    base: dict = {"status": "PUBLISHED", "is_combo": {"$ne": True}}
    if category:
        base["category"] = category

    async def distinct(field):
        vals = await db.products.distinct(field, base)
        return sorted(v for v in vals if v)

    return {
        "subcategories": await distinct("subcategory"), "pack_sizes": await distinct("pack_size"),
        "brands": await distinct("brand"), "dietary": await distinct("dietary"), "product_types": await distinct("product_type"),
    }


@router.get("/recipes/preview")
async def recipes_preview():
    recs = await db.recipes.find({"status": "PUBLISHED"}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "minutes": 1, "category": 1, "difficulty": 1}).to_list(60)
    recs.sort(key=lambda r: r["slug"] not in ("ragi-dosa", "millet-khichdi", "millet-pulao", "sattu-drink"))
    return {"recipes": recs[:4], "count": len(recs)}


class NewsletterIn(BaseModel):
    email: EmailStr


@router.post("/newsletter")
async def newsletter(body: NewsletterIn, request: Request):
    rate_limit(f"news:{client_ip(request)}", 5, 600)
    await db.newsletter.update_one({"email": body.email.lower()}, {"$set": {"email": body.email.lower(), "updated_at": now_iso()}, "$setOnInsert": {"created_at": now_iso()}}, upsert=True)
    return {"status": "ok", "message": "You're on the list. Welcome to the AaharNest table."}


IST = timedelta(hours=5, minutes=30)


def campaign_time(v) -> datetime | None:
    """Parse a stored/admin-entered campaign time. Naive values (Studio datetime-local) are Asia/Kolkata."""
    if not v:
        return None
    try:
        d = datetime.fromisoformat(str(v).replace("Z", "+00:00"))
    except ValueError:
        return None
    if d.tzinfo is None:
        d = d.replace(tzinfo=timezone(IST))
    return d.astimezone(timezone.utc)


def campaign_live(c: dict, now: datetime) -> bool:
    s, e = campaign_time(c.get("start_at")), campaign_time(c.get("end_at"))
    return c.get("status") == "active" and (s is None or s <= now) and (e is None or e >= now)


@router.get("/campaign/active")
async def active_campaign():
    """The single live campaign: status active, inside its window (compared as real datetimes,
    not strings), highest priority first, then the most recently started."""
    now = datetime.now(timezone.utc)
    live = [c for c in await db.campaigns.find({"status": "active"}, {"_id": 0}).to_list(200) if campaign_live(c, now)]
    live.sort(key=lambda c: (int(c.get("priority") or 0), campaign_time(c.get("start_at")) or datetime.min.replace(tzinfo=timezone.utc)), reverse=True)
    return {"campaign": live[0] if live else None}


def campaign_year(c: dict, now: datetime) -> int:
    """The year a campaign celebrates, in Asia/Kolkata. A New Year campaign that starts in
    late December belongs to the coming year."""
    start = campaign_time(c.get("start_at")) or now
    ist = start.astimezone(timezone(IST))
    return ist.year + 1 if c.get("festival") == "new-year" and ist.month == 12 else ist.year


_FESTIVAL_PUBLIC = ("campaign_slug", "campaign_name", "festival", "animation_preset", "animation_intensity",
                    "heading", "subtitle", "discount_type", "discount_value", "max_discount_label", "cta_text",
                    "banner_image", "emoji", "priority", "target_category", "start_at", "end_at")


@router.get("/campaign/festival")
async def festival_campaign():
    """The compact festival banner: the single live campaign that has a festival set — status
    active and inside its start/end window (Asia/Kolkata-entered, compared in UTC). When festival
    campaigns overlap, only the highest priority one is returned."""
    now = datetime.now(timezone.utc)
    docs = await db.campaigns.find({"status": "active", "festival": {"$nin": [None, ""]}}, {"_id": 0}).to_list(200)
    live = [c for c in docs if campaign_live(c, now)]
    if not live:
        return {"campaign": None}
    live.sort(key=lambda c: (int(c.get("priority") or 0), campaign_time(c.get("start_at")) or datetime.min.replace(tzinfo=timezone.utc)), reverse=True)
    c = live[0]
    out = {k: c.get(k) for k in _FESTIVAL_PUBLIC}
    out["campaign_year"] = campaign_year(c, now)
    out["has_products"] = bool(await db.products.find_one({"campaign_slug": c["campaign_slug"], "status": "PUBLISHED"}, {"_id": 1}))
    end = campaign_time(c.get("end_at"))
    out["seconds_left"] = int((end - now).total_seconds()) if end else None  # server-anchored countdown
    return {"campaign": out}


@router.get("/campaign/festival/upcoming")
async def upcoming_festival_campaign(days: int = 45):
    """The next SCHEDULED festival campaign — status active, start in the future and within `days`
    (Asia/Kolkata calendar days). Soonest start wins; on the same start, the higher priority.
    Draft (inactive) campaigns are never teased."""
    days = max(1, min(days, 180))
    now = datetime.now(timezone.utc)
    docs = await db.campaigns.find({"status": "active", "festival": {"$nin": [None, ""]}}, {"_id": 0}).to_list(200)
    today_ist = now.astimezone(timezone(IST)).date()
    soon = []
    for c in docs:
        start, end = campaign_time(c.get("start_at")), campaign_time(c.get("end_at"))
        if not start or start <= now or (end and end <= now):
            continue
        in_days = (start.astimezone(timezone(IST)).date() - today_ist).days
        if in_days <= days:
            soon.append((start, -int(c.get("priority") or 0), in_days, c))
    if not soon:
        return {"campaign": None}
    start, _, in_days, c = min(soon, key=lambda x: (x[0], x[1]))
    out = {k: c.get(k) for k in ("campaign_slug", "campaign_name", "festival", "emoji", "subtitle", "heading", "start_at", "end_at", "target_category")}
    out["in_days"] = in_days
    out["campaign_year"] = campaign_year(c, now)
    return {"campaign": out}


@router.get("/products/{slug}")
async def get_product(slug: str):
    p = await db.products.find_one({"slug": slug, "status": "PUBLISHED"}, {"_id": 0})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found")
    now = now_utc()
    p = present_product(p, now)
    related_recipes = []
    for rs in (p.get("recipe_slugs") or []):
        r = await db.recipes.find_one({"slug": rs}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "minutes": 1, "summary": 1})
        if r:
            related_recipes.append(r)
    # Fallback: if the explicit recipe_slugs on the product do not resolve to recipes in the
    # current catalogue, surface recipes that reference the product name in their ingredient
    # list. This never fabricates a connection — it only matches on real recipe text.
    if not related_recipes:
        import re
        name_tokens = [w for w in re.findall(r"[A-Za-z]+", (p.get("name") or "").lower()) if len(w) > 3 and w not in {"organic", "pure", "whole", "cold", "pressed", "powder", "with", "from"}]
        if name_tokens:
            regex = re.compile("|".join(sorted(set(name_tokens), key=len, reverse=True)[:5]), re.IGNORECASE)
            recs = await db.recipes.find({"status": "PUBLISHED", "ingredients": {"$regex": regex}},
                                         {"_id": 0, "title": 1, "slug": 1, "image": 1, "minutes": 1, "summary": 1}).to_list(4)
            related_recipes = recs
    rel_query = {"category": p["category"], "slug": {"$ne": slug}, "status": "PUBLISHED", "variant_primary": {"$ne": False}, **live_deal_exclusion(now)}
    related = [present_product(x, now) for x in await db.products.find(rel_query, {"_id": 0}).to_list(4)]
    # pack-size siblings, so the product page can switch size without leaving
    group = p.get("variant_group") or slug
    sibs = await db.products.find({"variant_group": group, "status": "PUBLISHED"}, {"_id": 0}).to_list(20)
    variants = sorted(
        ({"slug": s["slug"], "pack_size": s.get("pack_size"), "price": v["price"], "mrp": v.get("mrp"),
          "discount": v.get("discount"), "stock": available_stock(s, now), "sku": s.get("sku"),
          "is_primary": s.get("variant_primary") is not False}
         for s, v in ((s, present_product(dict(s), now)) for s in sibs)),
        key=lambda v: v["price"],
    )
    combo = None
    if p.get("is_combo") and p.get("combo_items"):
        members = await resolve_combo_members(p["combo_items"])
        combo = {"members": members, **combo_pricing(members, p.get("combo_discount_pct") or 0)}
    return {"product": p, "related_recipes": related_recipes, "related_products": related, "combo": combo,
            "variants": variants if len(variants) > 1 else []}


# ============================= CONTENT =============================
@router.get("/articles")
async def list_articles(category: str | None = None):
    query = {"status": "PUBLISHED"}
    if category:
        query["category"] = category
    arts = await db.articles.find(query, {"_id": 0}).to_list(200)
    return {"articles": arts}


@router.get("/articles/{slug}")
async def get_article(slug: str):
    a = await db.articles.find_one({"slug": slug, "status": "PUBLISHED"}, {"_id": 0})
    if not a:
        raise HTTPException(status_code=404, detail="Article not found")
    related = await db.articles.find({"slug": {"$ne": slug}, "category": a["category"], "status": "PUBLISHED"}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "summary": 1}).to_list(3)
    products = []
    if a.get("linked_products"):
        from seo_growth import PUBLIC_PRODUCT_FIELDS
        found = {p["slug"]: p for p in await db.products.find({"slug": {"$in": a["linked_products"]}, "status": "PUBLISHED"}, PUBLIC_PRODUCT_FIELDS).to_list(8)}
        now = now_utc()
        products = [present_product(found[s], now) for s in a["linked_products"] if s in found]
    return {"article": a, "related": related, "products": products}


@router.get("/recipes")
async def list_recipes(user=Depends(get_current_user)):
    recs = await db.recipes.find({"status": "PUBLISHED"}, {"_id": 0}).to_list(200)
    return {"recipes": recs}


@router.get("/recipes/{slug}")
async def get_recipe(slug: str, user=Depends(get_current_user)):
    r = await db.recipes.find_one({"slug": slug, "status": "PUBLISHED"}, {"_id": 0})
    if not r:
        raise HTTPException(status_code=404, detail="Recipe not found")
    related = await db.recipes.find({"slug": {"$ne": slug}, "category": r["category"]}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "minutes": 1}).to_list(3)
    # products using this recipe (explicitly linked via recipe_slugs on the product)
    products = [present_product(x) for x in await db.products.find({"recipe_slugs": slug, "status": "PUBLISHED"}, {"_id": 0}).to_list(10)]
    # Fallback: if no explicit links, keyword-match the recipe's ingredient list against product
    # names and search_keywords so the "Shop ingredients" block is populated with the staples a
    # cook would actually need. Never invents a product — only surfaces catalogue items that
    # genuinely match an ingredient line.
    if not products and r.get("ingredients"):
        import re
        tokens: set[str] = set()
        skip = {"salt", "water", "oil", "ghee", "sugar", "to", "taste", "optional", "fresh", "a", "an", "the", "of", "and", "or", "tsp", "tbsp", "cup", "cups", "gram", "grams", "g", "kg", "ml", "l", "piece", "pieces", "small", "medium", "large", "chopped", "sliced", "finely", "roughly", "handful", "pinch", "for", "garnish"}
        for line in (r.get("ingredients") or []):
            for w in re.findall(r"[A-Za-z]+", str(line).lower()):
                if len(w) > 2 and w not in skip:
                    tokens.add(w)
        if tokens:
            regex = re.compile("|".join(sorted(tokens, key=len, reverse=True)[:12]), re.IGNORECASE)
            q = {"status": "PUBLISHED", "variant_primary": {"$ne": False},
                 "$or": [{"name": {"$regex": regex}}, {"search_keywords": {"$regex": regex}}]}
            products = [present_product(x) for x in await db.products.find(q, {"_id": 0}).to_list(6)]
    return {"recipe": r, "related": related, "products": products}


@router.get("/recipes-count")
async def recipes_count():
    c = await db.recipes.count_documents({"status": "PUBLISHED"})
    return {"count": c}


@router.get("/farmers")
async def list_farmers():
    fs = await db.farmer_stories.find({}, {"_id": 0}).to_list(50)
    return {"farmers": fs}


def _text_query(q: str, fields=("name", "description", "category", "subcategory", "search_keywords", "brand")) -> dict:
    """Every word must match at least one field (so "foxtail millet" finds "Organic Foxtail Millet")."""
    words = [w for w in re.split(r"\s+", (q or "").strip()) if w][:6]
    return {"$and": [{"$or": [{f: {"$regex": re.escape(w), "$options": "i"}} for f in fields]} for w in words]} if words else {}


@router.get("/search")
async def search(q: str = "", log: bool = True):
    q = (q or "").strip()[:120]
    empty = {"query": q, "products": [], "recipes": [], "articles": [], "did_you_mean": None, "counts": {}}
    if len(search_engine.normalize(q)) < 2:
        return empty
    now = now_utc()
    base = {"status": "PUBLISHED", "variant_primary": {"$ne": False}}
    ranked = await search_engine.rank_products(q, base, limit=200)
    # pack sizes per variant group so a match shows every available size
    groups = [p.get("variant_group") or p["slug"] for p in ranked]
    sizes: dict = {}
    if groups:
        async for s in db.products.find({"variant_group": {"$in": groups}, "status": "PUBLISHED"},
                                        {"_id": 0, "variant_group": 1, "pack_size": 1, "price": 1}):
            sizes.setdefault(s["variant_group"], []).append(s.get("pack_size"))
    products = []
    for p in ranked[:60]:
        out = present_product(p, now)
        out["match_type"] = p["match_type"]
        out["pack_sizes"] = [x for x in sizes.get(p.get("variant_group") or p["slug"], [p.get("pack_size")]) if x]
        products.append(out)
    qt = search_engine.meaningful(search_engine.tokens(q))
    rx_all = [{"title": {"$regex": rf"\b{re.escape(t)}", "$options": "i"}} for t in qt]
    articles = await db.articles.find({"$and": rx_all}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "summary": 1, "category": 1}).to_list(6) if rx_all else []
    recipes = await db.recipes.find({"$and": rx_all}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "summary": 1, "minutes": 1}).to_list(6) if rx_all else []
    counts: dict = {}
    for p in products:
        counts[p["match_type"]] = counts.get(p["match_type"], 0) + 1
    if log:
        asyncio.create_task(search_engine.log_search(q, products))
    return {"query": q, "products": products, "recipes": recipes, "articles": articles, "counts": counts,
            "did_you_mean": None if products else await search_engine.did_you_mean(q)}


@router.get("/search/suggest")
async def search_suggest(q: str = ""):
    q = (q or "").strip()[:60]
    if len(search_engine.normalize(q)) < 2:
        return {"suggestions": []}
    return {"suggestions": await search_engine.suggest(q)}


# ============================= CART & COMMERCE =============================
def _cart_key(request: Request, user):
    if user:
        return f"user:{user['id']}"
    guest = request.cookies.get(GUEST_COOKIE)
    return f"guest:{guest}" if guest else None


async def _get_or_create_cart(request: Request, response, user):
    if user:
        key = f"user:{user['id']}"
        cart = await db.carts.find_one({"cart_key": key}, {"_id": 0})
        if not cart:
            cart = {"cart_key": key, "items": [], "created_at": now_iso()}
            await db.carts.insert_one(dict(cart))
        return cart, key
    guest = request.cookies.get(GUEST_COOKIE)
    if not guest:
        guest = str(uuid.uuid4())
        response.set_cookie(GUEST_COOKIE, guest, httponly=True, secure=True, samesite="none", path="/", max_age=60 * 86400)
    key = f"guest:{guest}"
    cart = await db.carts.find_one({"cart_key": key}, {"_id": 0})
    if not cart:
        cart = {"cart_key": key, "items": [], "created_at": now_iso()}
        await db.carts.insert_one(dict(cart))
    return cart, key


async def _merge_guest_cart(request: Request, user_id: str):
    guest = request.cookies.get(GUEST_COOKIE)
    if not guest:
        return
    gkey = f"guest:{guest}"
    gcart = await db.carts.find_one({"cart_key": gkey}, {"_id": 0})
    if not gcart or not gcart.get("items"):
        return
    ukey = f"user:{user_id}"
    ucart = await db.carts.find_one({"cart_key": ukey}, {"_id": 0})
    items = ucart["items"] if ucart else []
    by_slug = {i["slug"]: i for i in items}
    for gi in gcart["items"]:
        if gi["slug"] in by_slug and not gi.get("custom_combo"):
            by_slug[gi["slug"]]["qty"] += gi["qty"]
        else:
            by_slug[gi["slug"]] = gi
    await db.carts.update_one({"cart_key": ukey}, {"$set": {"items": list(by_slug.values())}}, upsert=True)
    await db.carts.delete_one({"cart_key": gkey})


COMBO_TIERS = [(5, 10), (3, 5)]  # (min items, % off) — Combo Builder bundle discount
COMBO_CATEGORIES = ("organic-millets-grains", "organic-pulses-dals", "organic-spices")


def combo_discount_pct(n_items: int) -> int:
    return next((pct for n, pct in COMBO_TIERS if n_items >= n), 0)


async def _price_custom_combo(it: dict, now):
    """Price a shopper-built 'My Combo Box' line from its member products (server-side only)."""
    members, total, mrp_total, ok, count = [], 0, 0, True, 0
    for m in (it.get("custom_combo") or {}).get("items", []):
        raw = await db.products.find_one({"slug": m["slug"], "status": "PUBLISHED"}, {"_id": 0})
        if not raw:
            ok = False
            continue
        p = present_product(raw, now)
        q = max(1, int(m.get("qty", 1)))
        avail = available_stock(raw, now)
        members.append({"slug": p["slug"], "name": p["name"], "pack_size": p.get("pack_size"), "price": p["price"],
                        "qty": q, "image": p.get("image"), "in_stock": avail >= q * max(1, int(it.get("qty", 1)))})
        total += p["price"] * q
        mrp_total += (p.get("mrp") or p["price"]) * q
        count += q
        ok = ok and avail >= q * max(1, int(it.get("qty", 1)))
    pct = combo_discount_pct(count)
    price = round(total * (100 - pct) / 100)
    return members, price, mrp_total, pct, ok and bool(members)


async def _price_cart(items: list[dict], donation_amount: int = 0):
    """Server-authoritative pricing. Never trusts client prices. Uses the same effective-price rules as the catalogue."""
    lines = []
    subtotal = 0
    now = now_utc()
    for it in items:
        if it.get("custom_combo"):
            members, price, mrp_total, pct, ok = await _price_custom_combo(it, now)
            if not members:
                continue
            qty = max(1, int(it.get("qty", 1)))
            subtotal += price * qty
            lines.append({
                "slug": it["slug"], "name": "My Combo Box", "price": price, "mrp": mrp_total, "sku": "CUSTOM-COMBO",
                "qty": qty, "image": members[0]["image"], "pack_size": f"{sum(m['qty'] for m in members)} items",
                "line_total": price * qty, "stock": 99 if ok else 0, "in_stock": ok, "is_deal": False, "is_combo": True,
                "custom_combo": True, "combo_discount_pct": pct, "members": members,
            })
            continue
        raw = await db.products.find_one({"slug": it["slug"], "status": "PUBLISHED"}, {"_id": 0})
        if not raw:
            continue
        avail = available_stock(raw, now)
        p = present_product(raw, now)
        qty = max(1, int(it.get("qty", 1)))
        line_total = p["price"] * qty
        subtotal += line_total
        lines.append({
            "slug": p["slug"], "name": p["name"], "price": p["price"], "mrp": p.get("mrp"),
            "sku": p.get("sku") or "", "qty": qty, "image": p.get("image"), "pack_size": p.get("pack_size"),
            "line_total": line_total, "stock": avail, "in_stock": avail >= qty,
            "is_deal": bool(p.get("deal") and p["deal"]["live"]), "is_combo": bool(p.get("is_combo")),
        })
    shipping = 0 if subtotal >= 499 or subtotal == 0 else 49
    tax = 0
    donation = donation_amount if donation_amount in (0, 1, 2) else 0
    grand_total = subtotal + shipping + tax + donation
    return {
        "items": lines, "subtotal": subtotal, "shipping": shipping, "tax": tax,
        "donation_amount": donation, "discount": 0, "grand_total": grand_total,
        "free_shipping_threshold": 499,
    }


@router.get("/csrf")
async def get_csrf(request: Request, response: Response):
    """Issue the double-submit CSRF cookie. Lets the client guarantee it holds a
    token before any mutating call (guest cart adds included), instead of relying
    on an earlier GET /cart having already landed."""
    ensure_csrf_cookie(request, response)
    return {"ok": True}


@router.get("/cart")
async def get_cart(request: Request, response: Response, user=Depends(get_optional_user)):
    ensure_csrf_cookie(request, response)
    cart, _ = await _get_or_create_cart(request, response, user)
    priced = await _price_cart(cart.get("items", []))
    return priced


class CartItemIn(BaseModel):
    slug: str
    qty: int = 1


@router.post("/cart/items")
async def add_cart_item(body: CartItemIn, request: Request, response: Response, user=Depends(get_optional_user)):
    verify_csrf(request)
    p = await db.products.find_one({"slug": body.slug, "status": "PUBLISHED"}, {"_id": 0})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found")
    cart, key = await _get_or_create_cart(request, response, user)
    items = cart.get("items", [])
    found = next((i for i in items if i["slug"] == body.slug), None)
    qty = max(1, body.qty)
    cap = max(0, available_stock(p))
    if cap <= 0:
        raise HTTPException(status_code=409, detail="Sorry, this item is out of stock right now.")
    if found:
        found["qty"] = min(found["qty"] + qty, cap)
    else:
        items.append({"slug": body.slug, "qty": min(qty, cap)})
    await db.carts.update_one({"cart_key": key}, {"$set": {"items": items}})
    return await _price_cart(items)


class ComboMemberIn(BaseModel):
    slug: str
    qty: int = Field(default=1, ge=1, le=10)


class ComboIn(BaseModel):
    items: list[ComboMemberIn] = Field(min_length=2, max_length=12)


@router.get("/combo-builder")
async def combo_builder_catalog():
    """Products shoppers can put in their own box + the bundle discount tiers."""
    now = now_utc()
    docs = await db.products.find({"status": "PUBLISHED", "is_combo": {"$ne": True}, "category": {"$in": list(COMBO_CATEGORIES)}},
                                  {"_id": 0}).sort([("category", 1), ("name", 1), ("price", 1)]).to_list(300)
    return {"products": [present_product(d, now) for d in docs if available_stock(d, now) > 0],
            "categories": list(COMBO_CATEGORIES),
            "tiers": [{"min_items": n, "pct": p} for n, p in sorted(COMBO_TIERS)]}


@router.post("/cart/combo")
async def add_custom_combo(body: ComboIn, request: Request, response: Response, user=Depends(get_optional_user)):
    verify_csrf(request)
    merged: dict = {}
    for m in body.items:
        merged[m.slug] = merged.get(m.slug, 0) + m.qty
    for slug, q in merged.items():
        p = await db.products.find_one({"slug": slug, "status": "PUBLISHED", "is_combo": {"$ne": True}}, {"_id": 0})
        if not p or p.get("category") not in COMBO_CATEGORIES:
            raise HTTPException(status_code=400, detail="One of the chosen items can't go in a combo box.")
        if available_stock(p) < q:
            raise HTTPException(status_code=409, detail=f"Sorry, '{p['name']}' doesn't have enough stock.")
    if sum(merged.values()) < 2:
        raise HTTPException(status_code=400, detail="Pick at least 2 items for your combo box.")
    cart, key = await _get_or_create_cart(request, response, user)
    items = cart.get("items", [])
    items.append({"slug": f"my-combo-{uuid.uuid4().hex[:8]}", "qty": 1,
                  "custom_combo": {"items": [{"slug": s, "qty": q} for s, q in merged.items()]}})
    await db.carts.update_one({"cart_key": key}, {"$set": {"items": items}})
    return await _price_cart(items)


@router.put("/cart/items/{slug}")
async def update_cart_item(slug: str, body: CartItemIn, request: Request, response: Response, user=Depends(get_optional_user)):
    verify_csrf(request)
    cart, key = await _get_or_create_cart(request, response, user)
    items = cart.get("items", [])
    if body.qty <= 0:
        items = [i for i in items if i["slug"] != slug]
    else:
        for i in items:
            if i["slug"] == slug:
                i["qty"] = body.qty
    await db.carts.update_one({"cart_key": key}, {"$set": {"items": items}})
    return await _price_cart(items)


@router.delete("/cart/items/{slug}")
async def delete_cart_item(slug: str, request: Request, response: Response, user=Depends(get_optional_user)):
    verify_csrf(request)
    cart, key = await _get_or_create_cart(request, response, user)
    items = [i for i in cart.get("items", []) if i["slug"] != slug]
    await db.carts.update_one({"cart_key": key}, {"$set": {"items": items}})
    return await _price_cart(items)


class PinIn(BaseModel):
    pin: str


@router.post("/serviceability")
async def serviceability(body: PinIn):
    pin = (body.pin or "").strip()
    if not re.fullmatch(r"[1-9][0-9]{5}", pin):
        raise HTTPException(status_code=400, detail="Please enter a valid 6-digit Indian PIN code.")
    cfg = await db.app_config.find_one({"key": "serviceability"}, {"_id": 0})
    blocked = (cfg or {}).get("blocked_prefixes", [])
    if any(pin.startswith(b) for b in blocked):
        return {"serviceable": False, "cod": False, "message": f"We're not delivering to {pin} yet."}
    return {"serviceable": True, "cod": True, "message": f"Delivery available to {pin}.", "eta_days": "3–6"}


class AddressIn(BaseModel):
    full_name: str
    mobile: str
    address: str
    apartment: str | None = None
    landmark: str | None = None
    city: str
    state: str
    pincode: str
    district: str | None = None
    label: str | None = None  # Home / Work / Other
    is_default: bool | None = None
    locality: str | None = None
    country: str | None = "India"
    place_id: str | None = None
    latitude: float | None = None
    longitude: float | None = None


class OrderIn(BaseModel):
    address: AddressIn
    payment_method: str = "cod"
    donation_amount: int = 0
    save_address: bool = True
    use_coins: bool = False


ORDER_STATUSES = ["PLACED", "CONFIRMED", "PROCESSING", "PACKED", "SHIPPED", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED", "REFUNDED"]


@router.post("/orders")
async def create_order(body: OrderIn, request: Request, response: Response, user=Depends(get_current_user)):
    verify_csrf(request)
    if not re.fullmatch(r"[1-9][0-9]{5}", body.address.pincode.strip()):
        raise HTTPException(status_code=400, detail="Please enter a valid 6-digit Indian PIN code.")
    if not re.fullmatch(r"[6-9][0-9]{9}", body.address.mobile.strip()):
        raise HTTPException(status_code=400, detail="Please enter a valid 10-digit Indian mobile number.")
    online = body.payment_method == "razorpay"
    if body.payment_method not in ("cod", "razorpay"):
        raise HTTPException(status_code=400, detail="Please choose Cash on Delivery or Online Payment.")
    if online and not payments.keys():
        raise HTTPException(status_code=400, detail="Online payment is not available right now. Please choose Cash on Delivery.")

    cart = await db.carts.find_one({"cart_key": f"user:{user['id']}"}, {"_id": 0})
    if not cart or not cart.get("items"):
        raise HTTPException(status_code=400, detail="Your cart is empty.")

    # revalidate stock (deal quantity caps apply while a deal is live)
    for it in cart["items"]:
        if it.get("custom_combo"):
            for m in it["custom_combo"].get("items", []):
                p = await db.products.find_one({"slug": m["slug"], "status": "PUBLISHED"}, {"_id": 0})
                if not p or available_stock(p) < m["qty"] * it["qty"]:
                    raise HTTPException(status_code=409, detail=f"Sorry, '{(p or {}).get('name', m['slug'])}' in your combo box is out of stock or has insufficient quantity.")
            continue
        p = await db.products.find_one({"slug": it["slug"], "status": "PUBLISHED"}, {"_id": 0})
        if not p or available_stock(p) < it["qty"]:
            raise HTTPException(status_code=409, detail=f"Sorry, '{(p or {}).get('name', it['slug'])}' is out of stock or has insufficient quantity.")

    priced = await _price_cart(cart["items"], body.donation_amount)
    order_number = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + str(uuid.uuid4().int)[:6]
    # AaharNest Coins — server decides how many can be used, then takes them atomically
    coins_used, coins_rs = 0, 0.0
    if body.use_coins:
        q = await loyalty.quote(user["id"], priced["subtotal"])
        if q["max_redeemable"] > 0:
            if not await loyalty.redeem(user["id"], order_number, q["max_redeemable"]):
                raise HTTPException(status_code=409, detail="Your coin balance changed. Please review your order and try again.")
            coins_used, coins_rs = q["max_redeemable"], q["discount"]
    grand_total = round(max(0, priced["grand_total"] - coins_rs), 2)
    gateway = None
    if online:
        try:
            gateway = await payments.create_gateway_order(order_number, grand_total)
        except HTTPException:
            if coins_used:  # nothing was placed — give the coins straight back
                await loyalty.on_status({"user_id": user["id"], "order_number": order_number, "coins_redeemed": coins_used}, "CANCELLED")
            raise
    order = {
        "id": str(uuid.uuid4()), "order_number": order_number, "user_id": user["id"],
        "items": priced["items"], "product_subtotal": priced["subtotal"],
        "shipping": priced["shipping"], "tax": priced["tax"], "discount": priced["discount"] + coins_rs,
        "coins_redeemed": coins_used, "coins_discount": coins_rs,
        "donation_amount": priced["donation_amount"], "grand_total": grand_total,
        "payment_method": "razorpay" if online else "cod", "payment_status": "PENDING",
        "status": payments.PENDING if online else "PLACED", "address": body.address.model_dump(),
        "status_history": [{"status": payments.PENDING if online else "PLACED", "at": now_iso()}],
        "created_at": now_iso(), "updated_at": now_iso(),
        "eta": "3–6 business days",
    }
    if online:  # stock stays reserved for the hold; released automatically if unpaid
        order.update({"razorpay_order_id": gateway["id"], "payment_expires_at": payments.hold_until(), "payment_attempts": []})
    await db.orders.insert_one(dict(order))
    if not online:
        try:
            await loyalty.record_pending(order)
        except Exception as e:
            logger.warning(f"coins pending failed for {order_number}: {e}")

    # decrement stock (+ deal quantity while live), bump sales counters used by Customer Favourites
    for line in priced["items"]:
        if line.get("custom_combo"):
            for m in line["members"]:
                await db.products.update_one({"slug": m["slug"]}, {"$inc": {"stock": -m["qty"] * line["qty"], "sales_count": m["qty"] * line["qty"]}})
            continue
        await db.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        if line.get("is_deal"):
            # deal_stock is null when a deal has no quantity cap — only decrement a real number
            await db.products.update_one({"slug": line["slug"], "deal_stock": {"$type": "number"}}, {"$inc": {"deal_stock": -line["qty"]}})

    # record donation separately
    if priced["donation_amount"] > 0:
        await db.donation_contributions.insert_one({
            "id": str(uuid.uuid4()), "user_id": user["id"], "order_number": order_number,
            "amount": priced["donation_amount"], "status": "COLLECTED_PENDING_ALLOCATION",
            "created_at": now_iso(),
        })

    # clear cart
    await db.carts.update_one({"cart_key": f"user:{user['id']}"}, {"$set": {"items": []}})

    # save address
    if body.save_address:
        await _remember_address(user["id"], body.address)

    order.pop("_id", None)
    if online:  # coins pending + invoice follow once the payment is verified (payments.mark_paid)
        return {"order": order, "razorpay": payments.checkout_payload(order, user)}

    # Invoice: generated and emailed out of band so a slow or refused mail provider
    # can never fail a paid order. The PDF is always downloadable from /orders/{n}/invoice.
    asyncio.create_task(_dispatch_invoice(dict(order), user))
    return {"order": order}


# ---------------- INVOICE ----------------
INVOICE_ADMIN_EMAILS = [e.strip() for e in (os.environ.get("INVOICE_ADMIN_EMAILS") or "").split(",") if e.strip()]


async def _dispatch_invoice(order: dict, user: dict) -> None:
    """Build the PDF once, email it to the customer and the AaharNest desk, and record
    the outcome on the order. Never raises — the order is already placed."""
    number = order.get("order_number", "")
    inv_no = invoice_number(number)
    result = {"invoice_no": inv_no, "emailed_customer": False, "emailed_admin": [], "failed": [],
              "attempted_at": now_iso()}
    try:
        pdf = build_invoice_pdf(order, {"email": user.get("email"), "display_name": user.get("display_name")})
        attach = [{"filename": f"{inv_no}.pdf", "content": pdf, "content_type": "application/pdf"}]

        if user.get("email"):
            from growth import site_url
            subject, html = invoice_customer_email_html(order, inv_no, base=await site_url())
            try:
                await send_email(to=user["email"], subject=subject, html=html, attachments=attach)
                result["emailed_customer"] = True
            except Exception as e:
                result["failed"].append(f"customer:{type(e).__name__}")
                logger.warning(f"Invoice email to customer failed for {number}: {e}")

        for dest in INVOICE_ADMIN_EMAILS:
            subject, html = invoice_admin_email_html(order, inv_no, user.get("email"))
            try:
                await send_email(to=dest, subject=subject, html=html, attachments=attach)
                result["emailed_admin"].append(dest)
            except Exception as e:
                result["failed"].append(f"{dest}:{type(e).__name__}")
                logger.warning(f"Invoice email to admin {dest} failed for {number}: {e}")
    except Exception as e:
        result["failed"].append(f"render:{type(e).__name__}")
        logger.error(f"Invoice generation failed for {number}: {e}")

    try:
        await db.orders.update_one({"order_number": number},
                                   {"$set": {"invoice": result, "invoice_no": inv_no}})
    except Exception as e:
        logger.error(f"Could not record invoice status for {number}: {e}")


def _invoice_response(order: dict, customer: dict | None) -> FileResponse:
    if not payments.invoiceable(order):
        raise HTTPException(status_code=409, detail="The invoice is issued once the payment is received.")
    inv_no = order.get("invoice_no") or invoice_number(order.get("order_number", ""))
    pdf = build_invoice_pdf(order, customer)
    return FileResponse(
        content=pdf, media_type="application/pdf",
        headers={"Content-Disposition": f'attachment; filename="{inv_no}.pdf"',
                 "Cache-Control": "no-store"},
    )


@router.get("/orders/{order_number}/invoice")
async def download_invoice(order_number: str, user=Depends(get_current_user)):
    """The customer's own invoice. Ownership is enforced by the user_id filter."""
    o = await db.orders.find_one({"order_number": order_number, "user_id": user["id"]}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    return _invoice_response(o, {"email": user.get("email"), "display_name": user.get("display_name")})


@router.get("/admin/orders/{order_number}/invoice")
async def admin_download_invoice(order_number: str, admin=Depends(get_admin_user)):
    o = await db.orders.find_one({"order_number": order_number}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    cust = await db.users.find_one({"id": o.get("user_id")}, {"_id": 0, "email": 1, "display_name": 1}) or {}
    return _invoice_response(o, cust)


@router.get("/orders")
async def list_orders(user=Depends(get_current_user)):
    await payments.expire_stale(user["id"])
    orders = await db.orders.find({"user_id": user["id"]}, {"_id": 0}).sort("created_at", -1).to_list(100)
    return {"orders": orders}


@router.get("/orders/{order_number}")
async def get_order(order_number: str, user=Depends(get_current_user)):
    await payments.expire_stale(user["id"])
    o = await db.orders.find_one({"order_number": order_number, "user_id": user["id"]}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    return {"order": o}


# ============================= ACCOUNT =============================
class ProfileIn(BaseModel):
    display_name: str | None = None
    city: str | None = None
    language: str | None = None


# ---------------- AaharNest Coins (customer) ----------------
@router.get("/coins/config")
async def coins_public_config():
    c = await loyalty.config()
    return {k: c[k] for k in ("enabled", "earn_pct", "coin_value", "max_redeem_pct", "min_redeem")}


@router.get("/me/coins")
async def my_coins(user=Depends(get_current_user)):
    return await loyalty.wallet(user["id"])


@router.get("/me/coins/quote")
async def my_coins_quote(user=Depends(get_current_user)):
    cart = await db.carts.find_one({"cart_key": f"user:{user['id']}"}, {"_id": 0}) or {}
    priced = await _price_cart(cart.get("items", []))
    return await loyalty.quote(user["id"], priced["subtotal"])


# ---------------- Mobile verification (customer) ----------------
class MobileIn(BaseModel):
    mobile: str = Field(max_length=20)


class MobileCodeIn(BaseModel):
    code: str = Field(min_length=4, max_length=8)


@router.post("/me/mobile/request")
async def mobile_request(body: MobileIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    u = await db.users.find_one({"id": user["id"]}, {"_id": 0})
    try:
        return await mobile_verify.request_code(u, body.mobile, " ".join(request.headers.get(h, "") for h in ("x-forwarded-host", "origin", "host")))
    except ValueError as e:
        if str(e) == "locked":
            raise HTTPException(status_code=409, detail="Your verified mobile number can't be changed here. Please contact support to correct it.")
        raise HTTPException(status_code=400, detail=str(e))


@router.post("/me/mobile/verify")
async def mobile_verify_code(body: MobileCodeIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    u = await db.users.find_one({"id": user["id"]}, {"_id": 0})
    if u.get("mobile_verified"):
        raise HTTPException(status_code=409, detail="Your mobile number is already verified.")
    try:
        m = await mobile_verify.verify_code(u, body.code)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    from studio_security import audit
    await audit("customer.mobile_verified", actor={"id": u["id"], "email": u["email"], "roles": ["customer"]}, request=request,
                target_type="user", target_id=u["id"], meta={"mobile_last4": m[-4:]})
    return {"mobile": m, "mobile_verified": True}


@router.get("/config/maps")
async def maps_config():
    """Browser key (restrict it by HTTP referrer + Places API in Google Cloud). Empty → manual entry only."""
    return {"key": os.environ.get("GOOGLE_MAPS_BROWSER_KEY", "")}


@router.put("/me/profile")
async def update_profile(body: ProfileIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    updates = {k: v for k, v in body.model_dump().items() if v is not None}
    updates["updated_at"] = now_iso()
    await db.users.update_one({"id": user["id"]}, {"$set": updates})
    u = await db.users.find_one({"id": user["id"]}, {"_id": 0})
    return {"user": public_user(u)}


class PreferencesIn(BaseModel):
    dietary_preference: str | None = None
    cuisine_preferences: list[str] | None = None
    meal_preferences: list[str] | None = None
    allergies: list[str] | None = None
    notification_new_recipe: bool | None = None


@router.get("/me/preferences")
async def get_preferences(user=Depends(get_current_user)):
    pref = await db.user_preferences.find_one({"user_id": user["id"]}, {"_id": 0})
    return {"preferences": pref or {}}


@router.put("/me/preferences")
async def set_preferences(body: PreferencesIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    updates = {k: v for k, v in body.model_dump().items() if v is not None}
    await db.user_preferences.update_one({"user_id": user["id"]}, {"$set": {"user_id": user["id"], **updates, "updated_at": now_iso()}}, upsert=True)
    pref = await db.user_preferences.find_one({"user_id": user["id"]}, {"_id": 0})
    return {"preferences": pref}


def _addr_key(a: dict) -> tuple:
    norm = lambda v: re.sub(r"[\s,.]+", " ", str(v or "")).strip().lower()  # noqa: E731
    return tuple(norm(a.get(k)) for k in ("full_name", "mobile", "address", "apartment", "pincode"))


ADDRESS_LABELS = ("Home", "Work", "Parents", "Other")


async def _remember_address(user_id: str, address) -> None:
    """Save the order's delivery address for next time — reusing an identical saved
    address (and marking it last used) instead of creating duplicates."""
    data = address.model_dump()
    make_default = bool(data.pop("is_default", None))
    if (data.get("label") or "").strip() not in ADDRESS_LABELS:
        data.pop("label", None)  # blank/unknown → keep the existing nickname (same rule as /me/addresses)
    key = _addr_key(data)
    existing = await db.addresses.find({"user_id": user_id}, {"_id": 0}).to_list(50)
    match = next((a for a in existing if _addr_key(a) == key), None)
    if make_default and existing:
        await db.addresses.update_many({"user_id": user_id}, {"$set": {"is_default": False}})
    if match:
        await db.addresses.update_one({"id": match["id"], "user_id": user_id},
                                      {"$set": {**data, "last_used_at": now_iso(), **({"is_default": True} if make_default else {})}})
    else:
        await db.addresses.insert_one({"id": str(uuid.uuid4()), "user_id": user_id, **data, "is_default": make_default or not existing,
                                       "created_at": now_iso(), "last_used_at": now_iso()})


_PIN_CACHE: dict = {}


def _state_name(s: str) -> str:
    s = re.sub(r"\band\b", "&", (s or "").strip())
    return {"Delhi": "Delhi", "Jammu & Kashmir": "Jammu & Kashmir"}.get(s, s)


@router.get("/pincode/{pin}")
async def pincode_lookup(pin: str, request: Request):
    """City / district / state for an Indian PIN (India Post public directory, cached).
    Used only to pre-fill the address form; customers can still edit every field."""
    if not re.fullmatch(r"[1-9]\d{5}", pin):
        raise HTTPException(status_code=400, detail="Enter a valid 6-digit PIN code.")
    rate_limit(f"pin:{client_ip(request)}", 60, 60)
    if pin in _PIN_CACHE:
        return _PIN_CACHE[pin]
    out = {"pin": pin, "found": False}
    try:
        async with httpx.AsyncClient(timeout=6) as c:
            r = await c.get(f"https://api.postalpincode.in/pincode/{pin}")
        offices = (r.json() or [{}])[0].get("PostOffice") or [] if r.status_code == 200 else []
        if offices:
            o = next((x for x in offices if x.get("DeliveryStatus") == "Delivery"), offices[0])
            block = (o.get("Block") or "").strip()
            out = {"pin": pin, "found": True, "district": o.get("District") or "",
                   "city": block if block and block.upper() != "NA" else (o.get("District") or ""),
                   "state": _state_name(o.get("State") or "")}
    except Exception as e:  # lookup is a convenience — never block checkout
        logger.warning("pincode lookup failed: %s", type(e).__name__)
        return out
    if len(_PIN_CACHE) > 5000:
        _PIN_CACHE.clear()
    _PIN_CACHE[pin] = out
    return out


@router.get("/me/addresses")
async def list_addresses(user=Depends(get_current_user)):
    a = await db.addresses.find({"user_id": user["id"]}, {"_id": 0}).to_list(50)
    # default first, then most recently used / created
    a = [x for x in a if x.get("is_default")] + sorted([x for x in a if not x.get("is_default")],
                                                       key=lambda x: x.get("last_used_at") or x.get("created_at") or "", reverse=True)
    return {"addresses": a}


@router.post("/me/addresses")
async def add_address(body: AddressIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    _validate_address(body)
    first = await db.addresses.count_documents({"user_id": user["id"]}) == 0
    doc = {"id": str(uuid.uuid4()), "user_id": user["id"], **body.model_dump(), "created_at": now_iso()}
    doc["is_default"] = bool(body.is_default) or first
    if doc["is_default"]:
        await db.addresses.update_many({"user_id": user["id"]}, {"$set": {"is_default": False}})
    await db.addresses.insert_one(dict(doc))
    doc.pop("_id", None)
    return {"address": doc}


INDIAN_STATES = {
    "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh", "Goa", "Gujarat", "Haryana", "Himachal Pradesh",
    "Jharkhand", "Karnataka", "Kerala", "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha",
    "Punjab", "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand", "West Bengal",
    "Andaman and Nicobar Islands", "Chandigarh", "Dadra and Nagar Haveli and Daman and Diu", "Delhi", "Jammu and Kashmir",
    "Ladakh", "Lakshadweep", "Puducherry",
}


def _validate_address(body: AddressIn):
    if not re.fullmatch(r"[1-9][0-9]{5}", (body.pincode or "").strip()):
        raise HTTPException(status_code=400, detail="Please enter a valid 6-digit PIN code.")
    if not re.fullmatch(r"(\+?91)?[6-9][0-9]{9}", re.sub(r"[\s-]", "", body.mobile or "")):
        raise HTTPException(status_code=400, detail="Please enter a valid 10-digit Indian mobile number.")
    if body.state.replace(" & ", " and ") not in INDIAN_STATES:
        raise HTTPException(status_code=400, detail="Please choose a state or union territory from the list.")
    if body.label and body.label not in ADDRESS_LABELS:
        raise HTTPException(status_code=400, detail="Label must be Home, Work, Parents or Other.")


@router.put("/me/addresses/{address_id}")
async def update_address(address_id: str, body: AddressIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    _validate_address(body)
    upd = {k: v for k, v in body.model_dump().items() if k != "is_default"}
    if body.is_default:
        await db.addresses.update_many({"user_id": user["id"]}, {"$set": {"is_default": False}})
        upd["is_default"] = True
    res = await db.addresses.update_one({"id": address_id, "user_id": user["id"]}, {"$set": {**upd, "updated_at": now_iso()}})
    if not res.matched_count:
        raise HTTPException(status_code=404, detail="Address not found.")
    return {"address": await db.addresses.find_one({"id": address_id}, {"_id": 0, "user_id": 0})}


@router.post("/me/addresses/{address_id}/default")
async def default_address(address_id: str, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    if not await db.addresses.find_one({"id": address_id, "user_id": user["id"]}):
        raise HTTPException(status_code=404, detail="Address not found.")
    await db.addresses.update_many({"user_id": user["id"]}, {"$set": {"is_default": False}})
    await db.addresses.update_one({"id": address_id}, {"$set": {"is_default": True}})
    return {"status": "ok"}


@router.delete("/me/addresses/{address_id}")
async def delete_address(address_id: str, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.addresses.delete_one({"id": address_id, "user_id": user["id"]})
    return {"status": "ok"}


@router.get("/me/saved-recipes")
async def get_saved(user=Depends(get_current_user)):
    saved = await db.saved_recipes.find({"user_id": user["id"]}, {"_id": 0}).to_list(200)
    slugs = [s["recipe_slug"] for s in saved]
    recs = await db.recipes.find({"slug": {"$in": slugs}}, {"_id": 0, "title": 1, "slug": 1, "image": 1, "minutes": 1, "summary": 1}).to_list(200)
    return {"saved": recs}


class SaveIn(BaseModel):
    recipe_slug: str


@router.post("/me/saved-recipes")
async def save_recipe(body: SaveIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.saved_recipes.update_one(
        {"user_id": user["id"], "recipe_slug": body.recipe_slug},
        {"$set": {"user_id": user["id"], "recipe_slug": body.recipe_slug, "created_at": now_iso()}}, upsert=True)
    return {"status": "ok"}


@router.delete("/me/saved-recipes/{recipe_slug}")
async def unsave_recipe(recipe_slug: str, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.saved_recipes.delete_one({"user_id": user["id"], "recipe_slug": recipe_slug})
    return {"status": "ok"}


@router.get("/me/wishlist")
async def get_wishlist(user=Depends(get_current_user)):
    w = await db.wishlist.find({"user_id": user["id"]}, {"_id": 0}).to_list(200)
    slugs = [x["product_slug"] for x in w]
    products = [present_product(p) for p in await db.products.find({"slug": {"$in": slugs}, "status": "PUBLISHED"}, {"_id": 0}).to_list(200)]
    return {"wishlist": products}


class WishIn(BaseModel):
    product_slug: str


@router.post("/me/wishlist")
async def add_wishlist(body: WishIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.wishlist.update_one(
        {"user_id": user["id"], "product_slug": body.product_slug},
        {"$set": {"user_id": user["id"], "product_slug": body.product_slug, "created_at": now_iso()}}, upsert=True)
    return {"status": "ok"}


@router.delete("/me/wishlist/{product_slug}")
async def remove_wishlist(product_slug: str, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.wishlist.delete_one({"user_id": user["id"], "product_slug": product_slug})
    return {"status": "ok"}


def _deletion_date():
    """3 business days from now."""
    d = datetime.now(timezone.utc)
    added = 0
    while added < 3:
        d += timedelta(days=1)
        if d.weekday() < 5:
            added += 1
    return d


@router.post("/me/delete")
async def request_deletion(request: Request, response: Response, user=Depends(get_current_user)):
    verify_csrf(request)
    dt = _deletion_date()
    await db.users.update_one({"id": user["id"]}, {"$set": {"account_status": "DELETION_PENDING", "deletion_date": dt.isoformat(), "updated_at": now_iso()}})
    await revoke_all_sessions(user["id"])
    clear_auth_cookies(response)
    return {"status": "scheduled", "deletion_date": dt.isoformat()}


@router.post("/me/delete/cancel")
async def cancel_deletion(request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    await db.users.update_one({"id": user["id"]}, {"$set": {"account_status": "ACTIVE", "deletion_date": None, "updated_at": now_iso()}})
    return {"status": "ok"}


# ============================= SUPPORT =============================
class SupportIn(BaseModel):
    name: str
    email: EmailStr
    subject: str
    category: str
    message: str
    website: str | None = None  # honeypot


@router.post("/support")
async def support(body: SupportIn, request: Request):
    rate_limit(f"support:{client_ip(request)}", 5, 600)
    if body.website:  # honeypot filled -> bot
        return {"status": "ok"}
    if len(body.message.strip()) < 5:
        raise HTTPException(status_code=400, detail="Please add a little more detail to your message.")
    await db.support_requests.insert_one({
        "id": str(uuid.uuid4()), "name": body.name.strip(), "email": body.email.lower(),
        "subject": body.subject.strip(), "category": body.category, "message": body.message.strip(),
        "status": "OPEN", "created_at": now_iso(),
    })
    return {"status": "ok", "message": "Thanks for reaching out. AaharNest Support will get back to you soon."}


# ============================= MEDIA (admin upload / public serve) =============================
_ALLOWED_IMG = {"jpg", "jpeg", "png", "webp", "gif"}


@router.post("/admin/upload-image")
async def admin_upload_image(request: Request, file: UploadFile = File(...), admin=Depends(get_admin_user)):
    verify_csrf(request)
    ext = (file.filename.rsplit(".", 1)[-1] if "." in (file.filename or "") else "").lower()
    if ext not in _ALLOWED_IMG:
        raise HTTPException(status_code=400, detail="Please upload a JPG, PNG, WEBP or GIF image.")
    data = await file.read()
    if len(data) > 8 * 1024 * 1024:
        raise HTTPException(status_code=400, detail="Image is too large. Please keep it under 8 MB.")
    from studio_ops import validate_upload
    validate_upload(file.filename, data, {"jpg": [b"\xff\xd8\xff"], "jpeg": [b"\xff\xd8\xff"], "png": [b"\x89PNG\r\n\x1a\n"],
                                          "webp": [b"RIFF"], "gif": [b"GIF87a", b"GIF89a"]}, 8)
    path = f"{storage.APP_NAME}/products/{uuid.uuid4()}.{ext}"
    content_type = storage.MIME_TYPES.get(ext, file.content_type or "application/octet-stream")
    try:
        result = await asyncio.to_thread(storage.put_object, path, data, content_type)
    except Exception:
        raise HTTPException(status_code=503, detail="Could not upload the image right now. Please try again.")
    stored_path = result.get("path", path)
    await db.media.insert_one({
        "id": str(uuid.uuid4()), "storage_path": stored_path, "content_type": content_type,
        "original_filename": file.filename, "size": result.get("size", len(data)),
        "is_deleted": False, "created_at": now_iso(),
    })
    return {"path": stored_path, "url": f"/api/files/{stored_path}"}


@router.get("/files/{path:path}")
async def serve_file(path: str):
    # originals / enhanced bases are private — served only via the Studio route
    if "/private/" in f"/{path}" or path.startswith("private/"):
        raise HTTPException(status_code=404, detail="File not found")
    try:
        data, content_type = await asyncio.to_thread(storage.get_object, path)
    except Exception:
        raise HTTPException(status_code=404, detail="File not found")
    return FileResponse(content=data, media_type=content_type, headers={"Cache-Control": "public, max-age=31536000, immutable"})


# ============================= ADMIN STUDIO =============================
def _slugify(s: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", (s or "").lower()).strip("-")


def _with_discount(doc: dict) -> dict:
    mrp, price = doc.get("mrp") or 0, doc.get("price") or 0
    doc["discount"] = discount_pct(mrp, price)
    return doc


async def _apply_pricing_rules(doc: dict) -> dict:
    """One pricing system: combos derive price from members; discount % input derives price from MRP."""
    pct_in = doc.pop("apply_discount_pct", None)
    if doc.get("is_combo") and doc.get("combo_items"):
        members = await resolve_combo_members(doc["combo_items"])
        if not members:
            raise HTTPException(status_code=400, detail="Add at least one product to the Combo Box.")
        pr = combo_pricing(members, doc.get("combo_discount_pct") or 0)
        doc["mrp"], doc["price"] = pr["items_total"], pr["combo_price"]
        doc["category"] = doc.get("category") or "combos"
        doc["product_type"] = "Combo Box"
    elif pct_in is not None and doc.get("mrp"):
        doc["price"] = price_from_mrp(doc["mrp"], pct_in)
    return _with_discount(doc)


class ComboItemIn(BaseModel):
    slug: str
    qty: int = 1


class AdminProductIn(BaseModel):
    name: str
    slug: str | None = None
    sku: str | None = ""
    category: str
    subcategory: str | None = ""
    brand: str | None = "AaharNest"
    price: int = 0
    mrp: int | None = None
    apply_discount_pct: float | None = None
    stock: int = 0
    out_of_stock: bool = False
    low_stock_threshold: int | None = None
    pack_size: str | None = ""
    net_quantity: str | None = ""
    weight: int | None = 0
    unit: str | None = "g"
    image: str | None = ""
    images: list[str] | None = None
    short_description: str | None = ""
    description: str | None = ""
    ingredients: str | None = ""
    nutrition: list[dict] | None = None
    storage: str | None = ""
    shelf_life: str | None = ""
    country_of_origin: str | None = "India"
    origin: str | None = ""
    origin_region: str | None = None
    organic_status: bool = False
    certification: str | None = ""
    certification_number: str | None = ""
    fssai_number: str | None = ""
    manufacturer: str | None = ""
    farmer_connected: bool = False
    product_type: str | None = ""
    dietary: list[str] | None = None
    rating: float | None = None
    rating_count: int | None = None
    is_new: bool = False
    featured: bool = False
    top_seller_rank: int | None = None
    sales_count: int | None = None
    is_combo: bool = False
    combo_items: list[ComboItemIn] | None = None
    combo_discount_pct: float | None = 0
    badges: list[str] | None = None
    recipe_slugs: list[str] | None = None
    campaign_slug: str | None = None
    seo_title: str | None = ""
    seo_description: str | None = ""
    search_keywords: str | None = ""
    status: str = "PUBLISHED"


@router.get("/admin/stats")
async def admin_stats(admin=Depends(get_admin_user)):
    return {
        "products": await db.products.count_documents({}),
        "categories": await db.categories.count_documents({}),
        "campaigns": await db.campaigns.count_documents({}),
        "orders": await db.orders.count_documents({}),
        "customers": await db.users.count_documents({"role": {"$ne": "admin"}}),
    }


@router.get("/admin/products")
async def admin_list_products(admin=Depends(get_admin_user)):
    now = now_utc()
    products = [present_product(p, now, admin=True) for p in await db.products.find({}, {"_id": 0}).sort("updated_at", -1).to_list(500)]
    return {"products": products}


# ---------------- INVENTORY (SKU + stock + out-of-stock) ----------------
class InventoryPatchIn(BaseModel):
    sku: str | None = None
    stock: int | None = None
    out_of_stock: bool | None = None
    low_stock_threshold: int | None = None


@router.get("/admin/inventory")
async def admin_inventory(admin=Depends(get_admin_user), q: str | None = None, filter: str | None = None):
    """Flat inventory view: every variant (including extra pack sizes) with its SKU,
    counted stock and effective availability."""
    now = now_utc()
    query: dict = {}
    if q:
        rx = {"$regex": re.escape(q.strip()), "$options": "i"}
        query["$or"] = [{"name": rx}, {"sku": rx}, {"slug": rx}]
    rows = []
    for p in await db.products.find(query, {"_id": 0}).sort("name", 1).to_list(1000):
        avail = available_stock(p, now)
        rows.append({
            "slug": p.get("slug"), "name": p.get("name"), "image": p.get("image"),
            "sku": p.get("sku") or "", "category": p.get("category"),
            "pack_size": p.get("pack_size") or "", "price": p.get("price"),
            "stock": int(p.get("stock") or 0),
            "available": avail,
            "out_of_stock": bool(p.get("out_of_stock")) or int(p.get("stock") or 0) <= 0,
            "manual_out_of_stock": bool(p.get("out_of_stock")),
            "low_stock": low_stock(p),
            "low_stock_threshold": p.get("low_stock_threshold") if p.get("low_stock_threshold") not in (None, "") else DEFAULT_LOW_STOCK_THRESHOLD,
            "status": p.get("status"), "is_combo": bool(p.get("is_combo")),
            "variant_primary": p.get("variant_primary", True),
            "sales_count": int(p.get("sales_count") or 0),
        })
    if filter == "out":
        rows = [r for r in rows if r["out_of_stock"]]
    elif filter == "low":
        rows = [r for r in rows if r["low_stock"] and not r["out_of_stock"]]
    elif filter == "in":
        rows = [r for r in rows if not r["out_of_stock"]]
    counts = {
        "total": await db.products.count_documents({}),
        "out": await db.products.count_documents({"$or": [{"out_of_stock": True}, {"stock": {"$lte": 0}}]}),
    }
    return {"items": rows, "counts": counts, "default_low_stock_threshold": DEFAULT_LOW_STOCK_THRESHOLD}


@router.patch("/admin/inventory/{slug}")
async def admin_patch_inventory(slug: str, body: InventoryPatchIn, request: Request, admin=Depends(get_admin_user)):
    """Update one product's SKU / stock / out-of-stock override. Partial by design —
    the toggle switch sends only `out_of_stock`."""
    verify_csrf(request)
    existing = await db.products.find_one({"slug": slug}, {"_id": 0})
    if not existing:
        raise HTTPException(status_code=404, detail="Product not found")

    updates: dict = {}
    if body.sku is not None:
        sku = body.sku.strip()
        if sku:
            clash = await db.products.find_one({"sku": sku, "slug": {"$ne": slug}}, {"_id": 0, "name": 1})
            if clash:
                raise HTTPException(status_code=409, detail=f"SKU '{sku}' is already used by '{clash.get('name')}'.")
        updates["sku"] = sku
    if body.stock is not None:
        if body.stock < 0:
            raise HTTPException(status_code=400, detail="Stock cannot be negative.")
        updates["stock"] = int(body.stock)
    if body.out_of_stock is not None:
        updates["out_of_stock"] = bool(body.out_of_stock)
    if body.low_stock_threshold is not None:
        if body.low_stock_threshold < 0:
            raise HTTPException(status_code=400, detail="Low-stock threshold cannot be negative.")
        updates["low_stock_threshold"] = int(body.low_stock_threshold)

    if not updates:
        raise HTTPException(status_code=400, detail="Nothing to update.")
    updates["updated_at"] = now_iso()
    await db.products.update_one({"slug": slug}, {"$set": updates})

    doc = await db.products.find_one({"slug": slug}, {"_id": 0})
    now = now_utc()
    return {"product": {
        "slug": doc["slug"], "sku": doc.get("sku") or "", "stock": int(doc.get("stock") or 0),
        "available": available_stock(doc, now),
        "out_of_stock": bool(doc.get("out_of_stock")) or int(doc.get("stock") or 0) <= 0,
        "manual_out_of_stock": bool(doc.get("out_of_stock")),
        "low_stock": low_stock(doc),
        "low_stock_threshold": doc.get("low_stock_threshold") if doc.get("low_stock_threshold") not in (None, "") else DEFAULT_LOW_STOCK_THRESHOLD,
    }}


@router.post("/admin/products")
async def admin_create_product(body: AdminProductIn, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    doc = body.model_dump()
    doc["slug"] = _slugify(doc.get("slug") or doc["name"])
    if await db.products.find_one({"slug": doc["slug"]}):
        raise HTTPException(status_code=409, detail="A product with this slug already exists.")
    if not doc.get("images"):
        doc["images"] = [doc["image"]] if doc.get("image") else []
    for k in ("badges", "nutrition", "recipe_slugs", "dietary", "combo_items"):
        if doc.get(k) is None:
            doc[k] = []
    if doc.get("rating") is None:
        doc["rating"], doc["rating_count"] = None, 0
    if doc.get("sales_count") is None:
        doc["sales_count"] = 0
    if doc.get("organic_status") and not (doc.get("certification") or "").strip():
        raise HTTPException(status_code=400, detail="Enter the certification body/name before marking a product Organic (verified).")
    doc.update({"is_todays_deal": False, "deal_visible": False, "deal_order": 0, "deal_price": None, "deal_discount": 0,
                "deal_start_at": None, "deal_end_at": None, "deal_badge": "", "deal_stock": None})
    await _apply_pricing_rules(doc)
    doc["id"] = doc["slug"]
    doc["created_at"] = now_iso()
    doc["updated_at"] = now_iso()
    await db.products.insert_one(dict(doc))
    doc.pop("_id", None)
    return {"product": present_product(doc)}


@router.put("/admin/products/{slug}")
async def admin_update_product(slug: str, body: AdminProductIn, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    existing = await db.products.find_one({"slug": slug})
    if not existing:
        raise HTTPException(status_code=404, detail="Product not found")
    doc = body.model_dump()
    doc["slug"] = slug  # slug is immutable on update to keep links stable
    for k in ("badges", "nutrition", "recipe_slugs", "dietary", "combo_items"):
        if doc.get(k) is None:
            doc[k] = []
    if not doc.get("images"):
        doc["images"] = [doc["image"]] if doc.get("image") else existing.get("images", [])
    if doc.get("rating") is None:
        doc["rating"], doc["rating_count"] = existing.get("rating"), existing.get("rating_count", 0)
    if doc.get("sales_count") is None:
        doc["sales_count"] = existing.get("sales_count", 0)
    if doc.get("organic_status") and not (doc.get("certification") or "").strip():
        raise HTTPException(status_code=400, detail="Enter the certification body/name before marking a product Organic (verified).")
    await _apply_pricing_rules(doc)
    doc["updated_at"] = now_iso()
    await db.products.update_one({"slug": slug}, {"$set": doc})
    out = await db.products.find_one({"slug": slug}, {"_id": 0})
    return {"product": present_product(out)}


@router.delete("/admin/products/{slug}")
async def admin_delete_product(slug: str, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    await db.products.delete_one({"slug": slug})
    return {"status": "ok"}


class AdminCampaignIn(BaseModel):
    campaign_name: str
    campaign_slug: str | None = None
    description: str | None = ""
    discount_type: str = "percentage"
    discount_value: int = 0
    max_discount_label: str | None = ""
    cta_text: str | None = "Shop the Offer"
    banner_image: str | None = ""
    theme: str = "launch"
    emoji: str | None = "🌾"
    greeting: str | None = ""
    status: str = "active"
    start_at: str | None = None
    end_at: str | None = None
    # compact animated festival banner
    festival: str | None = ""
    animation_preset: str = "auto"
    animation_intensity: str = "standard"
    heading: str | None = Field(default="", max_length=60)
    subtitle: str | None = Field(default="", max_length=90)
    priority: int = Field(default=0, ge=0, le=100)
    target_category: str | None = ""
    product_slugs: list[str] | None = Field(default=None, max_length=500)


FESTIVAL_KEYS = ("durga-puja", "diwali", "christmas", "new-year", "rath-yatra", "holi", "makar-sankranti")
ANIM_PRESETS = ("auto", "none", *FESTIVAL_KEYS)
ANIM_INTENSITY = ("subtle", "standard", "lively")


def _campaign_clean(doc: dict) -> dict:
    if doc.get("festival") and doc["festival"] not in FESTIVAL_KEYS:
        raise HTTPException(status_code=400, detail="Unknown festival.")
    if doc["animation_preset"] not in ANIM_PRESETS or doc["animation_intensity"] not in ANIM_INTENSITY:
        raise HTTPException(status_code=400, detail="Unknown animation preset or intensity.")
    if doc.get("discount_type") not in ("percentage", "flat") or (doc.get("discount_value") or 0) < 0 \
            or (doc["discount_type"] == "percentage" and doc["discount_value"] > 90):
        raise HTTPException(status_code=400, detail="Discount must be 0–90% or a non-negative flat amount.")
    for k in ("start_at", "end_at"):
        if doc.get(k):
            t = campaign_time(doc[k])
            if not t:
                raise HTTPException(status_code=400, detail="Enter valid start and end dates.")
            doc[k] = t.isoformat()  # stored in UTC; admins enter Asia/Kolkata time
    if doc.get("start_at") and doc.get("end_at") and doc["end_at"] <= doc["start_at"]:
        raise HTTPException(status_code=400, detail="The campaign must end after it starts.")
    return doc


async def _sync_campaign_products(slug: str, slugs: list[str] | None):
    """The campaign's selected products carry its campaign_slug (drives the /shop?offers=1 listing)."""
    if slugs is None:
        return
    slugs = sorted(set(s for s in slugs if s))
    await db.products.update_many({"campaign_slug": slug, "slug": {"$nin": slugs}}, {"$set": {"campaign_slug": None}})
    if slugs:
        await db.products.update_many({"slug": {"$in": slugs}}, {"$set": {"campaign_slug": slug}})


@router.get("/admin/campaigns")
async def admin_list_campaigns(admin=Depends(get_admin_user)):
    campaigns = await db.campaigns.find({}, {"_id": 0}).to_list(100)
    now = datetime.now(timezone.utc)
    for c in campaigns:
        c["product_slugs"] = [p["slug"] async for p in db.products.find({"campaign_slug": c["campaign_slug"]}, {"_id": 0, "slug": 1})]
        c["is_live"] = campaign_live(c, now)
    return {"campaigns": campaigns}


@router.post("/admin/campaigns")
async def admin_create_campaign(body: AdminCampaignIn, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    doc = body.model_dump()
    doc["campaign_slug"] = _slugify(doc.get("campaign_slug") or doc["campaign_name"])
    doc["campaign_id"] = doc["campaign_slug"]
    if not doc["campaign_slug"]:
        raise HTTPException(status_code=400, detail="Give the campaign a name.")
    if await db.campaigns.find_one({"campaign_slug": doc["campaign_slug"]}):
        raise HTTPException(status_code=409, detail="A campaign with this slug already exists.")
    doc["start_at"] = doc.get("start_at") or now_iso()
    doc = _campaign_clean(doc)
    slugs = doc.pop("product_slugs")
    await db.campaigns.insert_one(dict(doc))
    await _sync_campaign_products(doc["campaign_slug"], slugs)
    doc.pop("_id", None)
    return {"campaign": doc}


@router.put("/admin/campaigns/{slug}")
async def admin_update_campaign(slug: str, body: AdminCampaignIn, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    if not await db.campaigns.find_one({"campaign_slug": slug}):
        raise HTTPException(status_code=404, detail="Campaign not found")
    doc = body.model_dump()
    doc["campaign_slug"] = slug
    doc["campaign_id"] = slug
    if not doc.get("start_at"):
        existing = await db.campaigns.find_one({"campaign_slug": slug}, {"_id": 0, "start_at": 1})
        doc["start_at"] = (existing or {}).get("start_at") or now_iso()
    doc = _campaign_clean(doc)
    slugs = doc.pop("product_slugs")
    await db.campaigns.update_one({"campaign_slug": slug}, {"$set": doc})
    await _sync_campaign_products(slug, slugs)
    out = await db.campaigns.find_one({"campaign_slug": slug}, {"_id": 0})
    return {"campaign": out}


@router.delete("/admin/campaigns/{slug}")
async def admin_delete_campaign(slug: str, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    await db.campaigns.delete_one({"campaign_slug": slug})
    await db.products.update_many({"campaign_slug": slug}, {"$set": {"campaign_slug": None}})
    return {"status": "ok"}


@router.get("/admin/orders")
async def admin_list_orders(admin=Depends(get_admin_user)):
    orders = await db.orders.find({}, {"_id": 0}).sort("created_at", -1).to_list(200)
    return {"orders": orders}


class OrderStatusIn(BaseModel):
    status: str


@router.put("/admin/orders/{order_number}/status")
async def admin_update_order(order_number: str, body: OrderStatusIn, request: Request, admin=Depends(get_admin_user)):
    verify_csrf(request)
    if body.status not in ORDER_STATUSES:
        raise HTTPException(status_code=400, detail="Invalid status")
    order = await db.orders.find_one({"order_number": order_number}, {"_id": 0})
    if not order:
        raise HTTPException(status_code=404, detail="Order not found")
    if order.get("status") == payments.PENDING:
        if body.status != "CANCELLED":
            raise HTTPException(status_code=409, detail="This order is awaiting online payment and cannot be fulfilled yet.")
        await payments.release_unpaid(order_number, "Cancelled by admin before payment", actor=admin.get("email", "admin"))
        return {"status": "ok"}
    ts = now_iso()
    await db.orders.update_one(
        {"order_number": order_number},
        {"$set": {"status": body.status, "updated_at": ts},
         "$push": {"status_history": {"status": body.status, "at": ts}}})
    try:
        await loyalty.on_status(order, body.status, actor=admin.get("email", "admin"))
    except Exception as e:
        logger.error(f"coins lifecycle failed for {order_number}: {e}")
        await db.coin_failures.insert_one({"order_number": order_number, "status": body.status, "error": str(e)[:300], "at": ts})
    # notify the customer by email (best-effort, non-blocking failure)
    try:
        from emailer import order_status_email_html, send_email
        from growth import site_url
        cust = await db.users.find_one({"id": order.get("user_id")}, {"_id": 0, "email": 1})
        tmpl = order_status_email_html({**order, "status": body.status}, body.status, base=await site_url())
        if cust and cust.get("email") and tmpl:
            subject, html = tmpl
            await send_email(to=cust["email"], subject=subject, html=html)
    except Exception:
        pass
    return {"status": "ok"}
