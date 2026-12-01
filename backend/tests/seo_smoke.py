"""Smoke for Google Growth & SEO Studio. Usage: python tests/seo_smoke.py <https base> [email]"""
import sys, pyotp, requests
B = sys.argv[1].rstrip("/") + "/api"; EMAIL = sys.argv[2] if len(sys.argv) > 2 else "qa.content-manager@qa.aaharnest.com"
ok = True
def check(n, c, x=""):
    global ok; ok &= bool(c); print(("PASS " if c else "FAIL ") + n, x)
s = requests.Session(); s.get(f"{B}/csrf"); cs = s.cookies.get("an_csrf")
r = s.post(f"{B}/studio/auth/login", json={"email": EMAIL, "password": "QaStudio#2026!x"}, headers={"X-CSRF-Token": cs})
st = r.json().get("csrf")
r = s.post(f"{B}/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-CSRF-Token": cs, "X-Studio-CSRF": st})
check("studio login", r.status_code == 200, r.status_code); H = {"X-CSRF-Token": s.cookies.get("an_csrf"), "X-Studio-CSRF": r.json().get("csrf") or st}
o = s.get(f"{B}/studio/seo/overview").json()
states = {x["service"]: x["state"] for x in o["services"]}
check("no fake connected", all(v != "connected" for v in states.values()), states)
check("readiness rows", len(o["readiness"]) >= 10 and not any(x["status"] == "connected" for x in o["readiness"]))
i = s.get(f"{B}/studio/seo/integrations").json()
check("no secret in integrations", "private_key" not in str(i) and i["service_account_email"] is None)
check("bad GA4 property -> 400", s.put(f"{B}/studio/seo/integrations", json={**i["config"], "ga4_property_id": "G-ABC"}, headers=H).status_code == 400)
check("bad GTM tag -> 400", s.put(f"{B}/studio/seo/site-tags", json={"gtm_container_id": "<script>"}, headers=H).status_code == 400)
r = s.put(f"{B}/studio/seo/integrations", json={**i["config"], "gsc_property": "sc-domain:aaharnest.com"}, headers=H)
check("save gsc property", r.status_code == 200 and [x for x in r.json()["services"] if x["service"] == "gsc"][0]["state"] == "configured")
r = s.post(f"{B}/studio/seo/integrations/gsc/test", headers=H)
check("gsc test without credentials fails honestly", r.status_code == 400 and "GOOGLE_SERVICE_ACCOUNT_JSON" in r.text, r.status_code)
check("gsc state now error", [x for x in s.get(f"{B}/studio/seo/integrations").json()["services"] if x["service"] == "gsc"][0]["state"] == "error")
s.post(f"{B}/studio/seo/integrations/gsc/disconnect", headers=H)
m = s.get(f"{B}/studio/seo/merchant").json(); check("merchant eligible", m["eligible"] > 50, m["eligible"])
sm = s.get(f"{B}/studio/seo/sitemap").json(); check("sitemap valid", sm["valid"] and sm["url_count"] > 100, sm["url_count"])
a = s.post(f"{B}/studio/seo/audit", headers=H).json(); check("audit ran", "counts" in a, a.get("counts"))
p = s.get(f"{B}/studio/seo/products").json()["products"]; slug = p[0]["slug"]
r = s.put(f"{B}/studio/seo/products/{slug}", json={"seo_title": p[0]["suggested"]["seo_title"], "meta_description": p[0]["suggested"]["meta_description"], "image_alt": "", "noindex": False}, headers=H)
check("approve product seo", r.status_code == 200)
check("public override", requests.get(f"{B}/seo/product/{slug}").json()["seo"]["seo_title"] == p[0]["suggested"]["seo_title"])
r = s.put(f"{B}/studio/seo/products/{p[1]['slug']}", json={"seo_title": p[0]["suggested"]["seo_title"], "meta_description": "", "image_alt": "", "noindex": False}, headers=H)
check("duplicate title rejected", r.status_code == 400, r.status_code)
check("content", "topics" in s.get(f"{B}/studio/seo/content").json())
check("activity has seo events", any(x["action"].startswith("seo.") for x in s.get(f"{B}/studio/seo/activity").json()["activity"]))
check("anonymous blocked", requests.get(f"{B}/studio/seo/overview").status_code == 401)
print("ALL PASS" if ok else "SOME FAILED")
