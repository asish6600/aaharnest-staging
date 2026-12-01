"""Search & AI Growth Studio extensions: Google OAuth, AI suggestions (human-approved), GEO visibility,
catalogue -> SEO sync, monitoring + alerts, reviewed translations and cron endpoints.

Rules: nothing is auto-published; no metric is shown unless it came from a real source; credentials
and tokens stay server-side (encrypted with the Studio key)."""
import asyncio
import hashlib
import hmac
import json
import logging
import os
import re
import secrets
import time
import uuid
from datetime import datetime, timezone, timedelta
from urllib.parse import urlencode, urlparse

import httpx
from fastapi import APIRouter, Depends, HTTPException, Request, BackgroundTasks
from fastapi.responses import RedirectResponse
from pydantic import BaseModel, Field

from db import db
from studio_security import require_perm, audit, encrypt_secret, decrypt_secret, now_iso
from studio_ops import sections_to_body

logger = logging.getLogger("aaharnest.seo_growth")
router = APIRouter(prefix="/api")
SEO = require_perm("seo.manage")
OAUTH_KEY = "google_oauth"
OAUTH_SCOPES = ["openid", "email", "https://www.googleapis.com/auth/webmasters",
                "https://www.googleapis.com/auth/analytics.readonly", "https://www.googleapis.com/auth/content"]
LANGS = ["en", "hi", "or", "bn", "gu", "ta", "te"]
import ai_provider  # Gemini (AI_PROVIDER / AI_API_KEY / AI_MODEL / SEO_AI_MODEL)

AI_MODEL = ai_provider.text_model("SEO_AI_MODEL")


def _now():
    return datetime.now(timezone.utc)


def _is_super(staff: dict) -> bool:
    return "super_admin" in (staff.get("roles") or [])


# ============================= Google OAuth (server-side web flow) =============================
def _client():
    cid, sec = (os.environ.get("GOOGLE_OAUTH_CLIENT_ID") or "").strip(), (os.environ.get("GOOGLE_OAUTH_CLIENT_SECRET") or "").strip()
    return (cid, sec) if cid and sec else (None, None)


def _allowed_origins() -> set:
    raw = [o.strip().rstrip("/") for o in (os.environ.get("CORS_ORIGINS") or "").split(",")]
    raw += [(os.environ.get("APP_URL") or "").strip().rstrip("/")]
    return {o for o in raw if o and o != "*"}


_tok_cache: dict = {}


async def oauth_doc() -> dict:
    return await db.app_config.find_one({"key": OAUTH_KEY}, {"_id": 0}) or {}


async def oauth_access_token() -> str | None:
    """Fresh access token from the stored refresh token, or None when OAuth is not connected."""
    doc = await oauth_doc()
    if not doc.get("refresh_enc"):
        return None
    if _tok_cache.get("exp", 0) > time.time() + 60 and _tok_cache.get("v") == doc.get("connected_at"):
        return _tok_cache["tok"]
    cid, sec = _client()
    if not cid:
        return None
    async with httpx.AsyncClient(timeout=15) as c:
        r = await c.post("https://oauth2.googleapis.com/token", data={
            "client_id": cid, "client_secret": sec, "refresh_token": decrypt_secret(doc["refresh_enc"]), "grant_type": "refresh_token"})
    if r.status_code != 200:
        await db.app_config.update_one({"key": OAUTH_KEY}, {"$set": {"last_error": f"Token refresh failed ({r.status_code}): {r.text[:200]}", "last_error_at": now_iso()}})
        raise HTTPException(502, "Google rejected the stored authorisation — reconnect Google in Integrations.")
    j = r.json()
    _tok_cache.update(tok=j["access_token"], exp=time.time() + int(j.get("expires_in", 3600)), v=doc.get("connected_at"))
    return j["access_token"]


def _oauth_public(doc: dict) -> dict:
    cid, _ = _client()
    return {"client_configured": bool(cid), "connected": bool(doc.get("refresh_enc")), "google_email": doc.get("email"),
            "scopes": doc.get("scopes") or [], "connected_at": doc.get("connected_at"), "connected_by": doc.get("connected_by"),
            "last_error": doc.get("last_error"), "redirect_path": "/api/studio/seo/google/oauth/callback",
            "allowed_origins": sorted(_allowed_origins())}


@router.get("/studio/seo/google/oauth")
async def oauth_status(staff=Depends(SEO)):
    return _oauth_public(await oauth_doc())


class OAuthStartIn(BaseModel):
    origin: str = Field(..., max_length=200)


@router.post("/studio/seo/google/oauth/start")
async def oauth_start(body: OAuthStartIn, request: Request, staff=Depends(SEO)):
    # REMINDER: DO NOT HARDCODE THE URL, OR ADD ANY FALLBACKS OR REDIRECT URLS, THIS BREAKS THE AUTH
    if not _is_super(staff):
        raise HTTPException(403, "Only a Super Admin can connect the company Google account.")
    cid, _ = _client()
    if not cid:
        raise HTTPException(400, "GOOGLE_OAUTH_CLIENT_ID / GOOGLE_OAUTH_CLIENT_SECRET are not set on the server.")
    origin = body.origin.strip().rstrip("/")
    if origin not in _allowed_origins():
        raise HTTPException(400, f"{origin} is not an allowed Studio origin (add it to CORS_ORIGINS).")
    state = secrets.token_urlsafe(32)
    redirect_uri = f"{origin}/api/studio/seo/google/oauth/callback"
    await db.oauth_states.insert_one({"state_hash": hashlib.sha256(state.encode()).hexdigest(), "staff_id": staff["id"], "staff_email": staff.get("email"),
                                      "redirect_uri": redirect_uri, "expires_at": (_now() + timedelta(minutes=10)).isoformat()})
    url = "https://accounts.google.com/o/oauth2/v2/auth?" + urlencode({
        "client_id": cid, "redirect_uri": redirect_uri, "response_type": "code", "scope": " ".join(OAUTH_SCOPES),
        "access_type": "offline", "prompt": "consent", "include_granted_scopes": "true", "state": state})
    await audit("seo.google_oauth.start", actor=staff, request=request)
    return {"auth_url": url}


def _studio_return(status: str) -> str:
    base = (os.environ.get("ADMIN_APP_URL") or "").rstrip("/")
    return f"{base}/growth-seo?google={status}"


@router.get("/studio/seo/google/oauth/callback")
async def oauth_callback(request: Request, state: str = "", code: str = "", error: str = ""):
    # REMINDER: DO NOT HARDCODE THE URL, OR ADD ANY FALLBACKS OR REDIRECT URLS, THIS BREAKS THE AUTH
    # Studio cookie is SameSite=Strict (not sent on Google's redirect) — the single-use state binds this to the staff member.
    row = await db.oauth_states.find_one_and_delete({"state_hash": hashlib.sha256(state.encode()).hexdigest()}) if state else None
    if not row or row["expires_at"] < now_iso():
        return RedirectResponse(_studio_return("invalid_state"), status_code=302)
    if error or not code:
        return RedirectResponse(_studio_return("denied"), status_code=302)
    cid, sec = _client()
    async with httpx.AsyncClient(timeout=15) as c:
        r = await c.post("https://oauth2.googleapis.com/token", data={"code": code, "client_id": cid, "client_secret": sec,
                                                                       "redirect_uri": row["redirect_uri"], "grant_type": "authorization_code"})
        if r.status_code != 200:
            logger.error("google oauth exchange failed: %s", r.text[:300])
            return RedirectResponse(_studio_return("exchange_failed"), status_code=302)
        tok = r.json()
        ui = await c.get("https://openidconnect.googleapis.com/v1/userinfo", headers={"Authorization": f"Bearer {tok['access_token']}"})
    if not tok.get("refresh_token"):
        return RedirectResponse(_studio_return("no_refresh_token"), status_code=302)
    email = ui.json().get("email") if ui.status_code == 200 else None
    await db.app_config.update_one({"key": OAUTH_KEY}, {"$set": {
        "key": OAUTH_KEY, "refresh_enc": encrypt_secret(tok["refresh_token"]), "email": email, "scopes": (tok.get("scope") or "").split(),
        "connected_at": now_iso(), "connected_by": row.get("staff_email"), "last_error": None}}, upsert=True)
    _tok_cache.clear()
    staff = await db.staff.find_one({"id": row["staff_id"]}, {"_id": 0})
    await audit("seo.google_oauth.connected", actor=staff, request=request, meta={"google_email": email})
    return RedirectResponse(_studio_return("connected"), status_code=302)


@router.post("/studio/seo/google/oauth/disconnect")
async def oauth_disconnect(request: Request, staff=Depends(SEO)):
    if not _is_super(staff):
        raise HTTPException(403, "Only a Super Admin can disconnect the company Google account.")
    doc = await oauth_doc()
    if doc.get("refresh_enc"):
        try:
            async with httpx.AsyncClient(timeout=10) as c:
                await c.post("https://oauth2.googleapis.com/revoke", data={"token": decrypt_secret(doc["refresh_enc"])})
        except httpx.HTTPError:
            pass
    await db.app_config.delete_one({"key": OAUTH_KEY})
    _tok_cache.clear()
    await audit("seo.google_oauth.disconnected", actor=staff, request=request)
    return {"ok": True}


# ============================= AI suggestions (Gemini, human approval) =============================
CLAIMS = {
    "organic claim": r"\borganic(ally)?\b",
    "certification claim": r"\b(certified|certification|certificate)\b",
    "FSSAI claim": r"\bfssai\b",
    "ISO claim": r"\biso\s?\d{3,5}\b",
    "health / medical claim": r"\b(cures?|heals?|healing|treats? (a |the )?\w*\s?(disease|diabetes|illness|condition|pain|infection)s?|prevents? \w*\s?(disease|cancer|diabetes|illness)|immunity|weight[- ]loss|diabet\w*|cholesterol|detox\w*|anti[- ]?inflammatory|medicinal|superfood|lowers? blood|blood sugar)\b",
    "rating / review claim": r"(\b\d(\.\d)?\s?(stars?|/\s?5)\b|\b(rated|top[- ]rated|best[- ]selling|bestseller)\b)",
    "superlative ranking claim": r"(#\s?1\b|\bno\.?\s?1\b|\bnumber one\b|\bbest in (india|odisha)\b|\bguaranteed\b)",
    "nutrition figure": r"(\b\d+(\.\d+)?\s?(g|mg|mcg)\s+(of\s+)?(protein|fibre|fiber|fat|carbs?|carbohydrates?|calcium|iron|sugars?|sodium|omega)\b|\b\d+(\.\d+)?\s?(kcal|calories|%\s?dv)\b)",
    "chemical-free / purity claim": r"\b(chemical[- ]free|pesticide[- ]free|100%\s?pure|no preservatives|preservative[- ]free|unadulterated)\b",
}
RESTRICTED = r"\b(fresh (fruits?|vegetables?|produce)|vegetables?|fruits?|cooked (food|meals?)|ready[- ]to[- ]eat meals?|honey|ghee)\b"
ARTICLE_RESTRICTED = r"\b(buy|order|shop|sell|stock|deliver)\w*\s+(\w+\s){0,3}(fresh (fruits?|vegetables?|produce)|cooked (food|meals?)|honey|ghee)\b"
KINDS = ("meta", "faq", "description", "keywords", "article", "translation")
APPLY_LABEL = {"meta": "SEO title, meta description and image alt", "faq": "Product FAQs (FAQPage structured data)",
               "description": "Product description", "keywords": "Internal keyword plan", "article": "Draft article (not published)",
               "translation": "Reviewed translation — publishes this language version (hreflang + sitemap)"}


def _facts(p: dict) -> dict:
    keep = ("name", "odia_name", "hindi_name", "bengali_name", "category", "subcategory", "product_type", "pack_size", "net_quantity",
            "description", "short_description", "ingredients", "nutrition", "origin", "origin_region", "country_of_origin", "shelf_life",
            "storage", "dietary", "certification", "certification_number", "organic_status", "brand", "manufacturer", "price", "mrp", "aliases")
    f = {k: p.get(k) for k in keep if p.get(k) not in (None, "", [], {})}
    if "to be updated" in str(f.get("certification_number", "")).lower():
        f.pop("certification_number")
    return f


def _source_text(p: dict) -> str:
    """Verified text a claim may legitimately come from (the product name is stripped from generated text instead)."""
    parts = [p.get("description"), p.get("ingredients"), p.get("certification"), p.get("certification_number"), p.get("origin"),
             json.dumps(p.get("nutrition") or [], ensure_ascii=False), p.get("short_description"), p.get("dietary") and json.dumps(p.get("dietary"))]
    txt = " ".join(str(x) for x in parts if x)
    if not p.get("organic_status") and "organic" not in str(p.get("certification") or "").lower():
        txt = re.sub(r"organic", "", txt, flags=re.I)  # 'sourced from organic farms' is not a recorded organic certification
    if "to be updated" in str(p.get("fssai_number") or "").lower() or not p.get("fssai_number"):
        txt = re.sub(r"fssai", "", txt, flags=re.I)
    return txt.lower()


def check_claims(payload, product: dict | None, names: list[str] | None = None, source: str | None = None, restricted: bool = True) -> list[dict]:
    """Server-side guardrail: flags claims not backed by recorded product data and restricted categories.
    `names` are real catalogue names to ignore (e.g. 'Organic Ragi Flour' is a product name, not a claim);
    `source` overrides the verified text (translations may only repeat what the English source says)."""
    text = json.dumps(payload, ensure_ascii=False)
    names = (names or []) + ([product.get(k) for k in ("name", "odia_name", "hindi_name") if product.get(k)] if product else [])
    scrub = text
    for n in sorted({n for n in names if n}, key=len, reverse=True):
        scrub = re.sub(re.escape(n), " ", scrub, flags=re.I)
    src = (source.lower() if source is not None else (_source_text(product) if product else ""))
    flags = []
    for label, pat in CLAIMS.items():
        for m in re.finditer(pat, scrub, flags=re.I):
            if not src or not re.search(pat, src, flags=re.I):
                ctx = re.sub(r"\\n|[\"{}\[\]\\]|,?\s*(type|text|items):?\s*(p|h|ul)?\b", " ", scrub[max(0, m.start() - 50):m.end() + 50])
                flags.append({"type": label, "text": m.group(0), "context": re.sub(r"\s+", " ", ctx).strip()})
                break
    for m in re.finditer(RESTRICTED, scrub, flags=re.I) if restricted else []:
        flags.append({"type": "restricted category", "text": m.group(0)})
        break
    return flags


async def _catalogue_names() -> list[str]:
    return [p["name"] for p in await db.products.find({"status": "PUBLISHED"}, {"_id": 0, "name": 1}).to_list(2000)]


async def suggestion_flags(kind: str, payload: dict, product: dict | None) -> list[dict]:
    if kind == "translation":
        src = " ".join(str(product.get(k) or "") for k in ("name", "description")) if product else ""
        f = check_claims({"back_translation": payload.get("back_translation", "")}, product, source=src, restricted=False)
        return f if payload.get("back_translation") else f + [{"type": "missing back-translation", "text": "reviewer cannot verify meaning"}]
    if kind == "article":
        body = {k: payload.get(k) for k in ("title", "summary", "sections")}
        txt = re.sub(r"\bOrganic(?= [A-Z][a-z])", " ", json.dumps(body, ensure_ascii=False))  # capitalised catalogue-name usage, e.g. "Organic Ragi (Mandia)"
        flags = check_claims(txt, None, names=await _catalogue_names(), restricted=False)
        m = re.search(ARTICLE_RESTRICTED, txt, flags=re.I)
        return flags + ([{"type": "restricted category", "text": m.group(0)}] if m else [])
    return check_claims(payload, product)


SYSTEM = """You are the SEO, AEO and GEO copy assistant for AaharNest, an Indian online store for Odisha-origin traditional
pantry staples (millets, grains, dals, flours, spices, wooden cold-pressed oils such as mustard oil, regional ingredients).
STRICT RULES — breaking any of them makes the output unusable:
1. Use ONLY the facts in the PRODUCT FACTS / CATALOGUE JSON. Never invent certifications (organic, FSSAI, ISO), licence numbers,
   origins, districts, farmers, health or medical benefits, nutrition values, ingredients, ratings, reviews, awards or rankings.
   Never describe a product or its farms as organic unless organic_status is true — the word 'Organic' in a product name is
   only a catalogue name; refer to the product by its name without calling it organic.
2. If a fact is missing, leave it out — never fill gaps.
3. No 'best', '#1', 'guaranteed' or ranking promises. No health claims (immunity, weight loss, diabetes, detox, cures).
4. Never mention or recommend fresh fruits, vegetables, cooked food, honey or ghee as products.
5. Write plain, specific, factual Indian English for real shoppers; prefer genuine search phrasing such as Odia/Hindi product
   names, 'wooden cold-pressed', 'from Odisha', pack size. No keyword stuffing.
6. Respond with ONE JSON object only, no markdown fences, matching the requested schema."""

SCHEMAS = {
    "meta": 'Return {"seo_title": "<=60 chars, include product name and AaharNest", "meta_description": "140-158 chars", "image_alt": "<=125 chars, describes the pack/product literally"}',
    "faq": 'Return {"faqs": [{"q": "a real shopper question", "a": "1-3 sentence answer using only the facts"}]} with 3-5 items. Skip any question the facts cannot answer.',
    "description": 'Return {"description": "80-160 words, factual product description using only the facts; mention local name, pack size, origin and suggested use only if present"}',
    "keywords": 'Return {"primary": "one phrase", "secondary": ["3-6 phrases"], "long_tail": ["4-8 question or long-tail phrases"], "local_names": ["regional names present in the facts"], "avoid": ["irrelevant/generic terms to avoid"], "rationale": "1-2 sentences"}. These are ideas, not search-volume data.',
    "article": 'Return {"title": "<=70 chars", "summary": "<=160 chars meta description", "sections": [{"type": "h"|"p"|"ul", "text": "...", "items": ["for ul only"]}], "linked_products": ["slugs from the catalogue that the article genuinely relates to"]}. 500-900 words, original, educational, about the requested topic and AaharNest\'s real catalogue only. Only link products whose catalogue description clearly matches the topic.',
    "translation": 'Translate the SOURCE product name and description into the target_language for Indian shoppers. Return {"name": "translated name in native script (keep the familiar regional name, e.g. the Odia name, where one exists)", "description": "faithful translation of the source description only — add nothing, remove nothing", "back_translation": "literal English back-translation of your description so a reviewer can verify meaning"}. Keep numbers, pack sizes and brand names unchanged.',
}

_ai_calls: dict = {}


async def _llm(kind: str, context: dict, instructions: str = "") -> dict:
    if not ai_provider.text_enabled():
        raise HTTPException(503, "AI provider is not configured (AI_API_KEY) — AI suggestions are unavailable.")
    prompt = f"TASK: {kind}\n{SCHEMAS[kind]}\n" + (f"EDITOR NOTES: {instructions[:500]}\n" if instructions else "") + \
             "FACTS JSON:\n" + json.dumps(context, ensure_ascii=False, default=str)[:12000]
    try:
        raw, used_model = await asyncio.wait_for(ai_provider.generate_text(SYSTEM, prompt, model=AI_MODEL, json_mode=True,
                                                                           max_tokens=8192, timeout=40, return_model=True),
                                                 timeout=100)
    except (asyncio.TimeoutError, ai_provider.AITimeout):
        raise HTTPException(504, "The AI model took too long — try again.")
    except Exception as e:
        logger.error("seo ai error: %s", str(e)[:200])
        low = str(e).lower()
        msg = ("AI quota exhausted — check the billing/quota of your Gemini API key." if ("quota" in low or "resource_exhausted" in low)
               else "AI service is temporarily unavailable — try again shortly.")
        raise HTTPException(503, msg)
    s = raw if isinstance(raw, str) else str(raw)
    s = re.sub(r"^```(json)?|```$", "", s.strip(), flags=re.M).strip()
    m = re.search(r"\{.*\}", s, flags=re.S)
    try:
        out = json.loads(m.group(0) if m else s)
    except (ValueError, AttributeError):
        raise HTTPException(502, "The AI response was not valid JSON — try again.")
    if isinstance(out, dict):
        out["__model"] = used_model  # provenance: the model that actually answered (fallbacks included)
    return out


def _rate_limit(staff: dict, record: bool = False):
    now = time.time()
    q = [t for t in _ai_calls.get(staff["id"], []) if now - t < 3600]
    if len(q) >= 40:
        raise HTTPException(429, "AI suggestion limit reached (40 per hour). Try again later.")
    if record:
        q.append(now)
    _ai_calls[staff["id"]] = q


class AiGenIn(BaseModel):
    kind: str = Field(..., pattern="^(meta|faq|description|keywords|article|translation)$")
    slug: str | None = Field(None, max_length=120)
    topic: str | None = Field(None, max_length=200)
    lang: str | None = Field(None, pattern="^(hi|or|bn|gu|ta|te)$")
    notes: str = Field("", max_length=500)


LANG_NAMES = {"hi": "Hindi", "or": "Odia", "bn": "Bengali", "gu": "Gujarati", "ta": "Tamil", "te": "Telugu"}
PUBLIC_PRODUCT_FIELDS = {"_id": 0, "i18n": 0, "seo_keywords": 0, "seo_faqs_meta": 0, "description_meta": 0}


async def _published_slugs() -> set:
    return {p["slug"] for p in await db.products.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1}).to_list(2000)}


_STOP = {"how", "to", "the", "and", "a", "of", "in", "at", "for", "is", "vs", "with", "from", "home", "guide", "step", "by", "what", "more", "your", "it", "made"}


async def _catalogue_context(topic: str) -> dict:
    """Most topic-relevant real products (with short facts) so links can only point at the actual catalogue."""
    cats = await db.categories.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1}).to_list(100)
    rows = await db.products.find({"status": "PUBLISHED", "is_combo": {"$ne": True}, "variant_primary": {"$ne": False}},
                                  {"_id": 0, "slug": 1, "name": 1, "odia_name": 1, "category": 1, "pack_size": 1, "description": 1, "origin": 1, "aliases": 1}).to_list(500)
    words = {w for w in re.findall(r"[a-z]+", topic.lower()) if w not in _STOP and len(w) > 2}
    def score(p):
        hay = " ".join(str(p.get(k) or "") for k in ("name", "odia_name", "category", "aliases", "description")).lower()
        return sum(3 if w in (p["name"] + " " + str(p.get("odia_name") or "")).lower() else 1 for w in words if w in hay)
    rows.sort(key=lambda p: -score(p))
    prods = []
    for p in rows[:40]:
        p.pop("aliases", None)
        p["description"] = (p.get("description") or "")[:160]
        prods.append(p)
    return {"store": "AaharNest", "positioning": "Odisha-origin traditional pantry staples, millets, grains, wooden cold-pressed oils, regional ingredients",
            "categories": cats, "relevant_products": prods,
            "note": "Product names such as 'Organic …' are catalogue names only — do not describe products as organic or certified."}


async def _generate(body: AiGenIn, staff: dict) -> dict:
    product = None
    if body.kind == "article":
        if not body.topic:
            raise HTTPException(400, "Enter an article topic.")
        if re.search(RESTRICTED, body.topic, flags=re.I):
            raise HTTPException(400, "That topic involves a category AaharNest does not sell.")
        ctx = {"topic": body.topic, **(await _catalogue_context(body.topic))}
        target = {"type": "article", "id": None, "label": body.topic}
    else:
        if not body.slug:
            raise HTTPException(400, "Choose a product.")
        product = await db.products.find_one({"slug": body.slug}, {"_id": 0})
        if not product:
            raise HTTPException(404, "Product not found")
        if body.kind == "translation":
            if not body.lang:
                raise HTTPException(400, "Choose a language.")
            ctx = {"target_language": LANG_NAMES[body.lang], "source": {k: product.get(k) for k in ("name", "odia_name", "hindi_name", "pack_size", "description") if product.get(k)}}
            target = {"type": "product", "id": body.slug, "label": f"{product['name']} → {LANG_NAMES[body.lang]}", "lang": body.lang}
        else:
            cat = await db.categories.find_one({"slug": product.get("category")}, {"_id": 0, "name": 1}) or {}
            recs = await db.recipes.find({"slug": {"$in": product.get("recipe_slugs") or []}}, {"_id": 0, "title": 1}).to_list(10)
            ctx = {"product": _facts(product), "category_name": cat.get("name"), "linked_recipes": [r["title"] for r in recs]}
            target = {"type": "product", "id": body.slug, "label": product["name"]}
    out = await _llm(body.kind, ctx, body.notes)
    used_model = out.pop("__model", AI_MODEL) if isinstance(out, dict) else AI_MODEL
    _rate_limit(staff, record=True)
    if body.kind == "article":
        real = await _published_slugs()
        asked = [x for x in (out.get("linked_products") or []) if isinstance(x, str)]
        out["linked_products"] = [x for x in asked if x in real][:8]
        if len(asked) != len(out["linked_products"]):
            out["_removed_unknown_products"] = [x for x in asked if x not in real]
    flags = await suggestion_flags(body.kind, out, product)
    current = None
    if product:
        current = {"meta": product.get("seo") or {}, "faq": {"faqs": product.get("seo_faqs") or []}, "description": {"description": product.get("description")},
                   "keywords": product.get("seo_keywords") or {}, "translation": {"english_name": product.get("name"), "english_description": product.get("description"),
                                                                                  **((product.get("i18n") or {}).get(body.lang or "") or {})}}.get(body.kind)
    doc = {"id": str(uuid.uuid4()), "kind": body.kind, "target": target, "payload": out, "current": current,
           "flags": flags, "status": "PENDING", "model": used_model, "notes": body.notes,
           "created_at": now_iso(), "created_by": staff.get("email"), "apply_label": APPLY_LABEL[body.kind]}
    await db.seo_suggestions.insert_one(dict(doc))
    return doc


@router.post("/studio/seo/ai/generate")
async def ai_generate(body: AiGenIn, request: Request, staff=Depends(SEO)):
    _rate_limit(staff)
    doc = await _generate(body, staff)
    await audit("seo.ai.generate", actor=staff, request=request, target_type=doc["target"]["type"], target_id=doc["target"]["id"] or doc["target"]["label"],
                meta={"kind": body.kind, "flags": len(doc["flags"])})
    return doc


ARTICLE_TOPICS = [
    "How wooden cold-pressed (ghani) mustard oil is made, step by step",
    "Cooking with wooden cold-pressed mustard oil in everyday Odia dishes",
    "Wooden cold-pressed vs refined mustard oil: how the processing differs",
    "A shopper's guide to Odisha millets: ragi (mandia), foxtail (kangu) and more",
    "How to cook whole ragi (mandia) at home: porridge, pitha and roti",
    "How to store millets, flours and cold-pressed oils at home",
]


async def top_products(limit: int, lang: str | None = None) -> list[dict]:
    """Best sellers first (Studio rank), then by units sold in real orders; one slug per product name."""
    rows = await db.products.find({"status": "PUBLISHED", "is_combo": {"$ne": True}}, {"_id": 0, "slug": 1, "name": 1, "odia_name": 1, "top_seller_rank": 1, "i18n": 1}).to_list(2000)
    sold = {r["_id"]: r["q"] async for r in db.orders.aggregate([{"$unwind": "$items"}, {"$group": {"_id": "$items.slug", "q": {"$sum": "$items.qty"}}}])}
    rows.sort(key=lambda p: (0 if p.get("top_seller_rank") else 1, p.get("top_seller_rank") or 0, -(sold.get(p["slug"]) or 0), p["name"]))
    seen, out = set(), []
    for p in rows:
        if p["name"].lower() in seen:
            continue
        seen.add(p["name"].lower())
        live = bool(((p.get("i18n") or {}).get(lang or "") or {}).get("reviewed"))
        out.append({"slug": p["slug"], "name": p["name"], "odia_name": p.get("odia_name"), "rank": p.get("top_seller_rank"), "units_sold": sold.get(p["slug"], 0), "translated": live})
        if len(out) >= limit:
            break
    return out


@router.get("/studio/seo/ai/presets")
async def ai_presets(lang: str = "or", limit: int = 20, staff=Depends(SEO)):
    pend = {s["target"]["id"] for s in await db.seo_suggestions.find({"kind": "translation", "status": "PENDING", "target.lang": lang}, {"_id": 0, "target": 1}).to_list(500)}
    prods = await top_products(min(limit, 50), lang)
    for p in prods:
        p["draft_pending"] = p["slug"] in pend
    return {"article_topics": ARTICLE_TOPICS, "top_products": prods, "lang": lang,
            "ranking_note": "Ranked by your Best Seller rank, then by units sold in orders. Duplicate pack sizes are collapsed to one product."}


class BatchIn(BaseModel):
    kind: str = Field(..., pattern="^(article|translation)$")
    topics: list[str] = Field(default_factory=list, max_length=30)
    slugs: list[str] = Field(default_factory=list, max_length=50)
    lang: str | None = Field(None, pattern="^(hi|or|bn|gu|ta|te)$")


async def _run_batch(job_id: str, items: list[AiGenIn], staff: dict):
    sem = asyncio.Semaphore(3)

    async def one(it: AiGenIn):
        async with sem:
            try:
                d = await _generate(it, staff)
                await db.seo_batches.update_one({"id": job_id}, {"$inc": {"done": 1}, "$push": {"suggestion_ids": d["id"]}})
            except HTTPException as e:
                await db.seo_batches.update_one({"id": job_id}, {"$inc": {"failed": 1}, "$push": {"errors": f"{it.slug or it.topic}: {e.detail}"}})
    await asyncio.gather(*(one(i) for i in items))
    await db.seo_batches.update_one({"id": job_id}, {"$set": {"status": "DONE", "finished_at": now_iso()}})


@router.post("/studio/seo/ai/batch")
async def ai_batch(body: BatchIn, request: Request, bg: BackgroundTasks, staff=Depends(SEO)):
    if body.kind == "article":
        topics = [t.strip()[:200] for t in body.topics if t.strip()]
        if not topics:
            raise HTTPException(400, "Add at least one topic.")
        if len(topics) > 10:
            raise HTTPException(400, "Up to 10 topics per batch.")
        items = [AiGenIn(kind="article", topic=t) for t in topics]
    else:
        if not body.lang or not body.slugs:
            raise HTTPException(400, "Choose a language and products.")
        real = await _published_slugs()
        items = [AiGenIn(kind="translation", slug=s, lang=body.lang) for s in dict.fromkeys(body.slugs) if s in real]
    q = [t for t in _ai_calls.get(staff["id"], []) if time.time() - t < 3600]
    if len(q) + len(items) > 40:
        raise HTTPException(429, f"This batch needs {len(items)} AI calls; {max(0, 40 - len(q))} remain this hour.")
    job = {"id": str(uuid.uuid4()), "kind": body.kind, "lang": body.lang, "total": len(items), "done": 0, "failed": 0, "errors": [], "suggestion_ids": [],
           "status": "RUNNING", "started_at": now_iso(), "created_by": staff.get("email")}
    await db.seo_batches.insert_one(dict(job))
    bg.add_task(_run_batch, job["id"], items, staff)
    await audit("seo.ai.batch", actor=staff, request=request, meta={"kind": body.kind, "lang": body.lang, "count": len(items)})
    return job


@router.get("/studio/seo/ai/batch/{job_id}")
async def ai_batch_status(job_id: str, staff=Depends(SEO)):
    j = await db.seo_batches.find_one({"id": job_id}, {"_id": 0})
    if not j:
        raise HTTPException(404, "Batch not found")
    return j


@router.get("/studio/seo/ai/suggestions")
async def ai_list(status: str = "PENDING", kind: str = "", staff=Depends(SEO)):
    q = {} if status == "ALL" else {"status": status}
    if kind in KINDS:
        q["kind"] = kind
    rows = await db.seo_suggestions.find(q, {"_id": 0}).sort("created_at", -1).limit(200).to_list(200)
    base = {"kind": q["kind"]} if "kind" in q else {}
    counts = {s: await db.seo_suggestions.count_documents({**base, "status": s}) for s in ("PENDING", "APPROVED", "REJECTED")}
    return {"suggestions": rows, "counts": counts}


class ApproveIn(BaseModel):
    payload: dict


async def _apply(s: dict, payload: dict, staff: dict):
    kind, slug = s["kind"], s["target"].get("id")
    stamp = {"approved_at": now_iso(), "approved_by": staff.get("email")}
    if kind == "article":
        title = str(payload.get("title") or "").strip()[:120]
        if not title:
            raise HTTPException(400, "Article title is required.")
        aslug = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")[:80]
        if await db.articles.find_one({"slug": aslug}):
            aslug = f"{aslug}-{secrets.token_hex(2)}"
        secs = [x for x in (payload.get("sections") or []) if isinstance(x, dict) and x.get("type") in ("h", "p", "ul")]
        real = await _published_slugs()
        links = [x for x in (payload.get("linked_products") or []) if x in real][:8]
        lead = await db.products.find_one({"slug": links[0]}, {"_id": 0, "image": 1, "name": 1}) if links else None
        words = sum(len(str(x.get("text") or "").split()) + sum(len(str(i).split()) for i in (x.get("items") or [])) for x in secs)
        await db.articles.insert_one({"id": aslug, "slug": aslug, "kind": "article", "title": title, "summary": str(payload.get("summary") or "")[:200],
                                      "sections": secs, "body": sections_to_body(secs), "status": "DRAFT", "author": "AaharNest Editorial Team", "category": "Guides", "tags": [],
                                      "image": (lead or {}).get("image") or "", "imageAlt": (lead or {}).get("name") or title,
                                      "date": _now().strftime("%-d %B %Y"), "minutes": max(2, round(words / 200)),
                                      "admin_managed": True, "ai_assisted": True, "linked_products": links,
                                      "created_at": now_iso(), "updated_at": now_iso(), "updated_by": staff.get("email")})
        return {"article_slug": aslug, "status": "DRAFT", "message": f"Saved as DRAFT article “{title}” — review and publish it in Recipes & Articles."}
    p = await db.products.find_one({"slug": slug}, {"_id": 0})
    if not p:
        raise HTTPException(404, "Product no longer exists")
    await db.seo_history.insert_one({"slug": slug, "kind": kind, "before": {"seo": p.get("seo"), "seo_faqs": p.get("seo_faqs"), "description": p.get("description"),
                                     "seo_keywords": p.get("seo_keywords")}, "at": now_iso(), "by": staff.get("email"), "suggestion_id": s["id"]})
    if kind == "meta":
        t, d, a = (str(payload.get(k) or "").strip() for k in ("seo_title", "meta_description", "image_alt"))
        if len(t) > 70 or len(d) > 170 or len(a) > 140:
            raise HTTPException(400, "Title ≤70, description ≤170, alt ≤140 characters.")
        if t and await db.products.find_one({"slug": {"$ne": slug}, "seo.seo_title": t, "status": "PUBLISHED"}):
            raise HTTPException(400, "Duplicate SEO title — another product already uses it.")
        seo = {**(p.get("seo") or {}), "seo_title": t, "meta_description": d, "image_alt": a, "source": "ai_reviewed", **stamp}
        upd = {"seo": seo}
    elif kind == "faq":
        faqs = [{"q": str(f.get("q") or "").strip()[:200], "a": str(f.get("a") or "").strip()[:600]} for f in (payload.get("faqs") or []) if f.get("q") and f.get("a")]
        upd = {"seo_faqs": faqs[:8], "seo_faqs_meta": stamp}
    elif kind == "translation":
        lang = s["target"]["lang"]
        n, d = str(payload.get("name") or "").strip(), str(payload.get("description") or "").strip()
        if len(n) < 2 or len(d) < 20:
            raise HTTPException(400, "Translated name and description are required.")
        tr = {"name": n[:200], "description": d[:3000], "reviewed": True, "reviewed_by": staff.get("email"), "updated_at": now_iso(),
              "source": "ai_draft_human_reviewed", "back_translation": str(payload.get("back_translation") or "")[:3000]}
        upd = {f"i18n.{lang}": tr}
        # same text on the other pack sizes of this product (identical English name + description only)
        sib = await db.products.update_many({"variant_group": p.get("variant_group") or slug, "slug": {"$ne": slug}, "name": p.get("name"), "description": p.get("description")},
                                            {"$set": {f"i18n.{lang}": {**tr, "copied_from": slug}, "updated_at": now_iso()}})
        stamp["pack_sizes_updated"] = sib.modified_count
    elif kind == "description":
        d = str(payload.get("description") or "").strip()
        if len(d) < 40:
            raise HTTPException(400, "Description is too short.")
        upd = {"description": d[:3000], "description_meta": {**stamp, "source": "ai_reviewed"}}
    else:
        upd = {"seo_keywords": {k: payload.get(k) for k in ("primary", "secondary", "long_tail", "local_names", "avoid", "rationale")} | stamp}
    upd["updated_at"] = now_iso()
    await db.products.update_one({"slug": slug}, {"$set": upd})
    schedule_sync("ai-approve")
    extra = f" (also {stamp['pack_sizes_updated']} other pack size(s))" if stamp.get("pack_sizes_updated") else ""
    return {"slug": slug, "applied": list(upd), "message": f"Applied to {p.get('name')}{extra}."}


@router.post("/studio/seo/ai/suggestions/{sid}/approve")
async def ai_approve(sid: str, body: ApproveIn, request: Request, staff=Depends(SEO)):
    s = await db.seo_suggestions.find_one({"id": sid}, {"_id": 0})
    if not s or s["status"] != "PENDING":
        raise HTTPException(404, "Suggestion not found or already reviewed")
    product = await db.products.find_one({"slug": s["target"]["id"]}, {"_id": 0}) if s["target"]["type"] == "product" else None
    flags = await suggestion_flags(s["kind"], body.payload, product)
    if flags:
        raise HTTPException(400, "Remove unverified claims before approving: " + "; ".join(f"{f['type']} (“{f['text']}”)" for f in flags))
    res = await _apply(s, body.payload, staff)
    await db.seo_suggestions.update_one({"id": sid}, {"$set": {"status": "APPROVED", "approved_payload": body.payload, "edited": body.payload != s["payload"],
                                                               "reviewed_at": now_iso(), "reviewed_by": staff.get("email"), "result": res}})
    await audit("seo.ai.approve", actor=staff, request=request, target_type=s["target"]["type"], target_id=s["target"]["id"] or s["target"]["label"],
                meta={"kind": s["kind"], "edited": body.payload != s["payload"]})
    return {"ok": True, "result": res}


@router.post("/studio/seo/ai/suggestions/{sid}/reject")
async def ai_reject(sid: str, request: Request, staff=Depends(SEO)):
    r = await db.seo_suggestions.update_one({"id": sid, "status": "PENDING"}, {"$set": {"status": "REJECTED", "reviewed_at": now_iso(), "reviewed_by": staff.get("email")}})
    if not r.matched_count:
        raise HTTPException(404, "Suggestion not found or already reviewed")
    await audit("seo.ai.reject", actor=staff, request=request, target_id=sid)
    return {"ok": True}


# ============================= GEO / AI visibility =============================
PLATFORMS = {"chatgpt": "ChatGPT", "gemini": "Gemini", "perplexity": "Perplexity", "copilot": "Microsoft Copilot", "google_ai_overview": "Google AI Overviews"}
SOURCES = {"manual": "Manual test by staff", "perplexity_api": "Perplexity API (actual platform response)", "third_party": "Third-party estimate"}


class GeoPromptIn(BaseModel):
    prompt: str = Field(..., min_length=5, max_length=300)
    intent: str = Field("", max_length=60)
    active: bool = True


@router.get("/studio/seo/geo/prompts")
async def geo_prompts(staff=Depends(SEO)):
    return {"prompts": await db.geo_prompts.find({}, {"_id": 0}).sort("created_at", 1).to_list(200), "platforms": PLATFORMS, "sources": SOURCES,
            "perplexity_configured": bool(os.environ.get("PERPLEXITY_API_KEY")),
            "cost_note": "Perplexity API is a paid, usage-billed service (your own key). Manual tests are free. ChatGPT, Gemini and Copilot have no public visibility API — record manual tests for them."}


@router.post("/studio/seo/geo/prompts")
async def geo_prompt_add(body: GeoPromptIn, request: Request, staff=Depends(SEO)):
    if re.search(RESTRICTED, body.prompt, flags=re.I):
        raise HTTPException(400, "That prompt targets a category AaharNest does not sell.")
    if await db.geo_prompts.find_one({"prompt": {"$regex": f"^{re.escape(body.prompt.strip())}$", "$options": "i"}}):
        raise HTTPException(409, "That prompt is already tracked.")
    doc = {"id": str(uuid.uuid4()), **body.model_dump(), "created_at": now_iso(), "created_by": staff.get("email")}
    await db.geo_prompts.insert_one(dict(doc))
    await audit("seo.geo.prompt_add", actor=staff, request=request, meta={"prompt": body.prompt})
    return doc


@router.delete("/studio/seo/geo/prompts/{pid}")
async def geo_prompt_del(pid: str, request: Request, staff=Depends(SEO)):
    if not (await db.geo_prompts.delete_one({"id": pid})).deleted_count:
        raise HTTPException(404, "Prompt not found")
    await db.geo_observations.delete_many({"prompt_id": pid})
    await audit("seo.geo.prompt_delete", actor=staff, request=request, target_id=pid)
    return {"ok": True}


class GeoObsIn(BaseModel):
    prompt_id: str
    platform: str = Field(..., pattern="^(chatgpt|gemini|perplexity|copilot|google_ai_overview)$")
    source: str = Field("manual", pattern="^(manual|third_party)$")
    mentioned: bool
    aaharnest_cited: bool = False
    cited_urls: list[str] = Field(default_factory=list, max_length=20)
    competitors: list[str] = Field(default_factory=list, max_length=20)
    excerpt: str = Field("", max_length=2000)
    evidence_url: str = Field("", max_length=500)
    provider: str = Field("", max_length=80)


@router.post("/studio/seo/geo/observations")
async def geo_obs_add(body: GeoObsIn, request: Request, staff=Depends(SEO)):
    pr = await db.geo_prompts.find_one({"id": body.prompt_id}, {"_id": 0})
    if not pr:
        raise HTTPException(404, "Prompt not found")
    doc = {"id": str(uuid.uuid4()), **body.model_dump(), "prompt": pr["prompt"], "observed_at": now_iso(), "recorded_by": staff.get("email")}
    await db.geo_observations.insert_one(dict(doc))
    await audit("seo.geo.observation", actor=staff, request=request, meta={"platform": body.platform, "mentioned": body.mentioned})
    return doc


@router.get("/studio/seo/geo/summary")
async def geo_summary(staff=Depends(SEO)):
    rows = await db.geo_observations.find({}, {"_id": 0}).sort("observed_at", -1).limit(500).to_list(500)
    by = {}
    for r in rows:
        b = by.setdefault(r["platform"], {"platform": r["platform"], "label": PLATFORMS[r["platform"]], "observations": 0, "mentioned": 0, "cited": 0, "sources": {}, "last": None})
        b["observations"] += 1; b["mentioned"] += int(bool(r.get("mentioned"))); b["cited"] += int(bool(r.get("aaharnest_cited")))
        b["sources"][r["source"]] = b["sources"].get(r["source"], 0) + 1
        b["last"] = b["last"] or r["observed_at"]
    runs = await db.geo_runs.find({}, {"_id": 0}).sort("started_at", -1).limit(5).to_list(5)
    return {"platforms": [by.get(k) or {"platform": k, "label": v, "observations": 0} for k, v in PLATFORMS.items()], "recent": rows[:50], "runs": runs,
            "note": "Mention rates come only from recorded observations. They are samples, not a platform-wide ranking, and AI answers vary by user, time and location."}


_SITE_HOSTS = ("aaharnest.com",)


async def run_perplexity(trigger: str):
    key = os.environ.get("PERPLEXITY_API_KEY")
    run = {"id": str(uuid.uuid4()), "trigger": trigger, "started_at": now_iso(), "status": "RUNNING", "done": 0, "errors": []}
    await db.geo_runs.insert_one(dict(run))
    if not key:
        await db.geo_runs.update_one({"id": run["id"]}, {"$set": {"status": "SKIPPED", "errors": ["PERPLEXITY_API_KEY not configured"], "finished_at": now_iso()}})
        return
    from growth import site_url
    host = urlparse(await site_url()).hostname or ""
    hosts = tuple({h for h in (*_SITE_HOSTS, host.removeprefix("www.")) if h})
    prompts = await db.geo_prompts.find({"active": True}, {"_id": 0}).to_list(50)
    done, errors = 0, []
    async with httpx.AsyncClient(timeout=60) as c:
        for pr in prompts:
            try:
                r = await c.post("https://api.perplexity.ai/chat/completions", headers={"Authorization": f"Bearer {key}"},
                                 json={"model": os.environ.get("PERPLEXITY_MODEL", "sonar"), "messages": [{"role": "user", "content": pr["prompt"]}]})
                if r.status_code != 200:
                    errors.append(f"{pr['prompt'][:40]}: HTTP {r.status_code}"); continue
                j = r.json()
                text = (j.get("choices") or [{}])[0].get("message", {}).get("content", "")
                cites = j.get("citations") or [x.get("url") for x in (j.get("search_results") or []) if x.get("url")]
                cited = any(any(h in (urlparse(u).hostname or "") for h in hosts) for u in cites)
                await db.geo_observations.insert_one({"id": str(uuid.uuid4()), "prompt_id": pr["id"], "prompt": pr["prompt"], "platform": "perplexity",
                                                      "source": "perplexity_api", "mentioned": "aaharnest" in text.lower() or cited, "aaharnest_cited": cited,
                                                      "cited_urls": cites[:20], "competitors": [], "excerpt": text[:2000], "evidence_url": "",
                                                      "provider": "api.perplexity.ai", "observed_at": now_iso(), "recorded_by": f"system:{trigger}"})
                done += 1
            except httpx.HTTPError as e:
                errors.append(f"{pr['prompt'][:40]}: {type(e).__name__}")
            await asyncio.sleep(1)
    await db.geo_runs.update_one({"id": run["id"]}, {"$set": {"status": "DONE" if not errors else "PARTIAL", "done": done, "errors": errors[:20], "finished_at": now_iso()}})


@router.post("/studio/seo/geo/perplexity/run")
async def geo_run(request: Request, bg: BackgroundTasks, staff=Depends(SEO)):
    if not os.environ.get("PERPLEXITY_API_KEY"):
        raise HTTPException(400, "PERPLEXITY_API_KEY is not configured (paid, usage-billed API). Record manual tests instead.")
    bg.add_task(run_perplexity, f"manual:{staff.get('email')}")
    await audit("seo.geo.perplexity_run", actor=staff, request=request)
    return {"queued": True}


# ============================= Catalogue -> SEO sync =============================
_SYNC_FIELDS = ("name", "price", "mrp", "stock", "out_of_stock", "status", "description", "image", "category", "pack_size", "sku", "seo", "seo_faqs", "is_combo")
_sync_lock = asyncio.Lock()
_sync_pending = {"flag": False, "task": None}


def _hash(p: dict) -> str:
    return hashlib.sha256(json.dumps({k: p.get(k) for k in _SYNC_FIELDS}, sort_keys=True, default=str).encode()).hexdigest()


def product_issues(p: dict) -> list[dict]:
    seo = p.get("seo") or {}
    out = []
    add = lambda sev, msg: out.append({"severity": sev, "message": msg})
    title = seo.get("seo_title") or f"{p.get('name')} · AaharNest"
    if len(title) > 65: add("low", f"Title is {len(title)} characters (aim ≤60)")
    if not seo.get("meta_description"): add("low", "No approved meta description (auto text used)")
    if not p.get("image"): add("high", "Missing image — Product structured data and Merchant listing require one")
    if (p.get("price") or 0) <= 0: add("high", "Price must be > 0 for Offer markup and Merchant feed")
    if len(p.get("description") or "") < 60: add("medium", "Description under 60 characters")
    if not p.get("sku"): add("medium", "No SKU — feed falls back to slug as offer id")
    if not p.get("category"): add("medium", "No category — orphan page, no breadcrumb")
    return out


async def _merchant_push(changes: list[dict]) -> dict:
    """Optional real-time push via Merchant API. Off unless enabled + data source configured; the live feed is always updated."""
    import seo_studio as ss
    cfg = await ss._cfg()
    if not (cfg.get("merchant_push_enabled") and cfg.get("merchant_id") and cfg.get("merchant_data_source_id")):
        return {"status": "skipped", "reason": "Real-time Merchant API push is off — Google reads the live feed on its scheduled fetch."}
    acct, ds = cfg["merchant_id"], f"accounts/{cfg['merchant_id']}/dataSources/{cfg['merchant_data_source_id']}"
    cats = {c["slug"]: c["name"] for c in await db.categories.find({}, {"_id": 0, "slug": 1, "name": 1}).to_list(200)}
    base = await ss.site_url()
    ok, failed = 0, []
    for ch in changes:
        try:
            if ch["change"] == "removed" or not ch.get("product"):
                oid = ch.get("offer_id") or ch["slug"]
                await ss._google("DELETE", f"https://merchantapi.googleapis.com/products/v1/accounts/{acct}/productInputs/en~IN~{oid}",
                                 ss.SCOPES["merchant"], params={"dataSource": ds})
            else:
                it, miss = ss._feed_item(ch["product"], cats, base)
                if not it:
                    failed.append(f"{ch['slug']}: missing {', '.join(miss)}"); continue
                price = float(it["price"].split()[0])
                attrs = {"title": it["title"], "description": it["description"], "link": it["link"], "imageLink": it["image_link"],
                         "availability": "IN_STOCK" if it["availability"] == "in_stock" else "OUT_OF_STOCK", "condition": "NEW", "brand": it["brand"],
                         "price": {"amountMicros": str(int(price * 1_000_000)), "currencyCode": "INR"}, "productTypes": [it["product_type"]] if it["product_type"] else []}
                if it.get("sale_price"):
                    attrs["salePrice"] = {"amountMicros": str(int(float(it["sale_price"].split()[0]) * 1_000_000)), "currencyCode": "INR"}
                if it.get("gtin"):
                    attrs["gtins"] = [it["gtin"]]
                else:
                    attrs["identifierExists"] = False
                await ss._google("POST", f"https://merchantapi.googleapis.com/products/v1/accounts/{acct}/productInputs:insert", ss.SCOPES["merchant"],
                                 params={"dataSource": ds}, json={"offerId": it["id"], "contentLanguage": "en", "feedLabel": "IN", "productAttributes": attrs})
            ok += 1
        except HTTPException as e:
            failed.append(f"{ch['slug']}: {str(e.detail)[:160]}")
    return {"status": "pushed" if not failed else ("partial" if ok else "failed"), "ok": ok, "failed": failed[:20]}


async def run_sync(reason: str) -> dict:
    if _sync_lock.locked():
        _sync_pending["flag"] = True
        return {"status": "queued"}
    async with _sync_lock:
        started = now_iso()
        idx = {r["slug"]: r async for r in db.seo_index.find({}, {"_id": 0})}
        seen, changes = set(), []
        async for p in db.products.find({}, {"_id": 0}):
            seen.add(p["slug"])
            visible = p.get("status") == "PUBLISHED" and not (p.get("seo") or {}).get("noindex")
            h, prev = _hash(p), idx.get(p["slug"])
            if prev and prev["hash"] == h:
                continue
            change = "added" if not prev and visible else ("removed" if not visible and prev and prev.get("visible") else ("updated" if visible else None))
            await db.seo_index.update_one({"slug": p["slug"]}, {"$set": {"slug": p["slug"], "hash": h, "visible": visible, "offer_id": p.get("sku") or p["slug"], "synced_at": now_iso()}}, upsert=True)
            issues = product_issues(p) if visible else []
            await db.seo_product_health.update_one({"slug": p["slug"]}, {"$set": {"slug": p["slug"], "name": p.get("name"), "issues": issues, "checked_at": now_iso()}}, upsert=True)
            if change and (prev or visible):
                changes.append({"slug": p["slug"], "name": p.get("name"), "change": change, "product": p if visible else None, "offer_id": p.get("sku") or p["slug"],
                                "issues": issues, "is_combo": p.get("is_combo")})
        for slug, prev in idx.items():
            if slug not in seen:
                await db.seo_index.delete_one({"slug": slug})
                await db.seo_product_health.delete_one({"slug": slug})
                if prev.get("visible"):
                    changes.append({"slug": slug, "name": slug, "change": "removed", "product": None, "offer_id": prev.get("offer_id"), "issues": []})
        merchant = await _merchant_push([c for c in changes if not c.get("is_combo")]) if changes and idx else {"status": "skipped", "reason": "No changes" if not changes else "Initial index build"}
        # articles: published/unpublished/edited -> sitemap (live) + content checks
        aidx = {r["slug"]: r async for r in db.seo_article_index.find({}, {"_id": 0})}
        aseen = set()
        async for a in db.articles.find({}, {"_id": 0, "slug": 1, "title": 1, "summary": 1, "image": 1, "sections": 1, "status": 1, "updated_at": 1}):
            aseen.add(a["slug"])
            vis = a.get("status") == "PUBLISHED"
            h = hashlib.sha256(json.dumps(a, sort_keys=True, default=str).encode()).hexdigest()
            prev = aidx.get(a["slug"])
            if prev and prev["hash"] == h:
                continue
            await db.seo_article_index.update_one({"slug": a["slug"]}, {"$set": {"slug": a["slug"], "hash": h, "visible": vis}}, upsert=True)
            ch = "added" if vis and not (prev or {}).get("visible") else "removed" if not vis and (prev or {}).get("visible") else "updated" if vis else None
            issues = ([{"severity": "medium", "message": "Article has no summary (meta description)"}] if not a.get("summary") else []) + \
                     ([{"severity": "medium", "message": "Article has no image"}] if not a.get("image") else []) + \
                     ([{"severity": "high", "message": "Published article has no body"}] if not a.get("sections") else [])
            if ch and aidx:
                changes.append({"slug": f"article:{a['slug']}", "name": a.get("title"), "change": ch, "issues": issues if vis else []})
            if vis and any(i["severity"] == "high" for i in issues):
                await raise_alert("high", "article_content", f"{a.get('title')}: published article has no body", key=f"article:{a['slug']}")
            else:
                await db.seo_alerts.update_many({"key": f"article:{a['slug']}", "resolved_at": None}, {"$set": {"resolved_at": now_iso(), "resolved_by": "sync"}})
        for slug in set(aidx) - aseen:
            await db.seo_article_index.delete_one({"slug": slug})
            if aidx[slug].get("visible"):
                changes.append({"slug": f"article:{slug}", "name": slug, "change": "removed", "issues": []})
        for c in changes:
            if c["slug"].startswith("article:"):
                continue
            if c["issues"] and any(i["severity"] == "high" for i in c["issues"]):
                await raise_alert("high", "product_markup", f"{c['name']}: " + "; ".join(i["message"] for i in c["issues"] if i["severity"] == "high"), key=f"product:{c['slug']}")
        entry = {"id": str(uuid.uuid4()), "reason": reason, "started_at": started, "finished_at": now_iso(), "initial": not idx,
                 "changes": [{k: c[k] for k in ("slug", "name", "change")} | {"issues": len(c["issues"])} for c in changes][:300], "change_count": len(changes),
                 "actions": ["Metadata + structured data re-validated", "Sitemap regenerated on next request (live)", "Merchant feed regenerated on next fetch (live)"],
                 "merchant": merchant}
        if changes or not idx:
            await db.seo_sync_log.insert_one(dict(entry))
    if _sync_pending["flag"]:
        _sync_pending["flag"] = False
        _sync_pending["task"] = None
        schedule_sync("coalesced", delay=0.5)
    return entry


def schedule_sync(reason: str, delay: float = 2.0):
    """Debounced fire-and-forget sync; never blocks the request that triggered it."""
    t = _sync_pending.get("task")
    if t and not t.done():
        _sync_pending["flag"] = True  # re-run once the in-flight sync finishes
        return

    async def _go():
        await asyncio.sleep(delay)
        try:
            await run_sync(reason)
        except Exception as e:
            logger.error("seo sync failed: %s", e)
            await raise_alert("high", "sync_failed", f"SEO sync failed: {str(e)[:200]}", key="sync_failed")
    try:
        _sync_pending["task"] = asyncio.get_running_loop().create_task(_go())
    except RuntimeError:
        pass


SYNC_PATH = re.compile(r"^/api/(studio|admin)/(products|inventory|articles|recipes|categories|combos|deals|images|content/(articles|recipes))")


def maybe_trigger(method: str, path: str, status: int):
    if method in ("POST", "PUT", "PATCH", "DELETE") and status < 400 and SYNC_PATH.match(path):
        schedule_sync(f"{method} {path}")


@router.post("/studio/seo/sync/run")
async def sync_now(request: Request, staff=Depends(SEO)):
    res = await run_sync(f"manual:{staff.get('email')}")
    await audit("seo.sync.run", actor=staff, request=request, meta={"changes": res.get("change_count")})
    return res


@router.get("/studio/seo/sync/log")
async def sync_log(staff=Depends(SEO)):
    rows = await db.seo_sync_log.find({}, {"_id": 0}).sort("started_at", -1).limit(50).to_list(50)
    health = await db.seo_product_health.find({"issues.0": {"$exists": True}}, {"_id": 0}).to_list(500)
    return {"log": rows, "indexed": await db.seo_index.count_documents({"visible": True}), "products_with_issues": health}


# ============================= Monitoring + alerts =============================
async def raise_alert(severity: str, kind: str, message: str, key: str | None = None):
    key = key or f"{kind}:{message[:80]}"
    existing = await db.seo_alerts.find_one({"key": key, "resolved_at": None})
    if existing:
        await db.seo_alerts.update_one({"key": key, "resolved_at": None}, {"$set": {"last_seen": now_iso(), "message": message, "severity": severity}})
        return False
    await db.seo_alerts.insert_one({"id": str(uuid.uuid4()), "key": key, "severity": severity, "kind": kind, "message": message,
                                    "created_at": now_iso(), "last_seen": now_iso(), "resolved_at": None, "acknowledged_by": None})
    return True


async def run_monitoring(trigger: str) -> dict:
    import seo_studio as ss
    from growth import sitemap_xml, site_url
    started, found, new_alerts = now_iso(), set(), []

    async def flag(sev, kind, msg, key):
        found.add(key)
        if await raise_alert(sev, kind, msg, key) and sev == "high":
            new_alerts.append(msg)

    audit_res = await ss.run_audit()
    for i in audit_res["issues"]:
        if i["severity"] == "high":
            await flag("high", "audit", f"{i['check']}: {i['item']}", f"audit:{i['check']}:{i['item']}")
    base = await site_url()

    class R: base_url = base + "/"
    try:
        import xml.etree.ElementTree as ET
        ET.fromstring((await sitemap_xml(R())).body)  # type: ignore[arg-type]
    except Exception as e:
        await flag("high", "sitemap", f"Sitemap is invalid XML: {str(e)[:120]}", "sitemap:invalid")
    items, rejected = await ss._feed_items()
    if not items:
        await flag("high", "merchant_feed", "Merchant feed has no eligible products", "feed:empty")
    elif rejected:
        await flag("medium", "merchant_feed", f"{len(rejected)} products excluded from the Merchant feed (missing fields)", "feed:rejected")
    noindex_live = await db.products.count_documents({"status": "PUBLISHED", "seo.noindex": True})
    if noindex_live:
        await flag("medium", "indexing", f"{noindex_live} published products are set to noindex", "indexing:noindex")
    cfg, tags = await ss._cfg(), await ss._site_tags()
    gsc_hist = None
    for svc in ("gsc", "ga4", "merchant"):
        st = ss._state(svc, cfg, tags)
        if st["state"] in ("connected", "error"):
            try:
                if svc == "gsc":
                    await ss._google("GET", f"https://www.googleapis.com/webmasters/v3/sites/{ss.quote(st['identifier'], safe='')}", ss.SCOPES["gsc"])
                    gsc_hist = await snapshot_gsc()
                elif svc == "ga4" and cfg.get("ga4_property_id"):
                    await ss._google("POST", f"https://analyticsdata.googleapis.com/v1beta/properties/{cfg['ga4_property_id']}:runReport", ss.SCOPES["ga4"],
                                     json={"dateRanges": [{"startDate": "2daysAgo", "endDate": "today"}], "metrics": [{"name": "sessions"}], "limit": 1})
                elif svc == "merchant":
                    await ss._google("GET", f"https://merchantapi.googleapis.com/accounts/v1/accounts/{st['identifier']}", ss.SCOPES["merchant"])
                await ss._set_status(svc, True, ident=st["identifier"])
            except HTTPException as e:
                await ss._set_status(svc, False, str(e.detail), ident=st["identifier"])
                await flag("high", "integration", f"{svc.upper()} connection failed: {str(e.detail)[:160]}", f"integration:{svc}")
    od = await oauth_doc()
    if od.get("last_error"):
        await flag("high", "integration", f"Google OAuth: {od['last_error'][:160]}", "integration:oauth")
    # auto-resolve alerts not detected this run (product markup alerts are owned by the sync job)
    await db.seo_alerts.update_many({"resolved_at": None, "key": {"$nin": list(found)}, "kind": {"$nin": ["product_markup", "sync_failed", "article_content"]}},
                                    {"$set": {"resolved_at": now_iso(), "resolved_by": "monitor"}})
    health = {h["slug"] for h in await db.seo_product_health.find({"issues.severity": "high"}, {"_id": 0, "slug": 1}).to_list(500)}
    await db.seo_alerts.update_many({"resolved_at": None, "kind": "product_markup", "key": {"$nin": [f"product:{s}" for s in health]}},
                                    {"$set": {"resolved_at": now_iso(), "resolved_by": "monitor"}})
    emailed = await _email_alerts(new_alerts) if new_alerts else None
    run = {"id": str(uuid.uuid4()), "trigger": trigger, "started_at": started, "finished_at": now_iso(), "audit_counts": audit_res["counts"],
           "feed": {"eligible": len(items), "excluded": len(rejected)}, "new_high_alerts": len(new_alerts), "emailed": emailed, "gsc_snapshot": gsc_hist}
    await db.seo_monitor_runs.insert_one(dict(run))
    return run


async def _email_alerts(msgs: list[str]):
    to = [e.strip() for e in (os.environ.get("SEO_ALERT_EMAILS") or os.environ.get("ADMIN_EMAIL") or "").split(",") if e.strip()]
    if not to:
        return None
    try:
        from emailer import send_email
        from html import escape
        html = "<p>The AaharNest SEO monitor found new critical issues:</p><ul>" + "".join(f"<li>{escape(m)}</li>" for m in msgs[:20]) + \
               "</ul><p>Open Admin Studio → Search &amp; AI Growth Studio → Alerts to review.</p>"
        sent = []
        for addr in to:
            try:
                await send_email(to=addr, subject=f"AaharNest SEO alert: {len(msgs)} critical issue(s)", html=html)
                sent.append(addr)
            except Exception as e:
                logger.warning("seo alert email to %s failed: %s", addr, e)
        return sent
    except Exception as e:
        logger.warning("seo alert email failed: %s", e)
        return None


async def snapshot_gsc() -> dict | None:
    import seo_studio as ss
    cfg = await ss._cfg()
    if not cfg.get("gsc_property"):
        return None
    site = ss.quote(cfg["gsc_property"], safe="")
    end = _now().date() - timedelta(days=2)
    r = await ss._google("POST", f"https://www.googleapis.com/webmasters/v3/sites/{site}/searchAnalytics/query", ss.SCOPES["gsc"],
                         json={"startDate": (end - timedelta(days=89)).isoformat(), "endDate": end.isoformat(), "dimensions": ["date"], "rowLimit": 100})
    for row in r.get("rows") or []:
        await db.gsc_daily.update_one({"date": row["keys"][0], "property": cfg["gsc_property"]}, {"$set": {
            "date": row["keys"][0], "property": cfg["gsc_property"], "clicks": row["clicks"], "impressions": row["impressions"],
            "ctr": row["ctr"], "position": row["position"], "synced_at": now_iso()}}, upsert=True)
    return {"days": len(r.get("rows") or [])}


@router.get("/studio/seo/gsc/history")
async def gsc_history(staff=Depends(SEO)):
    import seo_studio as ss
    cfg = await ss._cfg()
    rows = await db.gsc_daily.find({"property": cfg.get("gsc_property") or "__none__"}, {"_id": 0}).sort("date", 1).to_list(500)
    return {"rows": rows, "property": cfg.get("gsc_property"), "note": "Stored daily from the Search Console API by the scheduled monitor. Empty until Search Console is connected."}


class Ga4In(BaseModel):
    days: int = Field(28, ge=1, le=365)


@router.post("/studio/seo/ga4/organic")
async def ga4_organic(body: Ga4In, staff=Depends(SEO)):
    import seo_studio as ss
    cfg = await ss._cfg()
    if not cfg.get("ga4_property_id"):
        raise HTTPException(400, "GA4 Property ID is not configured.")
    r = await ss._google("POST", f"https://analyticsdata.googleapis.com/v1beta/properties/{cfg['ga4_property_id']}:runReport", ss.SCOPES["ga4"],
                         json={"dateRanges": [{"startDate": f"{body.days}daysAgo", "endDate": "today"}], "dimensions": [{"name": "sessionDefaultChannelGroup"}],
                               "metrics": [{"name": "sessions"}, {"name": "engagedSessions"}, {"name": "keyEvents"}, {"name": "ecommercePurchases"}, {"name": "purchaseRevenue"}]})
    names = [m["name"] for m in r.get("metricHeaders") or []]
    rows = [{"channel": x["dimensionValues"][0]["value"], **{n: float(v["value"]) for n, v in zip(names, x["metricValues"])}} for x in r.get("rows") or []]
    return {"rows": rows, "days": body.days, "note": "From the GA4 Data API. Organic Search conversions depend on your GA4 key-event setup and consent rates."}


@router.get("/studio/seo/merchant/diagnostics")
async def merchant_diag(staff=Depends(SEO)):
    import seo_studio as ss
    cfg = await ss._cfg()
    if not cfg.get("merchant_id"):
        raise HTTPException(400, "Merchant Center ID is not configured.")
    r = await ss._google("GET", f"https://merchantapi.googleapis.com/products/v1/accounts/{cfg['merchant_id']}/products", ss.SCOPES["merchant"], params={"pageSize": 250})
    statuses, issues = {}, {}
    for p in r.get("products") or []:
        st = p.get("productStatus") or {}
        for d in st.get("destinationStatuses") or []:
            for k in ("approvedCountries", "pendingCountries", "disapprovedCountries"):
                if d.get(k):
                    statuses[k] = statuses.get(k, 0) + 1
        for i in st.get("itemLevelIssues") or []:
            key = i.get("description") or i.get("code")
            issues.setdefault(key, {"issue": key, "severity": i.get("severity"), "count": 0, "examples": []})
            issues[key]["count"] += 1
            if len(issues[key]["examples"]) < 3:
                issues[key]["examples"].append(p.get("offerId"))
    return {"products": len(r.get("products") or []), "statuses": statuses, "issues": sorted(issues.values(), key=lambda x: -x["count"]), "synced_at": now_iso()}


@router.get("/studio/seo/alerts")
async def alerts(include_resolved: bool = False, staff=Depends(SEO)):
    q = {} if include_resolved else {"resolved_at": None}
    rows = await db.seo_alerts.find(q, {"_id": 0}).sort("created_at", -1).limit(200).to_list(200)
    runs = await db.seo_monitor_runs.find({}, {"_id": 0}).sort("started_at", -1).limit(10).to_list(10)
    return {"alerts": rows, "runs": runs, "schedule": "Monitor runs daily at 06:30 IST; catalogue sync every 30 min and on every catalogue change."}


@router.post("/studio/seo/alerts/{aid}/ack")
async def alert_ack(aid: str, request: Request, staff=Depends(SEO)):
    if not (await db.seo_alerts.update_one({"id": aid}, {"$set": {"acknowledged_by": staff.get("email"), "acknowledged_at": now_iso()}})).matched_count:
        raise HTTPException(404, "Alert not found")
    await audit("seo.alert.ack", actor=staff, request=request, target_id=aid)
    return {"ok": True}


@router.post("/studio/seo/monitor/run")
async def monitor_now(request: Request, staff=Depends(SEO)):
    res = await run_monitoring(f"manual:{staff.get('email')}")
    await audit("seo.monitor.run", actor=staff, request=request, meta={"new_high_alerts": res["new_high_alerts"]})
    return res


# ============================= Reviewed translations (hreflang only where they exist) =============================
class TranslationIn(BaseModel):
    name: str = Field(..., min_length=2, max_length=200)
    description: str = Field(..., min_length=20, max_length=3000)
    reviewed: bool


@router.get("/studio/seo/translations")
async def translations(staff=Depends(SEO)):
    rows = await db.products.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1, "pack_size": 1, "i18n": 1}).sort("name", 1).to_list(500)
    return {"langs": LANGS[1:], "products": [{"slug": r["slug"], "name": r["name"], "pack_size": r.get("pack_size"), "langs": {l: {"reviewed": bool(v.get("reviewed")), "reviewed_by": v.get("reviewed_by"),
                                                                                                    "name": v.get("name"), "description": v.get("description")}
                                                                                                for l, v in (r.get("i18n") or {}).items()}} for r in rows],
            "policy": "Only human-written or human-reviewed translations are published. Unreviewed language versions are excluded from the sitemap and hreflang, and their pages canonicalise to English."}


@router.put("/studio/seo/translations/{slug}/{lang}")
async def save_translation(slug: str, lang: str, body: TranslationIn, request: Request, staff=Depends(SEO)):
    if lang not in LANGS[1:]:
        raise HTTPException(400, "Unsupported language")
    r = await db.products.update_one({"slug": slug}, {"$set": {f"i18n.{lang}": {**body.model_dump(), "reviewed_by": staff.get("email") if body.reviewed else None,
                                                                                "updated_at": now_iso()}, "updated_at": now_iso()}})
    if not r.matched_count:
        raise HTTPException(404, "Product not found")
    await audit("seo.translation.save", actor=staff, request=request, target_type="product", target_id=slug, meta={"lang": lang, "reviewed": body.reviewed})
    schedule_sync("translation")
    return {"ok": True}


@router.delete("/studio/seo/translations/{slug}/{lang}")
async def delete_translation(slug: str, lang: str, request: Request, staff=Depends(SEO)):
    if not (await db.products.update_one({"slug": slug, f"i18n.{lang}": {"$exists": True}}, {"$unset": {f"i18n.{lang}": ""}})).matched_count:
        raise HTTPException(404, "Translation not found")
    schedule_sync("translation")
    await audit("seo.translation.delete", actor=staff, request=request, target_type="product", target_id=slug, meta={"lang": lang})
    return {"ok": True}


def reviewed_langs(p: dict) -> list[str]:
    return ["en"] + [l for l in LANGS[1:] if ((p.get("i18n") or {}).get(l) or {}).get("reviewed")]


async def ensure_indexes():
    await db.seo_index.create_index("slug", unique=True)
    await db.seo_article_index.create_index("slug", unique=True)
    await db.seo_product_health.create_index("slug", unique=True)
    await db.seo_alerts.create_index([("key", 1), ("resolved_at", 1)])
    await db.seo_suggestions.create_index([("status", 1), ("created_at", -1)])
    await db.seo_sync_log.create_index([("started_at", -1)])
    await db.geo_observations.create_index([("platform", 1), ("observed_at", -1)])
    await db.gsc_daily.create_index([("property", 1), ("date", 1)], unique=True)
    await db.oauth_states.create_index("state_hash", unique=True)


# ============================= Cron endpoints =============================
def _cron_auth(request: Request):
    secret = os.environ.get("WEBHOOK_CRON_SECRET") or ""
    auth = request.headers.get("authorization") or ""
    tok = auth[7:] if auth.lower().startswith("bearer ") else ""
    if not secret or not tok or not hmac.compare_digest(tok, secret):
        raise HTTPException(401, "unauthorized")


async def _once(run_id: str | None, name: str) -> bool:
    if not run_id:
        return True
    try:
        await db.cron_runs.insert_one({"_id": f"{name}:{run_id}", "at": now_iso()})
        return True
    except Exception:
        return False


async def _cron_common(request: Request, name: str) -> bool:
    _cron_auth(request)
    try:
        body = await request.json() if (await request.body()) else {}
    except ValueError:
        raise HTTPException(400, "invalid body")
    return await _once(request.headers.get("x-webhook-id") or (body or {}).get("run_id"), name)


async def _safe(coro, label):
    try:
        await coro
    except Exception as e:
        logger.error("cron %s failed: %s", label, e)
        await raise_alert("high", "cron_failed", f"Scheduled job {label} failed: {str(e)[:160]}", key=f"cron:{label}")


@router.post("/cron/seo-monitor", status_code=202)
async def cron_monitor(request: Request, bg: BackgroundTasks):
    # Cron endpoints must ack 2xx immediately; enqueue/background the actual work.
    if await _cron_common(request, "seo-monitor"):
        bg.add_task(_safe, run_monitoring("cron"), "seo-monitor")
    return {"accepted": True}


@router.post("/cron/seo-sync", status_code=202)
async def cron_sync(request: Request, bg: BackgroundTasks):
    # Cron endpoints must ack 2xx immediately; enqueue/background the actual work.
    if await _cron_common(request, "seo-sync"):
        bg.add_task(_safe, run_sync("cron"), "seo-sync")
    return {"accepted": True}


@router.post("/cron/geo-perplexity", status_code=202)
async def cron_geo(request: Request, bg: BackgroundTasks):
    # Cron endpoints must ack 2xx immediately; enqueue/background the actual work.
    if await _cron_common(request, "geo-perplexity"):
        bg.add_task(_safe, run_perplexity("cron"), "geo-perplexity")
    return {"accepted": True}

