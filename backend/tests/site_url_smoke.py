"""Smoke for the editable Live website URL. Usage: python tests/site_url_smoke.py <https base> [email]"""
import sys, pyotp, requests
B = sys.argv[1].rstrip("/") + "/api"; EMAIL = sys.argv[2] if len(sys.argv) > 2 else "qa.super-admin@qa.aaharnest.com"
ok = True
def check(n, c, x=""):
    global ok; ok &= bool(c); print(("PASS " if c else "FAIL ") + n, x)
s = requests.Session(); s.get(f"{B}/csrf"); cs = s.cookies.get("an_csrf")
r = s.post(f"{B}/studio/auth/login", json={"email": EMAIL, "password": "QaStudio#2026!x"}, headers={"X-CSRF-Token": cs})
st = r.json().get("csrf")
r = s.post(f"{B}/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-CSRF-Token": cs, "X-Studio-CSRF": st})
check("studio login", r.status_code == 200, r.status_code); H = {"X-CSRF-Token": s.cookies.get("an_csrf"), "X-Studio-CSRF": r.json().get("csrf") or st}
check("anonymous blocked", requests.put(f"{B}/studio/seo/site-url", json={"live_site_url": "x.com"}).status_code in (401, 403))
check("bad url -> 400", s.put(f"{B}/studio/seo/site-url", json={"live_site_url": "https://shop.example.com/en/home?x=1"}, headers=H).status_code == 400)
r = s.put(f"{B}/studio/seo/site-url", json={"live_site_url": "www.Example-Shop.com/"}, headers=H)
check("save normalises", r.status_code == 200 and r.json()["configured"] == "https://www.example-shop.com" and r.json()["source"] == "studio", r.text[:200])
D = "https://www.example-shop.com"
check("integrations shows it", s.get(f"{B}/studio/seo/integrations").json()["site_url"]["effective"] == D)
check("sitemap uses it", f"<loc>{D}/en" in requests.get(f"{B}/sitemap.xml").text)
check("robots uses it", f"Sitemap: {D}/api/sitemap.xml" in requests.get(f"{B}/robots.txt").text)
check("feed uses it", f"<link>{D}</link>" in requests.get(f"{B}/merchant/feed.xml").text and f"{D}/en/product/" in requests.get(f"{B}/merchant/feed.xml").text)
check("public site_url", requests.get(f"{B}/site-integrations").json()["site_url"] == D)
check("studio sitemap status", s.get(f"{B}/studio/seo/sitemap").json()["url"] == f"{D}/api/sitemap.xml")
if "--keep" not in sys.argv:
    r = s.put(f"{B}/studio/seo/site-url", json={"live_site_url": ""}, headers=H)
    check("clear -> fallback", r.status_code == 200 and r.json()["configured"] == "" and r.json()["source"] != "studio")
    check("public site_url cleared", requests.get(f"{B}/site-integrations").json()["site_url"] is None)
print("ALL PASS" if ok else "SOME FAILED")

# --- domain check + robots download + email links (set the preview as the "live" domain) ---
P = sys.argv[1].rstrip("/")
r = s.put(f"{B}/studio/seo/site-url", json={"live_site_url": P}, headers=H); check("set preview as live", r.status_code == 200)
c = s.post(f"{B}/studio/seo/site-url/check", headers=H).json()
check("domain check runs", len(c.get("checks", [])) == 3, [(x["label"], x["ok"], x["detail"][:60]) for x in c.get("checks", [])])
check("homepage + sitemap ok", all(x["ok"] for x in c["checks"] if x["label"] in ("Live website", "Sitemap")))
check("last_check persisted", (s.get(f"{B}/studio/seo/integrations").json()["site_url"]["last_check"] or {}).get("base") == P)
rb = requests.get(f"{B}/robots.txt").text
check("robots download content", rb.startswith("User-agent: *") and f"Sitemap: {P}/api/sitemap.xml" in rb and "Disallow: /*/cart" in rb)
s.put(f"{B}/studio/seo/site-url", json={"live_site_url": "www.bad-domain-xyz-aahar.invalid"}, headers=H)
c = s.post(f"{B}/studio/seo/site-url/check", headers=H).json()
check("unreachable domain fails honestly", c["ok"] is False and all(not x["ok"] for x in c["checks"]), c["checks"][0]["detail"][:80])
check("check needs auth", requests.post(f"{B}/studio/seo/site-url/check").status_code in (401, 403))
s.put(f"{B}/studio/seo/site-url", json={"live_site_url": ""}, headers=H)
print("ALL PASS" if ok else "SOME FAILED")
