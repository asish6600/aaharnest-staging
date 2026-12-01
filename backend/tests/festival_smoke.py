"""Tier-1 smoke for the festival banner: Studio login (password + TOTP) -> publish a festival
campaign -> public endpoint -> priority on overlap -> negatives. Usage: python festival_smoke.py [base]"""
import sys
import pyotp
import requests
from datetime import datetime, timedelta, timezone

B = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8001").rstrip("/") + "/api"
IST = timezone(timedelta(hours=5, minutes=30))
ok = True


def check(name, cond, extra=""):
    global ok
    ok &= bool(cond)
    print(("PASS " if cond else "FAIL ") + name, extra)


s = requests.Session()
s.get(f"{B}/csrf")
cs = s.cookies.get("an_csrf")
r = s.post(f"{B}/studio/auth/login", json={"email": "qa.content-manager@qa.aaharnest.com", "password": "QaStudio#2026!x"}, headers={"X-CSRF-Token": cs})
st = r.json().get("csrf")
r = s.post(f"{B}/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-CSRF-Token": cs, "X-Studio-CSRF": st})
check("studio login + TOTP", r.status_code == 200, r.status_code)
st = r.json().get("csrf") or st
H = {"X-CSRF-Token": s.cookies.get("an_csrf"), "X-Studio-CSRF": st}

camps = {c["campaign_slug"]: c for c in s.get(f"{B}/admin/campaigns").json()["campaigns"]}
check("7 starter festival campaigns", all(f"festival-{k}" in camps for k in ("durga-puja", "diwali", "christmas", "new-year", "rath-yatra", "holi", "makar-sankranti")))

prods = [p["slug"] for p in requests.get(f"{B}/products", params={"q": "oil"}).json()["products"]][:4]
now = datetime.now(IST)
fmt = lambda d: d.strftime("%Y-%m-%dT%H:%M")  # naive IST, exactly what the Studio datetime-local sends
diwali = {**camps["festival-diwali"], "status": "active", "discount_value": 15, "discount_type": "percentage",
          "start_at": fmt(now - timedelta(hours=1)), "end_at": fmt(now + timedelta(days=14)), "priority": 20,
          "heading": "A brighter, purer Diwali", "product_slugs": prods, "animation_intensity": "standard"}
diwali.pop("is_live", None)
r = s.put(f"{B}/admin/campaigns/festival-diwali", json=diwali, headers=H)
check("publish Diwali", r.status_code == 200, r.status_code)

fc = requests.get(f"{B}/campaign/festival").json()["campaign"]
check("public festival = diwali", fc and fc["festival"] == "diwali", fc and fc.get("festival"))
check("discount + year + products", fc and fc["discount_value"] == 15 and fc["campaign_year"] == now.year and fc["has_products"])
camp_products = requests.get(f"{B}/products", params={"campaign": "festival-diwali"}).json()["products"]
check("campaign product filter", sorted(p["slug"] for p in camp_products) == sorted(prods), len(camp_products))

# overlap: a LOWER priority Holi campaign must not displace Diwali
holi = {**camps["festival-holi"], "status": "active", "start_at": fmt(now - timedelta(hours=1)), "end_at": fmt(now + timedelta(days=2)), "priority": 5}
holi.pop("is_live", None)
s.put(f"{B}/admin/campaigns/festival-holi", json=holi, headers=H)
check("overlap -> higher priority wins", requests.get(f"{B}/campaign/festival").json()["campaign"]["festival"] == "diwali")
# future-scheduled higher priority must not show yet
xmas = {**camps["festival-christmas"], "status": "active", "start_at": fmt(now + timedelta(days=40)), "end_at": fmt(now + timedelta(days=45)), "priority": 90}
xmas.pop("is_live", None)
s.put(f"{B}/admin/campaigns/festival-christmas", json=xmas, headers=H)
check("scheduled (future) campaign hidden", requests.get(f"{B}/campaign/festival").json()["campaign"]["festival"] == "diwali")
# reset the demo overlaps back to drafts
for slug, d in (("festival-holi", holi), ("festival-christmas", xmas)):
    s.put(f"{B}/admin/campaigns/{slug}", json={**d, "status": "inactive", "start_at": None, "end_at": None, "priority": 10}, headers=H)

# negatives
r = s.put(f"{B}/admin/campaigns/festival-diwali", json={**diwali, "festival": "halloween"}, headers=H)
check("unknown festival -> 400", r.status_code == 400, r.status_code)
r = s.put(f"{B}/admin/campaigns/festival-diwali", json={**diwali, "end_at": fmt(now - timedelta(days=3))}, headers=H)
check("end before start -> 400", r.status_code == 400, r.status_code)
r = requests.put(f"{B}/admin/campaigns/festival-diwali", json=diwali)
check("anonymous edit rejected", r.status_code in (401, 403), r.status_code)
print("ALL PASS" if ok else "SOME FAILED")
