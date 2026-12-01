# Growth Studio AI batch drafts (mustard-oil/millet guides + Odia translations): presets, batch validation,
# suggestion kind filter, claim guardrail on approve, RBAC. Non-destructive (no AI generation, no approvals that succeed).
import time
import pytest
import httpx
import pyotp
from dotenv import dotenv_values

FE = dotenv_values("/app/frontend/.env")
BASE = FE["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
PW = "QaStudio#2026!x"
TOTP = pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")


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


# --- Presets
def test_presets_top20_and_topics(sa):
    r = sa.get("/studio/seo/ai/presets", params={"lang": "or", "limit": 20})
    assert r.status_code == 200, r.text
    d = r.json()
    assert d["lang"] == "or"
    assert len(d["top_products"]) == 20
    assert len(d["article_topics"]) == 6
    assert any("mustard oil" in t.lower() for t in d["article_topics"])
    assert any("millet" in t.lower() for t in d["article_topics"])
    slugs = [p["slug"] for p in d["top_products"]]
    assert len(set(slugs)) == 20
    names = [p["name"].lower() for p in d["top_products"]]
    assert len(set(names)) == 20  # duplicate pack sizes collapsed
    for p in d["top_products"]:
        assert {"slug", "name", "translated", "draft_pending", "units_sold"} <= set(p)
    assert "cold-pressed-mustard-oil" in slugs


def test_presets_other_lang_no_pending(sa):
    d = sa.get("/studio/seo/ai/presets", params={"lang": "hi", "limit": 5}).json()
    assert len(d["top_products"]) == 5
    assert d["lang"] == "hi"


# --- Batch validation (no AI calls)
def test_batch_empty_topics_400(sa):
    r = sa.post("/studio/seo/ai/batch", json={"kind": "article", "topics": ["  ", ""]})
    assert r.status_code == 400, r.text
    assert "topic" in r.json()["detail"].lower()


def test_batch_translation_without_lang_400(sa):
    r = sa.post("/studio/seo/ai/batch", json={"kind": "translation", "slugs": ["cold-pressed-mustard-oil"]})
    assert r.status_code == 400, r.text


def test_batch_translation_without_slugs_400(sa):
    r = sa.post("/studio/seo/ai/batch", json={"kind": "translation", "lang": "or", "slugs": []})
    assert r.status_code == 400, r.text


def test_batch_bad_kind_422(sa):
    assert sa.post("/studio/seo/ai/batch", json={"kind": "meta", "slugs": ["x"]}).status_code == 422


def test_batch_too_many_topics_400(sa):
    r = sa.post("/studio/seo/ai/batch", json={"kind": "article", "topics": [f"t{i}" for i in range(11)]})
    assert r.status_code == 400 and "10 topics" in r.text


def test_batch_status_bad_id_404(sa):
    assert sa.get("/studio/seo/ai/batch/does-not-exist").status_code == 404


# --- Suggestions filter
def test_suggestions_kind_translation(sa):
    d = sa.get("/studio/seo/ai/suggestions", params={"status": "PENDING", "kind": "translation"}).json()
    assert d["suggestions"], "expected pending translations"
    assert all(s["kind"] == "translation" and s["status"] == "PENDING" for s in d["suggestions"])
    assert all(s["target"].get("lang") == "or" for s in d["suggestions"])
    assert all("_id" not in s for s in d["suggestions"])


def test_suggestions_kind_article_flags(sa):
    d = sa.get("/studio/seo/ai/suggestions", params={"status": "PENDING", "kind": "article"}).json()
    arts = d["suggestions"]
    assert arts and all(s["kind"] == "article" for s in arts)
    flagged = [s for s in arts if any(f["type"] == "organic claim" for f in s["flags"])]
    assert len(flagged) >= 1
    for s in flagged:
        f = next(f for f in s["flags"] if f["type"] == "organic claim")
        assert "context" in f and "organic" in f["context"].lower()


def test_approve_flagged_article_unedited_400(sa):
    arts = sa.get("/studio/seo/ai/suggestions", params={"status": "PENDING", "kind": "article"}).json()["suggestions"]
    flagged = [s for s in arts if s["flags"]]
    if not flagged:
        pytest.skip("no flagged article pending")
    s = flagged[0]
    r = sa.post(f"/studio/seo/ai/suggestions/{s['id']}/approve", json={"payload": s["payload"]})
    assert r.status_code == 400, r.text
    assert "organic" in r.json()["detail"].lower()
    # still pending
    again = sa.get("/studio/seo/ai/suggestions", params={"status": "PENDING", "kind": "article"}).json()["suggestions"]
    assert any(x["id"] == s["id"] for x in again)


def test_approve_unknown_suggestion_404(sa):
    assert sa.post("/studio/seo/ai/suggestions/nope/approve", json={"payload": {}}).status_code == 404


# --- RBAC
def test_order_manager_forbidden_ai_batch():
    om = login("order-manager")
    assert om.get("/studio/seo/ai/presets").status_code == 403
    assert om.post("/studio/seo/ai/batch", json={"kind": "article", "topics": ["x"]}).status_code == 403
    assert om.get("/studio/seo/ai/suggestions", params={"kind": "translation"}).status_code == 403
    assert om.get("/studio/seo/ai/batch/x").status_code == 403


def test_unauthenticated_401():
    r = httpx.get(f"{BASE}/studio/seo/ai/presets", timeout=30)
    assert r.status_code in (401, 403)


# --- Storefront regression
def test_public_article_start_with_water():
    r = httpx.get(f"{BASE}/articles/start-with-water", timeout=30)
    assert r.status_code == 200
    assert r.json()["article"]["slug"] == "start-with-water"
