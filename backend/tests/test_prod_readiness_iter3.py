# Iteration 3 production-readiness regression: trust marks, SEO files, site-integrations, draft gating, article sync
import os
import time
import httpx
import pytest
import pyotp

FE = dict(l.strip().split("=", 1) for l in open("/app/frontend/.env") if "=" in l)
BASE = FE["REACT_APP_BACKEND_URL"].rstrip("/")
API = BASE + "/api"
PW = "QaStudio#2026!x"
TOTP = pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
DRAFT_ARTICLE = "how-to-store-millets-flours-and-cold-pressed-oils-at-home"


def studio(role):
    c = httpx.Client(base_url=API, timeout=60)
    r = c.post("/studio/auth/login", json={"email": f"qa.{role}@qa.aaharnest.com", "password": PW})
    if r.status_code != 200:
        pytest.skip(f"studio login {role}: {r.status_code} {r.text[:120]}")
    csrf = r.json()["csrf"]
    r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:
        time.sleep(31)
        r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:
        pytest.skip(f"mfa {role}: {r.text[:120]}")
    c.get("/csrf")
    c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
    return c


# --- Trust marks (public)
def test_trust_marks_preview_placeholders():
    d = httpx.get(f"{API}/content/trust-marks", timeout=30).json()
    assert d["preview"] is True
    assert {m["key"] for m in d["marks"]} == {"fssai", "iso22000", "iso9001"}
    for m in d["marks"]:
        assert m["placeholder"] is True and m["number"] == ""


def test_trust_marks_production_host_hidden():
    d = httpx.get("http://localhost:8001/api/content/trust-marks", headers={"Host": "aaharnest.com"}, timeout=30).json()
    assert d == {"marks": [], "preview": False}


# --- Site integrations
def test_site_integrations_ads_fields():
    d = httpx.get(f"{API}/site-integrations", timeout=30).json()
    assert "ads_conversion_id" in d and "ads_conversion_label" in d
    assert d["ads_conversion_id"] is None and d["ads_conversion_label"] is None


# --- Sitemap / robots
def test_sitemap_no_recipe_details():
    x = httpx.get(f"{API}/sitemap.xml", timeout=60).text
    assert "/en/recipes</loc>" in x
    assert "/recipes/" not in x
    assert "/en/articles/start-with-water" in x
    assert DRAFT_ARTICLE not in x


@pytest.mark.parametrize("path", ["/robots.txt", "/api/robots.txt"])
def test_robots(path):
    r = httpx.get(BASE + path, timeout=30)
    assert r.status_code == 200 and "text/plain" in r.headers["content-type"]
    assert "User-agent: *" in r.text and "Disallow: /studio" in r.text and "Sitemap:" in r.text


# --- Draft / members-only gating
def test_draft_article_404():
    assert httpx.get(f"{API}/articles/{DRAFT_ARTICLE}", timeout=30).status_code == 404


def test_published_article_200():
    assert httpx.get(f"{API}/articles/start-with-water", timeout=30).status_code == 200


def test_recipe_detail_requires_login():
    assert httpx.get(f"{API}/recipes/chakuli-pitha", timeout=30).status_code == 401


# --- Studio trust marks validation (compliance manager)
def test_trust_mark_invalid_fssai_rejected():
    c = studio("compliance-manager")
    r = c.put("/studio/trust-marks/fssai", json={"number": "123", "valid_until": "", "enabled": True})
    assert r.status_code == 400 and "14 digits" in r.text
    marks = c.get("/studio/trust-marks").json()["marks"]
    assert marks["fssai"]["number"] == "" and marks["fssai"]["placeholder"] is True


# --- Catalogue sync picks up article edits
def test_article_edit_creates_sync_row():
    c = studio("content-manager")
    items = c.get("/studio/content/articles", params={"q": DRAFT_ARTICLE}).json()["items"]
    art = next((a for a in items if a["slug"] == DRAFT_ARTICLE), None)
    if not art:
        pytest.skip("draft article missing")
    # Draft edits are invisible to the site (no sync row by design); publish then unpublish the test-created draft.
    body = {k: art.get(k) for k in ("title", "summary", "image", "tags") if art.get(k) is not None}

    def step(status, expect):
        before_ids = {r["id"] for r in c.get("/studio/seo/sync/log").json()["log"]}
        r = c.put(f"/studio/content/articles/{DRAFT_ARTICLE}", json={**body, "status": status})
        assert r.status_code == 200, r.text
        t0 = time.time()
        while time.time() - t0 < 20:
            time.sleep(2)
            new = [r for r in c.get("/studio/seo/sync/log").json()["log"] if r["id"] not in before_ids]
            hits = [ch for row in new for ch in row.get("changes") or [] if ch.get("slug") == f"article:{DRAFT_ARTICLE}"]
            if hits:
                print(status, "sync row after", round(time.time() - t0, 1), "s", hits[0])
                assert hits[0]["change"] == expect
                return
        pytest.fail(f"no article sync row within 20s after {status}")

    try:
        step("PUBLISHED", "added")
    finally:
        step("DRAFT", "removed")
    assert httpx.get(f"{API}/articles/{DRAFT_ARTICLE}", timeout=30).status_code == 404
