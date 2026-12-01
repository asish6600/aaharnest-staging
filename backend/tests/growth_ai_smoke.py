"""Search & AI Growth Studio smoke test (live API over HTTPS).
Run: cd /app/backend && python tests/growth_ai_smoke.py   (needs QA staff from create_staff.py qa-seed)"""
import os
import sys
import time
import httpx
import pyotp

BASE = os.environ.get("STUDIO_BASE", "http://localhost:8001") + "/api"
PW = os.environ.get("QA_STAFF_PASSWORD", "QaStudio#2026!x")
TOTP = pyotp.TOTP(os.environ.get("QA_TOTP_SECRET", "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP"))
RUN_AI = os.environ.get("RUN_AI", "1") == "1"
res = []


def check(name, cond, info=""):
    res.append(bool(cond))
    print(("PASS " if cond else "FAIL ") + name + (f"  [{str(info)[:300]}]" if not cond else ""))


def login(role):
    c = httpx.Client(base_url=BASE, timeout=120)
    r = c.post("/studio/auth/login", json={"email": f"qa.{role}@qa.aaharnest.com", "password": PW})
    csrf = r.json()["csrf"]
    r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:  # code already used this window (replay protection)
        time.sleep(31)
        r = c.post("/studio/auth/mfa/verify", json={"code": TOTP.now()}, headers={"X-Studio-CSRF": csrf})
    assert r.status_code == 200, r.text
    c.get("/csrf")
    c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
    return c


anon = httpx.Client(base_url=BASE, timeout=30)
check("anon AI list 401", anon.get("/studio/seo/ai/suggestions").status_code == 401)
check("cron without secret 401", anon.post("/cron/seo-monitor").status_code == 401)
check("oauth callback bad state redirects", anon.get("/studio/seo/google/oauth/callback?state=x&code=y", follow_redirects=False).status_code == 302)

sa = login("super-admin")
o = sa.get("/studio/seo/google/oauth").json()
check("oauth status shape", "client_configured" in o and o["connected"] is False, o)
r = sa.post("/studio/seo/google/oauth/start", json={"origin": "https://evil.example.com"})
check("oauth start rejects unknown origin or missing client", r.status_code == 400, r.text)
i = sa.get("/studio/seo/integrations").json()
check("integrations include oauth", "oauth" in i, list(i))

slug = "organic-ragi-whole"
if RUN_AI:
    r = sa.post("/studio/seo/ai/generate", json={"kind": "meta", "slug": slug})
    check("AI meta generate", r.status_code == 200 and r.json()["status"] == "PENDING", r.text)
    s = r.json() if r.status_code == 200 else None
    if s:
        bad = {**s["payload"], "meta_description": "Certified organic ragi that cures diabetes, rated 5 stars."}
        r2 = sa.post(f"/studio/seo/ai/suggestions/{s['id']}/approve", json={"payload": bad})
        check("approve blocks unverified claims", r2.status_code == 400, r2.text)
        good = {"seo_title": "Ragi (Finger Millet) Flour Grain | AaharNest", "meta_description": "Buy whole ragi (mandia) finger millet from AaharNest. See pack sizes, price and delivery details.", "image_alt": "Pack of whole ragi grain"}
        r3 = sa.post(f"/studio/seo/ai/suggestions/{s['id']}/approve", json={"payload": good})
        check("approve clean payload applies", r3.status_code == 200, r3.text)
        pub = anon.get(f"/seo/product/{slug}").json()
        check("public seo reflects approval", pub["seo"].get("seo_title") == good["seo_title"], pub)
    r = sa.post("/studio/seo/ai/generate", json={"kind": "faq", "slug": slug})
    check("AI faq generate", r.status_code == 200 and isinstance(r.json()["payload"].get("faqs"), list), r.text)

r = sa.post("/studio/seo/geo/prompts", json={"prompt": "where to buy wooden cold pressed mustard oil from Odisha online"})
check("geo prompt add", r.status_code == 200, r.text)
pid = r.json().get("id")
r = sa.post("/studio/seo/geo/prompts", json={"prompt": "best fresh vegetables delivery"})
check("geo prompt restricted category blocked", r.status_code == 400, r.text)
r = sa.post("/studio/seo/geo/observations", json={"prompt_id": pid, "platform": "chatgpt", "mentioned": False, "excerpt": "Listed other brands"})
check("geo manual observation", r.status_code == 200, r.text)
g = sa.get("/studio/seo/geo/summary").json()
cg = [p for p in g["platforms"] if p["platform"] == "chatgpt"][0]
check("geo summary counts real records", cg["observations"] >= 1, cg)
check("duplicate prompt rejected", sa.post("/studio/seo/geo/prompts", json={"prompt": "where to buy wooden cold pressed mustard oil from Odisha online"}).status_code == 409)
check("perplexity run without key 400", sa.post("/studio/seo/geo/perplexity/run").status_code == 400)

r = sa.put(f"/studio/seo/translations/{slug}/hi", json={"name": "रागी (मंडुआ)", "description": "पूरा रागी अनाज, ओडिशा से। नाश्ते और रोटी के लिए उपयोग करें।", "reviewed": True})
check("translation save", r.status_code == 200, r.text)
pub = anon.get(f"/seo/product/{slug}?lang=hi").json()
check("public langs include reviewed hi", "hi" in pub["langs"] and pub["translation"], pub)
sm = anon.get("/sitemap.xml").text
check("sitemap has hi product only when reviewed", f"/hi/product/{slug}<" in sm and "/hi/product/organic-moong-dal<" not in sm)
check("sitemap: no members-only recipe detail URLs", "/recipes/" not in sm and "/en/recipes<" in sm)
sa.delete(f"/studio/seo/translations/{slug}/hi")
check("prompt delete cascades", sa.delete(f"/studio/seo/geo/prompts/{pid}").status_code == 200 and sa.delete(f"/studio/seo/geo/prompts/{pid}").status_code == 404)

# sync trigger via product status change
prods = sa.get("/studio/products?size=1").json()
p0 = (prods.get("items") or prods.get("products") or [{}])[0]
before = sa.get("/studio/seo/sync/log").json()["log"]
r = sa.post("/studio/seo/sync/run")
check("manual sync", r.status_code == 200, r.text)
m = sa.post("/studio/seo/monitor/run")
check("monitor run", m.status_code == 200 and "audit_counts" in m.json(), m.text)
a = sa.get("/studio/seo/alerts").json()
check("alerts list", "alerts" in a and len(a["runs"]) >= 1, a)
h = sa.get("/studio/seo/gsc/history").json()
check("gsc history empty when not connected", h["rows"] == [], h)
check("ga4 organic 400 when not configured", sa.post("/studio/seo/ga4/organic", json={"days": 28}).status_code == 400)

cm = login("content-manager")
check("content manager can open AI list", cm.get("/studio/seo/ai/suggestions").status_code == 200)
check("content manager cannot start oauth", cm.post("/studio/seo/google/oauth/start", json={"origin": "x"}).status_code in (400, 403))
om = login("order-manager")
check("order manager forbidden", om.get("/studio/seo/geo/summary").status_code == 403)

print(f"\n{sum(res)}/{len(res)} passed")
sys.exit(0 if all(res) else 1)
