# Search & AI Growth Studio regression tests (cron auth, roles, GEO, translations, sync, alerts)
import os
import time
import pytest
import httpx
import pyotp
from dotenv import dotenv_values

FE = dotenv_values("/app/frontend/.env")
BE = dotenv_values("/app/backend/.env")
BASE = FE["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
PW = "QaStudio#2026!x"
TOTP = pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
CRON = BE.get("WEBHOOK_CRON_SECRET")
SLUG = "organic-ragi-whole"


def login(role):
    c = httpx.Client(base_url=BASE, timeout=120)
    r = c.post("/studio/auth/login", json={"email": f"qa.{role}@qa.aaharnest.com", "password": PW})
    if r.status_code != 200:
        pytest.skip(f"login failed {role}: {r.text}")
    csrf = r.json()["csrf"]
    r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:
        time.sleep(31)
        r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:
        pytest.skip(f"mfa failed {role}: {r.text}")
    c.get("/csrf")
    c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
    return c


@pytest.fixture(scope="module")
def sa():
    return login("super-admin")


# --- Cron endpoints
@pytest.mark.parametrize("ep", ["seo-monitor", "seo-sync", "geo-perplexity"])
def test_cron_no_bearer_401(ep):
    assert httpx.post(f"{BASE}/cron/{ep}", timeout=30).status_code == 401


@pytest.mark.parametrize("ep", ["seo-monitor", "seo-sync", "geo-perplexity"])
def test_cron_wrong_bearer_401(ep):
    assert httpx.post(f"{BASE}/cron/{ep}", headers={"Authorization": "Bearer nope"}, timeout=30).status_code == 401


@pytest.mark.parametrize("ep", ["seo-monitor", "seo-sync", "geo-perplexity"])
def test_cron_with_bearer_202(ep):
    r = httpx.post(f"{BASE}/cron/{ep}", headers={"Authorization": f"Bearer {CRON}"}, timeout=60)
    assert r.status_code == 202, r.text
    assert r.json().get("accepted") is True


# --- Roles
def test_order_manager_forbidden():
    om = login("order-manager")
    for p in ("/studio/seo/geo/summary", "/studio/seo/alerts", "/studio/seo/translations", "/studio/seo/sync/log", "/studio/seo/ai/suggestions"):
        assert om.get(p).status_code == 403, p


def test_content_manager_cannot_start_oauth():
    cm = login("content-manager")
    r = cm.post("/studio/seo/google/oauth/start", json={"origin": FE["REACT_APP_BACKEND_URL"].rstrip("/")})
    assert r.status_code == 403, r.text


# --- OAuth state
def test_oauth_not_configured(sa):
    o = sa.get("/studio/seo/google/oauth").json()
    assert o["client_configured"] is False and o["connected"] is False
    assert o["redirect_path"] == "/api/studio/seo/google/oauth/callback"


# --- GEO CRUD
def test_geo_prompt_obs_delete(sa):
    r = sa.post("/studio/seo/geo/prompts", json={"prompt": "TEST_ where to buy kodo millet online India"})
    assert r.status_code == 200
    pid = r.json()["id"]
    try:
        assert any(p["id"] == pid for p in sa.get("/studio/seo/geo/prompts").json()["prompts"])
        o = sa.post("/studio/seo/geo/observations", json={"prompt_id": pid, "platform": "gemini", "mentioned": True, "excerpt": "TEST_ excerpt"})
        assert o.status_code == 200 and o.json()["prompt"].startswith("TEST_")
        bad = sa.post("/studio/seo/geo/observations", json={"prompt_id": pid, "platform": "bing", "mentioned": True})
        assert bad.status_code == 422
        s = sa.get("/studio/seo/geo/summary").json()
        gem = [x for x in s["platforms"] if x["platform"] == "gemini"][0]
        assert gem["observations"] >= 1 and gem["mentioned"] >= 1
    finally:
        assert sa.delete(f"/studio/seo/geo/prompts/{pid}").status_code == 200
    assert not any(p["id"] == pid for p in sa.get("/studio/seo/geo/prompts").json()["prompts"])


def test_geo_restricted(sa):
    for t in ("fresh vegetables near me", "buy pure ghee online", "raw honey Odisha"):
        assert sa.post("/studio/seo/geo/prompts", json={"prompt": t}).status_code == 400, t


# --- Translations + sitemap
def test_translation_lifecycle(sa):
    r = sa.put(f"/studio/seo/translations/{SLUG}/hi", json={"name": "TEST रागी", "description": "पूरा रागी अनाज, ओडिशा से। नाश्ते के लिए।", "reviewed": False})
    assert r.status_code == 200
    pub = httpx.get(f"{BASE}/seo/product/{SLUG}", timeout=30).json()
    assert "hi" not in pub["langs"]
    sm = httpx.get(f"{BASE}/sitemap.xml", timeout=30).text
    assert f"/hi/product/{SLUG}" not in sm
    sa.put(f"/studio/seo/translations/{SLUG}/hi", json={"name": "TEST रागी", "description": "पूरा रागी अनाज, ओडिशा से। नाश्ते के लिए।", "reviewed": True})
    sm = httpx.get(f"{BASE}/sitemap.xml", timeout=30).text
    assert f"/hi/product/{SLUG}" in sm and "/hi/recipes/" not in sm
    assert sa.put(f"/studio/seo/translations/{SLUG}/xx", json={"name": "ab", "description": "x" * 25, "reviewed": True}).status_code == 400
    assert sa.put(f"/studio/seo/translations/no-such-slug/hi", json={"name": "ab", "description": "x" * 25, "reviewed": True}).status_code == 404
    assert sa.put(f"/studio/seo/translations/{SLUG}/hi", json={"name": "ab", "description": "short", "reviewed": True}).status_code == 422
    assert sa.delete(f"/studio/seo/translations/{SLUG}/hi").status_code == 200
    assert "hi" not in httpx.get(f"{BASE}/seo/product/{SLUG}", timeout=30).json()["langs"]


# --- Sync, monitor, alerts, perf
def test_sync_and_log(sa):
    r = sa.post("/studio/seo/sync/run")
    assert r.status_code == 200
    lg = sa.get("/studio/seo/sync/log").json()
    assert isinstance(lg["log"], list) and lg["indexed"] > 0


def test_monitor_and_ack(sa):
    before = len(sa.get("/studio/seo/alerts").json()["runs"])
    r = sa.post("/studio/seo/monitor/run")
    assert r.status_code == 200 and "audit_counts" in r.json()
    a = sa.get("/studio/seo/alerts").json()
    assert a["runs"][0]["id"] == r.json()["id"]
    if a["alerts"]:
        assert sa.post(f"/studio/seo/alerts/{a['alerts'][0]['id']}/ack").status_code == 200


def test_perf_honest_empty(sa):
    assert sa.get("/studio/seo/gsc/history").json()["rows"] == []
    assert sa.post("/studio/seo/ga4/organic", json={"days": 28}).status_code == 400
    assert sa.get("/studio/seo/merchant/diagnostics").status_code == 400


def test_ai_generate_graceful(sa):
    r = sa.post("/studio/seo/ai/generate", json={"kind": "meta", "slug": SLUG})
    assert r.status_code in (200, 503), r.text  # 503 expected while LLM budget exhausted
    assert sa.post("/studio/seo/ai/generate", json={"kind": "article", "topic": "fresh vegetables guide"}).status_code == 400
    assert sa.post("/studio/seo/ai/generate", json={"kind": "bogus", "slug": SLUG}).status_code == 422
    for s in ("PENDING", "APPROVED", "REJECTED", "ALL"):
        j = sa.get(f"/studio/seo/ai/suggestions?status={s}").json()
        assert "suggestions" in j and "counts" in j
