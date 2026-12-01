"""Google Growth & SEO Studio (Admin Studio).

Honesty rules baked in:
  * A Google service is "connected" ONLY after a real API call with the configured credentials
    succeeded (recorded with a timestamp). IDs alone = "configured"; nothing = "configuration required".
  * Credentials stay server-side: GOOGLE_SERVICE_ACCOUNT_JSON env var (platform secret store). The
    JSON is never returned by any endpoint — only the service-account e-mail, which the owner must
    add as a user in Search Console / GA4 / Merchant Center.
  * The Merchant feed and sitemap are generated live from the catalogue, so publish / price / stock /
    unpublish changes are reflected on the next fetch without a sync queue.
"""
import asyncio
import json
import os
import re
from datetime import datetime, timezone, timedelta
from xml.sax.saxutils import escape
import xml.etree.ElementTree as ET

import httpx
from urllib.parse import quote, urlparse
from fastapi import APIRouter, Depends, HTTPException, Request
from fastapi.responses import Response
from pydantic import BaseModel, Field

from db import db
from studio_security import require_perm, audit

router = APIRouter(prefix="/api")
SEO = require_perm("seo.manage")
CFG_KEY = "seo_studio"
SITE_KEY = "site_integrations"
SCOPES = {
    "gsc": "https://www.googleapis.com/auth/webmasters",
    "ga4": "https://www.googleapis.com/auth/analytics.readonly",
    "merchant": "https://www.googleapis.com/auth/content",
}
SETUP = {
    "gsc": ["Verify the production domain in Google Search Console (DNS or the HTML-tag code in Integrations).",
            "Create a Google Cloud service account, enable the Search Console API, add its JSON key as the GOOGLE_SERVICE_ACCOUNT_JSON secret.",
            "In Search Console > Settings > Users, add the service-account e-mail with Full permission.",
            "Enter the property (e.g. sc-domain:aaharnest.com or https://aaharnest.com/) and press Test."],
    "ga4": ["Create a GA4 property + web data stream; paste the Measurement ID (G-…) under Site tags.",
            "Enable the Google Analytics Data API for the service account's project.",
            "In GA4 Admin > Property access, add the service-account e-mail as Viewer.",
            "Enter the numeric GA4 Property ID and press Test."],
    "merchant": ["Create a Merchant Center account and verify/claim the website.",
                 "Add a Product source > 'Add products from a file' > scheduled fetch of the feed URL shown here.",
                 "Optional reporting: enable the Merchant API, add the service-account e-mail as a user, enter the Merchant ID and press Test."],
    "gtm": ["Create a web container in Google Tag Manager.", "Paste the GTM-XXXXXX ID under Site tags and press Test (checks the container is published)."],
    "ads": ["Create a Google Ads account and a 'Purchase' conversion action (Google tag).",
            "Enter the conversion ID (AW-…) and label. Purchases then report as conversions.",
            "Campaign reporting via the Google Ads API additionally needs a developer token + OAuth — not configured; no campaigns or budgets are ever changed from here."],
    "adsense": ["Apply in AdSense for the production domain.", "Paste the ca-pub-… Publisher ID under Site tags; ads.txt is generated from it.",
                "Mark 'Approved by Google' only after AdSense shows the site as Ready. Ads never render before that, and never on cart/checkout/payment."],
}


# ---------------- helpers ----------------
async def site_url() -> str:
    """Live domain set in this Studio, else APP_URL (see growth.site_url)."""
    from growth import site_url as _site
    return await _site()


def _sa_info() -> dict | None:
    raw = (os.environ.get("GOOGLE_SERVICE_ACCOUNT_JSON") or "").strip()
    if not raw:
        return None
    try:
        info = json.loads(raw)
        return info if info.get("client_email") and info.get("private_key") else None
    except ValueError:
        return None


async def _token(scope: str) -> str:
    from seo_growth import oauth_access_token
    tok = await oauth_access_token()  # connected company Google account (OAuth) takes precedence
    if tok:
        return tok
    info = _sa_info()
    if not info:
        raise HTTPException(400, "Google is not connected: use Connect Google account (OAuth) or set GOOGLE_SERVICE_ACCOUNT_JSON.")

    def mint():
        from google.oauth2 import service_account
        from google.auth.transport.requests import Request as GReq
        creds = service_account.Credentials.from_service_account_info(info, scopes=[scope])
        creds.refresh(GReq())
        return creds.token
    try:
        return await asyncio.to_thread(mint)
    except Exception as e:  # invalid key / disabled account
        raise HTTPException(502, f"Google rejected the service-account credentials: {str(e)[:200]}")


async def _google(method: str, url: str, scope: str, **kw) -> dict:
    tok = await _token(scope)
    for attempt in range(3):  # retry 429/5xx with backoff (quota friendly)
        async with httpx.AsyncClient(timeout=20) as c:
            r = await c.request(method, url, headers={"Authorization": f"Bearer {tok}"}, **kw)
        if r.status_code in (429, 500, 502, 503) and attempt < 2:
            await asyncio.sleep(1.5 * (attempt + 1)); continue
        if r.status_code >= 400:
            try:
                msg = r.json().get("error", {}).get("message") or r.text
            except ValueError:
                msg = r.text
            raise HTTPException(502, f"Google API {r.status_code}: {str(msg)[:300]}")
        return r.json() if r.content else {}
    return {}


async def _cfg() -> dict:
    return await db.app_config.find_one({"key": CFG_KEY}, {"_id": 0}) or {}


async def _site_tags() -> dict:
    return await db.app_config.find_one({"key": SITE_KEY}, {"_id": 0}) or {}


async def _set_status(svc: str, ok: bool, err: str | None = None, ident: str | None = None):
    now = datetime.now(timezone.utc).isoformat()
    upd = {f"status.{svc}.last_check": now, f"status.{svc}.ok": ok, f"status.{svc}.ident": ident}
    if ok:
        upd[f"status.{svc}.last_ok"] = now; upd[f"status.{svc}.last_error"] = None
    else:
        upd[f"status.{svc}.last_error"] = (err or "")[:300]
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"key": CFG_KEY, **upd}}, upsert=True)


def _state(svc: str, cfg: dict, tags: dict) -> dict:
    """configuration_required | configured | connected | waiting_review | error — never optimistic."""
    st = (cfg.get("status") or {}).get(svc) or {}
    ident = {"gsc": cfg.get("gsc_property"), "ga4": cfg.get("ga4_property_id") or tags.get("ga4_measurement_id"),
             "merchant": cfg.get("merchant_id"), "gtm": tags.get("gtm_container_id"),
             "ads": cfg.get("ads_conversion_id"), "adsense": tags.get("adsense_publisher_id")}[svc]
    needs_sa = svc in ("gsc", "ga4") or bool(svc == "merchant" and cfg.get("merchant_id"))
    if not ident:
        state = "configuration_required"
    elif st.get("ok") and st.get("ident") == ident:
        state = "connected"
    elif st.get("last_error") and st.get("ident") == ident:
        state = "error"
    elif svc == "adsense":
        state = "connected" if cfg.get("adsense_approved") else "waiting_review"
    else:
        state = "configured"
    return {"service": svc, "state": state, "identifier": ident, "last_ok": st.get("last_ok"), "last_check": st.get("last_check"),
            "last_error": st.get("last_error"), "needs_service_account": bool(needs_sa), "setup": SETUP[svc]}


# ---------------- integrations ----------------
class SeoConfigIn(BaseModel):
    gsc_property: str = Field("", max_length=200)
    ga4_property_id: str = Field("", max_length=20)
    merchant_id: str = Field("", max_length=20)
    ads_conversion_id: str = Field("", max_length=30)
    ads_conversion_label: str = Field("", max_length=60)
    adsense_approved: bool = False
    merchant_data_source_id: str = Field("", max_length=30)
    merchant_push_enabled: bool = False


def _validate(body: SeoConfigIn):
    if body.gsc_property and not re.fullmatch(r"(sc-domain:[a-z0-9.-]+|https?://[^\s]+/)", body.gsc_property.strip()):
        raise HTTPException(400, "Search Console property looks like sc-domain:example.com or https://www.example.com/")
    if body.ga4_property_id and not body.ga4_property_id.isdigit():
        raise HTTPException(400, "GA4 Property ID is the numeric ID (Admin > Property details), not the G- measurement ID")
    if body.merchant_id and not body.merchant_id.isdigit():
        raise HTTPException(400, "Merchant Center ID is numeric")
    if body.merchant_data_source_id and not body.merchant_data_source_id.isdigit():
        raise HTTPException(400, "Merchant data source ID is numeric")
    if body.merchant_push_enabled and not (body.merchant_id and body.merchant_data_source_id):
        raise HTTPException(400, "Real-time push needs both the Merchant Center ID and an API data source ID")
    if body.ads_conversion_id and not re.fullmatch(r"AW-\d{6,15}", body.ads_conversion_id.strip()):
        raise HTTPException(400, "Google Ads conversion ID looks like AW-123456789")


@router.get("/studio/seo/integrations")
async def integrations(staff=Depends(SEO)):
    cfg, tags = await _cfg(), await _site_tags()
    info = _sa_info()
    from seo_growth import oauth_doc, _oauth_public
    return {"services": [_state(s, cfg, tags) for s in SETUP], "service_account_email": info.get("client_email") if info else None,
            "oauth": _oauth_public(await oauth_doc()),
            "config": {k: cfg.get(k) or (False if k in ("adsense_approved", "merchant_push_enabled") else "") for k in SeoConfigIn.model_fields},
            "site_tags": {k: tags.get(k) for k in ("ga4_measurement_id", "gtm_container_id", "adsense_publisher_id", "search_console_verification")},
            "site_url": await _site_url_info(cfg)}


# ---------------- live website domain ----------------
class SiteUrlIn(BaseModel):
    live_site_url: str = Field("", max_length=200)


def _normalize_site_url(raw: str) -> str:
    """'aaharnest.com' / 'https://aaharnest.com/' -> 'https://aaharnest.com'. Empty clears."""
    v = (raw or "").strip()
    if not v:
        return ""
    if "://" not in v:
        v = "https://" + v
    u = urlparse(v)
    host = (u.hostname or "").lower()
    if u.scheme not in ("http", "https") or not host or u.query or u.fragment or u.path not in ("", "/") or u.username \
            or not (host == "localhost" or re.fullmatch(r"([a-z0-9-]+\.)+[a-z]{2,63}", host)):
        raise HTTPException(400, "Enter only the website address, e.g. https://aaharnest.com (no page path).")
    return f"{u.scheme}://{host}" + (f":{u.port}" if u.port else "")


async def _site_url_info(cfg: dict) -> dict:
    configured = (cfg.get("live_site_url") or "").strip()
    env = (os.environ.get("APP_URL") or "").strip().rstrip("/")
    effective = await site_url()
    return {"configured": configured, "effective": effective,
            "source": "studio" if configured else ("env" if env else "request"),
            "sitemap_url": f"{effective}/api/sitemap.xml", "feed_url": f"{effective}/api/merchant/feed.xml",
            "robots_url": f"{effective}/robots.txt", "last_check": cfg.get("domain_check") if (cfg.get("domain_check") or {}).get("base") == effective else None}


@router.put("/studio/seo/site-url")
async def save_site_url(body: SiteUrlIn, request: Request, staff=Depends(SEO)):
    url = _normalize_site_url(body.live_site_url)
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"key": CFG_KEY, "live_site_url": url}}, upsert=True)
    await audit("seo.site_url.update", actor=staff, request=request, meta={"live_site_url": url or "(cleared)"})
    return await _site_url_info(await _cfg())


@router.post("/studio/seo/site-url/check")
async def check_site_url(request: Request, staff=Depends(SEO)):
    """Fetches the live homepage, sitemap and robots.txt from the outside, like Google would."""
    base = await site_url()
    if not base:
        raise HTTPException(400, "Set the Live website URL first.")
    sitemap_url = f"{base}/api/sitemap.xml"

    async def probe(label: str, url: str, judge) -> dict:
        started = datetime.now(timezone.utc)
        try:
            async with httpx.AsyncClient(timeout=12, follow_redirects=True, headers={"User-Agent": "AaharNest-DomainCheck/1.0"}) as c:
                r = await c.get(url)
            ms = int((datetime.now(timezone.utc) - started).total_seconds() * 1000)
            ok, detail = judge(r)
            final = str(r.url)
            if ok and urlparse(final).hostname != urlparse(url).hostname:
                detail += f" (redirected to {final})"
            return {"label": label, "url": url, "ok": ok, "status_code": r.status_code, "ms": ms, "detail": detail}
        except httpx.HTTPError as e:
            return {"label": label, "url": url, "ok": False, "status_code": None, "ms": None,
                    "detail": f"Could not reach the address ({type(e).__name__}). Check DNS, SSL and that the site is published."}

    def home(r):
        if r.status_code != 200:
            return False, f"Homepage answered HTTP {r.status_code}."
        if "html" not in r.headers.get("content-type", ""):
            return False, "Answered, but not with a web page."
        return True, "Store homepage opens."

    def sitemap(r):
        if r.status_code != 200:
            return False, f"HTTP {r.status_code} — make sure your host forwards /api/… to this backend."
        try:
            n = len(ET.fromstring(r.content).findall("{http://www.sitemaps.org/schemas/sitemap/0.9}url"))
        except ET.ParseError:
            return False, "Answered, but it is not valid sitemap XML (often the website's HTML page instead)."
        if f"<loc>{base}/" not in r.text:
            return False, f"Valid XML with {n} URLs, but its links do not start with {base}."
        return True, f"Valid sitemap with {n} URLs on {base}."

    def robots(r):
        if r.status_code != 200 or "user-agent" not in r.text.lower() or "<html" in r.text.lower()[:500]:
            return False, f"No robots.txt file at the domain root (HTTP {r.status_code}). Download it below and upload it to your host."
        if f"sitemap: {sitemap_url}".lower() not in r.text.lower():
            return False, f"robots.txt found, but it does not point to {sitemap_url}. Upload the downloaded file to replace it."
        return True, "robots.txt found and points to your sitemap."

    checks = list(await asyncio.gather(probe("Live website", f"{base}/", home), probe("Sitemap", sitemap_url, sitemap),
                                       probe("robots.txt", f"{base}/robots.txt", robots)))
    if not base.startswith("https://"):
        checks.insert(0, {"label": "HTTPS", "url": base, "ok": False, "status_code": None, "ms": None, "detail": "Use an https:// address — Google and payment providers expect HTTPS."})
    res = {"base": base, "ok": all(c["ok"] for c in checks), "checked_at": datetime.now(timezone.utc).isoformat(), "checks": checks}
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"domain_check": res}}, upsert=True)
    await audit("seo.site_url.check", actor=staff, request=request, meta={"base": base, "ok": res["ok"]})
    return res


@router.put("/studio/seo/integrations")
async def save_integrations(body: SeoConfigIn, request: Request, staff=Depends(SEO)):
    _validate(body)
    doc = {k: (v.strip() if isinstance(v, str) else v) for k, v in body.model_dump().items()}
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"key": CFG_KEY, **doc}}, upsert=True)
    await audit("seo.integrations.update", actor=staff, request=request, meta={k: v for k, v in doc.items()})
    return await integrations(staff)


@router.post("/studio/seo/integrations/{svc}/disconnect")
async def disconnect(svc: str, request: Request, staff=Depends(SEO)):
    field = {"gsc": "gsc_property", "ga4": "ga4_property_id", "merchant": "merchant_id", "ads": "ads_conversion_id"}.get(svc)
    if not field:
        raise HTTPException(400, "Site tags (GTM / AdSense) are removed under Site tags.")
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {field: "", f"status.{svc}": {}}}, upsert=True)
    await audit("seo.integrations.disconnect", actor=staff, request=request, meta={"service": svc})
    return {"ok": True}


@router.post("/studio/seo/integrations/{svc}/test")
async def test_connection(svc: str, request: Request, staff=Depends(SEO)):
    cfg, tags = await _cfg(), await _site_tags()
    ident = _state(svc, cfg, tags)["identifier"] if svc in SETUP else None
    if not ident:
        raise HTTPException(400, "Enter the account / property identifier first.")
    try:
        if svc == "gsc":
            await _google("GET", f"https://www.googleapis.com/webmasters/v3/sites/{quote(ident, safe='')}", SCOPES["gsc"])
        elif svc == "ga4":
            if not cfg.get("ga4_property_id"):
                raise HTTPException(400, "Enter the numeric GA4 Property ID to test reporting access.")
            await _google("POST", f"https://analyticsdata.googleapis.com/v1beta/properties/{cfg['ga4_property_id']}:runReport", SCOPES["ga4"],
                          json={"dateRanges": [{"startDate": "7daysAgo", "endDate": "today"}], "metrics": [{"name": "sessions"}], "limit": 1})
            ident = cfg["ga4_property_id"]
        elif svc == "merchant":
            await _google("GET", f"https://merchantapi.googleapis.com/accounts/v1/accounts/{ident}", SCOPES["merchant"])
        elif svc == "gtm":
            async with httpx.AsyncClient(timeout=15) as c:
                r = await c.get("https://www.googletagmanager.com/gtm.js", params={"id": ident})
            if r.status_code != 200:
                raise HTTPException(502, f"Container {ident} is not published (gtm.js returned {r.status_code}).")
        elif svc == "adsense":
            base = await site_url()
            async with httpx.AsyncClient(timeout=15, follow_redirects=True) as c:
                r = await c.get(f"{base}/ads.txt")
            pub = ident[3:] if ident.startswith("ca-") else ident
            if pub not in r.text:
                raise HTTPException(502, f"{base}/ads.txt does not list {pub} (got HTTP {r.status_code}). ads.txt must be served at the domain root.")
        elif svc == "ads":
            raise HTTPException(400, "Google Ads reporting needs a developer token + OAuth, which are not configured. Conversion tracking uses the ID/label you saved.")
        await _set_status(svc, True, ident=ident)
        await audit("seo.integrations.test", actor=staff, request=request, meta={"service": svc, "ok": True})
    except HTTPException as e:
        await _set_status(svc, False, e.detail, ident=ident)
        await audit("seo.integrations.test", actor=staff, request=request, meta={"service": svc, "ok": False})
        raise
    return _state(svc, await _cfg(), tags)


# ---------------- Search Console ----------------
class GscQuery(BaseModel):
    days: int = Field(28, ge=1, le=480)
    dimension: str = Field("query", pattern="^(query|page|country|device|searchAppearance)$")
    page_filter: str = Field("", max_length=60)   # e.g. /product/ , /categories/ , /recipes/ , /articles/
    query_filter: str = Field("", max_length=80)


def _gsc_site(cfg):
    if not cfg.get("gsc_property"):
        raise HTTPException(400, "Search Console is not configured.")
    return quote(cfg["gsc_property"], safe="")


@router.post("/studio/seo/gsc/performance")
async def gsc_performance(body: GscQuery, staff=Depends(SEO)):
    cfg = await _cfg()
    site = _gsc_site(cfg)
    end = datetime.now(timezone.utc).date() - timedelta(days=2)  # GSC data lags ~2 days
    def rng(offset):
        e = end - timedelta(days=offset); return (e - timedelta(days=body.days - 1)).isoformat(), e.isoformat()
    filters = []
    if body.page_filter:
        filters.append({"dimension": "page", "operator": "contains", "expression": body.page_filter})
    if body.query_filter:
        filters.append({"dimension": "query", "operator": "contains", "expression": body.query_filter})
    async def q(s, e, dims):
        payload = {"startDate": s, "endDate": e, "dimensions": dims, "rowLimit": 25}
        if filters:
            payload["dimensionFilterGroups"] = [{"filters": filters}]
        return await _google("POST", f"https://www.googleapis.com/webmasters/v3/sites/{site}/searchAnalytics/query", SCOPES["gsc"], json=payload)
    cur_s, cur_e = rng(0); prev_s, prev_e = rng(body.days)
    cur, prev, rows = await asyncio.gather(q(cur_s, cur_e, []), q(prev_s, prev_e, []), q(cur_s, cur_e, [body.dimension]))
    await _set_status("gsc", True, ident=cfg["gsc_property"])
    tot = lambda d: (d.get("rows") or [{}])[0]
    return {"range": [cur_s, cur_e], "previous": [prev_s, prev_e], "totals": tot(cur), "previous_totals": tot(prev),
            "rows": rows.get("rows") or [], "synced_at": datetime.now(timezone.utc).isoformat(),
            "note": "Search Console data is sampled/aggregated and lags about 2 days."}


class InspectIn(BaseModel):
    url: str = Field(..., max_length=500)


@router.post("/studio/seo/gsc/inspect")
async def gsc_inspect(body: InspectIn, request: Request, staff=Depends(SEO)):
    cfg = await _cfg()
    _gsc_site(cfg)
    r = await _google("POST", "https://searchconsole.googleapis.com/v1/urlInspection/index:inspect", SCOPES["gsc"],
                      json={"inspectionUrl": body.url, "siteUrl": cfg["gsc_property"]})
    await audit("seo.gsc.inspect", actor=staff, request=request, meta={"url": body.url})
    return r.get("inspectionResult") or r


@router.post("/studio/seo/gsc/submit-sitemap")
async def gsc_submit_sitemap(request: Request, staff=Depends(SEO)):
    cfg = await _cfg()
    site = _gsc_site(cfg)
    feed = f"{await site_url()}/api/sitemap.xml"
    await _google("PUT", f"https://www.googleapis.com/webmasters/v3/sites/{site}/sitemaps/{quote(feed, safe='')}", SCOPES["gsc"])
    await audit("seo.gsc.sitemap_submit", actor=staff, request=request, meta={"sitemap": feed})
    st = await _google("GET", f"https://www.googleapis.com/webmasters/v3/sites/{site}/sitemaps", SCOPES["gsc"])
    return {"submitted": feed, "sitemaps": st.get("sitemap") or [], "note": "Submission helps discovery; it does not guarantee crawling or indexing."}


# ---------------- product SEO ----------------
def suggest_product_seo(p: dict, cat_name: str) -> dict:
    """Suggestions from verified catalogue fields only — no purity/organic/certification claims are
    added beyond what the product name itself already states."""
    name = p.get("name") or ""
    sizes = p.get("pack_size") or ""
    title = f"{name} | AaharNest"
    if len(title) > 60:
        title = name[:57] + "…"
    desc = f"Shop {name} at AaharNest" + (f" — {sizes} pack" if sizes else "") + f". View {cat_name.lower() if cat_name else 'product'} details, pack sizes, price and delivery information."
    terms = [t for t in [p.get("odia_name"), p.get("hindi_name"), *(p.get("aliases") or [])] if t]
    return {"seo_title": title, "meta_description": desc[:158], "image_alt": f"{name}" + (f" ({sizes})" if sizes else ""),
            "slug": re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-"), "search_terms": terms,
            "internal_links": [f"/categories/{p['category']}"] if p.get("category") else []}


@router.get("/studio/seo/products")
async def seo_products(staff=Depends(SEO)):
    cats = {c["slug"]: c["name"] for c in await db.categories.find({}, {"_id": 0, "slug": 1, "name": 1}).to_list(200)}
    out = []
    async for p in db.products.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1, "description": 1, "image": 1, "category": 1, "pack_size": 1,
                                                            "odia_name": 1, "hindi_name": 1, "aliases": 1, "seo": 1, "price": 1, "sku": 1}):
        sug = suggest_product_seo(p, cats.get(p.get("category"), ""))
        seo = p.get("seo") or {}
        issues = []
        if len(p.get("description") or "") < 60: issues.append("Short product description")
        if not p.get("image"): issues.append("Missing image")
        if not seo.get("meta_description"): issues.append("Using auto meta description")
        out.append({"slug": p["slug"], "name": p["name"], "seo": seo, "suggested": sug, "issues": issues, "noindex": bool(seo.get("noindex"))})
    return {"products": out}


class ProductSeoIn(BaseModel):
    seo_title: str = Field("", max_length=70)
    meta_description: str = Field("", max_length=170)
    image_alt: str = Field("", max_length=140)
    noindex: bool = False


@router.put("/studio/seo/products/{slug}")
async def save_product_seo(slug: str, body: ProductSeoIn, request: Request, staff=Depends(SEO)):
    if body.seo_title:
        dup = await db.products.find_one({"slug": {"$ne": slug}, "seo.seo_title": body.seo_title, "status": "PUBLISHED"}, {"_id": 0, "name": 1})
        if dup:
            raise HTTPException(400, f"Duplicate SEO title — already used by {dup['name']}.")
    r = await db.products.update_one({"slug": slug}, {"$set": {"seo": {**body.model_dump(), "approved_at": datetime.now(timezone.utc).isoformat(), "approved_by": staff.get("email")}}})
    if not r.matched_count:
        raise HTTPException(404, "Product not found")
    await audit("seo.product.update", actor=staff, request=request, meta={"slug": slug})
    return {"ok": True}


@router.get("/seo/product/{slug}")
async def public_product_seo(slug: str, lang: str = "en"):
    """Approved overrides for the storefront <head> (public, non-sensitive): SEO meta, approved FAQs,
    languages with a reviewed translation, and that translation for the requested language."""
    from seo_growth import reviewed_langs
    p = await db.products.find_one({"slug": slug, "status": "PUBLISHED"}, {"_id": 0, "seo": 1, "seo_faqs": 1, "i18n": 1})
    if not p:
        return {"seo": {}, "faqs": [], "langs": ["en"], "translation": None}
    langs = reviewed_langs(p)
    tr = (p.get("i18n") or {}).get(lang) if lang in langs and lang != "en" else None
    seo = {k: v for k, v in (p.get("seo") or {}).items() if k in ("seo_title", "meta_description", "image_alt", "noindex")}
    return {"seo": seo, "faqs": p.get("seo_faqs") or [], "langs": langs,
            "translation": {"name": tr["name"], "description": tr["description"]} if tr else None}


# ---------------- Merchant Center feed (official scheduled-fetch mechanism) ----------------
def _feed_item(p: dict, cats: dict, base: str) -> tuple[dict | None, list[str]]:
    missing = [f for f, ok in (("image", p.get("image")), ("description", len(p.get("description") or "") >= 20),
                               ("price", (p.get("price") or 0) > 0)) if not ok]
    if missing:
        return None, missing
    img = p["image"] if p["image"].startswith("http") else f"{base}{p['image']}"
    stock = p.get("stock") or 0
    item = {"id": p.get("sku") or p["slug"], "title": p["name"][:150], "description": (p.get("description") or "")[:5000],
            "link": f"{base}/en/product/{p['slug']}", "image_link": img, "availability": "in_stock" if stock > 0 and not p.get("out_of_stock") else "out_of_stock",
            "condition": "new", "brand": p.get("brand") or "AaharNest", "product_type": cats.get(p.get("category"), ""),
            "item_group_id": p.get("variant_group") or "", "size": p.get("pack_size") or ""}
    mrp, price = p.get("mrp") or 0, p.get("price") or 0
    if mrp > price:
        item["price"], item["sale_price"] = f"{mrp:.2f} INR", f"{price:.2f} INR"
    else:
        item["price"] = f"{price:.2f} INR"
    if p.get("gtin"):
        item["gtin"] = p["gtin"]
    else:
        item["identifier_exists"] = "no"
    return item, []


async def _feed_items():
    cats = {c["slug"]: c["name"] for c in await db.categories.find({}, {"_id": 0, "slug": 1, "name": 1}).to_list(200)}
    base = await site_url()
    items, rejected = [], []
    async for p in db.products.find({"status": "PUBLISHED", "is_combo": {"$ne": True}, "seo.noindex": {"$ne": True}}, {"_id": 0}):
        it, miss = _feed_item(p, cats, base)
        (items.append(it) if it else rejected.append({"slug": p["slug"], "name": p["name"], "missing": miss}))
    return items, rejected


@router.get("/merchant/feed.xml")
async def merchant_feed():
    items, _ = await _feed_items()
    out = ['<?xml version="1.0" encoding="UTF-8"?>', '<rss version="2.0" xmlns:g="http://base.google.com/ns/1.0"><channel>',
           "<title>AaharNest products</title>", f"<link>{escape(await site_url())}</link>", "<description>AaharNest catalogue feed</description>"]
    for it in items:
        out.append("<item>" + "".join(f"<g:{k}>{escape(str(v))}</g:{k}>" for k, v in it.items() if v != "") + "</item>")
    out.append("</channel></rss>")
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"feed_last_served": datetime.now(timezone.utc).isoformat()}}, upsert=True)
    return Response("".join(out), media_type="application/xml")


@router.get("/studio/seo/merchant")
async def merchant_status(staff=Depends(SEO)):
    items, rejected = await _feed_items()
    cfg = await _cfg()
    return {"feed_url": f"{await site_url()}/api/merchant/feed.xml", "eligible": len(items), "excluded": rejected,
            "missing_gtin": sum(1 for i in items if i.get("identifier_exists") == "no"), "feed_last_served": cfg.get("feed_last_served"),
            "note": "Feed is generated live from the catalogue — publish, price, discount, stock and unpublish changes appear on Google's next scheduled fetch. "
                    "Approval/rejection counts come from Merchant Center; free-listing eligibility is decided by Google."}


# ---------------- sitemap + audit + readiness ----------------
@router.get("/studio/seo/sitemap")
async def sitemap_status(staff=Depends(SEO)):
    from growth import sitemap_xml
    base = await site_url()
    class R: base_url = base + "/"
    resp = await sitemap_xml(R())  # type: ignore[arg-type]
    body = resp.body.decode()
    try:
        root = ET.fromstring(body); ok, err = True, None
        n = len(root.findall("{http://www.sitemaps.org/schemas/sitemap/0.9}url"))
    except ET.ParseError as e:
        ok, err, n = False, str(e), 0
    return {"url": f"{base}/api/sitemap.xml", "robots_url": f"{base}/robots.txt", "valid": ok, "error": err, "url_count": n,
            "generated_at": datetime.now(timezone.utc).isoformat(), "needs_index": n > 45000,
            "note": "Generated on request from published products, categories, recipes and articles (noindex products excluded)."}


async def run_audit() -> dict:
    issues = []
    def add(sev, check, item, fix):
        issues.append({"severity": sev, "check": check, "item": item, "fix": fix})
    cats = {c["slug"] for c in await db.categories.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1}).to_list(200)}
    titles, descs = {}, {}
    async for p in db.products.find({"status": "PUBLISHED"}, {"_id": 0}):
        nm = p["name"]
        t = (p.get("seo") or {}).get("seo_title") or nm
        titles.setdefault(t.lower(), []).append(nm)
        d = (p.get("seo") or {}).get("meta_description") or (p.get("description") or "")[:160]
        if d: descs.setdefault(d.lower(), []).append(nm)
        if not p.get("image"): add("high", "Missing product image", nm, "Upload a real product photo in Product Images.")
        if len(p.get("description") or "") < 60: add("medium", "Thin product description", nm, "Write a factual description (60+ characters) from verified product details.")
        if (p.get("price") or 0) <= 0: add("high", "Invalid price markup", nm, "Set a real selling price; Product/Offer markup needs price > 0.")
        if p.get("category") not in cats: add("medium", "Orphan product (no published category)", nm, "Assign a published category so it is linked internally.")
    for t, names in titles.items():
        if len(set(names)) > 1: add("medium", "Duplicate title", ", ".join(sorted(set(names))[:4]), "Give each product a unique SEO title in Product SEO Manager.")
    for d, names in descs.items():
        if len(set(names)) > 1: add("low", "Duplicate meta description", ", ".join(sorted(set(names))[:4]), "Write distinct descriptions.")
    async for a in db.articles.find({"status": "PUBLISHED"}, {"_id": 0, "title": 1, "summary": 1, "body": 1, "image": 1}):
        words = len(re.findall(r"\w+", str(a.get("body") or "")))
        if not a.get("summary"): add("medium", "Missing article meta description", a["title"], "Add a summary — it becomes the meta description.")
        if words and words < 300: add("low", "Thin article", a["title"], "Expand with original, useful detail (300+ words).")
        if not a.get("image"): add("low", "Article without image", a["title"], "Add a relevant image with alt text.")
    res = {"ran_at": datetime.now(timezone.utc).isoformat(), "issues": issues,
           "counts": {s: sum(1 for i in issues if i["severity"] == s) for s in ("high", "medium", "low")},
           "not_checked": ["Live HTTP crawl (broken links, redirects, 404s)", "Page speed / Core Web Vitals", "Rendered mobile layout"],
           "note": "Catalogue and content checks run server-side. Crawl, speed and rendering checks need the production URL plus PageSpeed / Search Console data."}
    await db.app_config.update_one({"key": CFG_KEY}, {"$set": {"last_audit": res}}, upsert=True)
    return res


@router.post("/studio/seo/audit")
async def audit_now(request: Request, staff=Depends(SEO)):
    res = await run_audit()
    await audit("seo.audit.run", actor=staff, request=request, meta=res["counts"])
    return res


@router.get("/studio/seo/overview")
async def overview(staff=Depends(SEO)):
    cfg, tags = await _cfg(), await _site_tags()
    services = [_state(s, cfg, tags) for s in SETUP]
    items, rejected = await _feed_items()
    base = await site_url()
    async def fetch(path):
        try:
            async with httpx.AsyncClient(timeout=10, follow_redirects=True) as c:
                return await c.get(base + path)
        except httpx.HTTPError:
            return None
    robots, sm = await asyncio.gather(fetch("/robots.txt"), fetch("/api/sitemap.xml"))
    st = {s["service"]: s["state"] for s in services}
    ck = lambda label, status, detail: {"label": label, "status": status, "detail": detail}
    readiness = [
        ck("Custom domain + HTTPS", "configuration_required" if "preview.emergentagent.com" in base or not base.startswith("https") else "implemented", base or "Live website URL not set"),
        ck("robots.txt at domain root", "implemented" if robots is not None and robots.status_code == 200 and "Sitemap:" in robots.text else "error", f"{base}/robots.txt"),
        ck("Sitemap reachable + valid XML", "implemented" if sm is not None and sm.status_code == 200 and sm.text.startswith("<?xml") else "error", f"{base}/api/sitemap.xml"),
        ck("Search Console ownership + API", {"connected": "connected", "error": "error"}.get(st["gsc"], "configuration_required"), "Verified property + service-account access"),
        ck("Product structured data (Product/Offer JSON-LD)", "implemented", "Validate a live URL in Google's Rich Results Test"),
        ck("Merchant Center feed", "implemented" if items else "error", f"{len(items)} eligible / {len(rejected)} excluded"),
        ck("Merchant Center account", {"connected": "connected", "error": "error"}.get(st["merchant"], "configuration_required"), "Feed registered as scheduled fetch"),
        ck("GA4 property", {"connected": "connected", "error": "error", "configured": "configuration_required"}.get(st["ga4"], "configuration_required"), tags.get("ga4_measurement_id") or "No Measurement ID"),
        ck("Consent before analytics", "implemented", "Tags load only after the visitor accepts analytics cookies"),
        ck("AdSense (optional)", {"connected": "connected", "waiting_review": "waiting_review", "error": "error"}.get(st["adsense"], "configuration_required"), tags.get("adsense_publisher_id") or "Not selected"),
        ck("Admin auth + permissions", "implemented", "Password + MFA, seo.manage permission"),
    ]
    return {"services": services, "readiness": readiness, "last_audit": cfg.get("last_audit"), "feed": {"eligible": len(items), "excluded": len(rejected)},
            "csr_note": "The storefront is a client-rendered React app. Googlebot renders JavaScript, but rendering can be deferred; "
                        "titles, meta and JSON-LD are set at runtime. For the strongest product-page discovery, add server-side prerendering for /product and /categories at the hosting layer."}


@router.get("/studio/seo/activity")
async def activity(staff=Depends(SEO)):
    rows = await db.audit_logs.find({"action": {"$regex": "^(seo\\.|product|campaign|article|recipe)"}}, {"_id": 0, "hash": 0, "prev_hash": 0}).sort("seq", -1).limit(100).to_list(100)
    return {"activity": rows}


@router.get("/studio/seo/content")
async def content_seo(staff=Depends(SEO)):
    arts = await db.articles.find({}, {"_id": 0, "slug": 1, "title": 1, "summary": 1, "status": 1, "category": 1, "updated_at": 1, "body": 1}).to_list(500)
    recs = await db.recipes.find({}, {"_id": 0, "slug": 1, "title": 1, "status": 1}).to_list(500)
    cats = await db.categories.find({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1}).to_list(200)
    covered = " ".join((a.get("title") or "").lower() for a in arts)
    topics = [{"topic": f"Buying guide: choosing {c['name'].lower()}", "intent": "commercial investigation", "category": c["slug"]}
              for c in cats if c["name"].split()[0].lower() not in covered][:8]
    topics += [{"topic": "Odia names of everyday ingredients (with what AaharNest stocks)", "intent": "informational", "category": ""},
               {"topic": "Cold-pressed vs refined edible oils: how they are made", "intent": "informational", "category": ""}]
    seen, dups = {}, []
    for a in arts:
        k = re.sub(r"\W+", " ", (a.get("title") or "").lower()).strip()
        if k in seen: dups.append([seen[k], a["title"]])
        seen[k] = a["title"]
    stale = [a["title"] for a in arts if a.get("updated_at") and a["updated_at"][:10] < (datetime.now(timezone.utc) - timedelta(days=365)).date().isoformat()]
    return {"articles": [{**{k: a.get(k) for k in ("slug", "title", "status", "category")}, "words": len(re.findall(r"\w+", str(a.get("body") or ""))), "has_summary": bool(a.get("summary"))} for a in arts],
            "recipes": len(recs), "topics": topics, "duplicates": dups, "stale": stale,
            "policy": "Drafts are reviewed and published by staff in Recipes & Articles — nothing is auto-published."}


# ---------------- site tags (GA4 measurement ID, GTM, AdSense, verification) ----------------
@router.put("/studio/seo/site-tags")
async def save_site_tags(request: Request, staff=Depends(SEO)):
    """Same validation as the legacy admin endpoint. Only well-formed public tag IDs are accepted —
    there is no free-form script field, so no admin can inject arbitrary code into the storefront."""
    from growth import IntegrationsIn, FIELDS, SETTINGS_KEY
    try:
        body = IntegrationsIn(**(await request.json()))
    except Exception as e:
        raise HTTPException(400, str(e).split("\n")[-1][:200] if "\n" in str(e) else str(e)[:200])
    doc = {f: getattr(body, f) for f in FIELDS}
    doc["updated_at"] = datetime.now(timezone.utc).isoformat()
    await db.app_config.update_one({"key": SETTINGS_KEY}, {"$set": {"key": SETTINGS_KEY, **doc}}, upsert=True)
    await audit("seo.site_tags.update", actor=staff, request=request, meta={k: v for k, v in doc.items() if k != "updated_at"})
    return {"ok": True}
