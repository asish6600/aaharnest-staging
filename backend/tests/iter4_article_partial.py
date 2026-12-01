# Iteration 4: Studio article partial update (title+status only must not wipe body/tags/sections)
import json, sys
import httpx, pyotp
from pymongo import MongoClient

env = dict(l.strip().split("=", 1) for l in open("/app/backend/.env") if "=" in l)
mdb = MongoClient(env["MONGO_URL"].strip('"'))[env["DB_NAME"].strip('"')]
FE = dict(l.strip().split("=", 1) for l in open("/app/frontend/.env") if "=" in l)
API = FE["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
SLUG = "how-to-store-millets-flours-and-cold-pressed-oils-at-home"

before = mdb.articles.find_one({"slug": SLUG}, {"_id": 0})
print("before status", before["status"], "title", before["title"], "tags", before.get("tags"), "body len", len(before.get("body") or ""), "sections", len(before.get("sections") or []))
c = httpx.Client(base_url=API, timeout=60)
r = c.post("/studio/auth/login", json={"email": "qa.content-manager@qa.aaharnest.com", "password": "QaStudio#2026!x"})
csrf = r.json()["csrf"]
r = c.post("/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-Studio-CSRF": csrf})
print("mfa", r.status_code)
c.get("/csrf")
c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
r = c.put(f"/studio/content/articles/{SLUG}", json={"title": before["title"], "status": "DRAFT"})
print("put", r.status_code, r.text[:150] if r.status_code != 200 else "")
after = mdb.articles.find_one({"slug": SLUG}, {"_id": 0})
for k in ("title", "status", "tags", "body", "sections", "summary", "image"):
    print(k, "SAME" if before.get(k) == after.get(k) else f"CHANGED {str(before.get(k))[:60]} -> {str(after.get(k))[:60]}")
print("public draft", httpx.get(f"{API}/articles/{SLUG}").status_code)
