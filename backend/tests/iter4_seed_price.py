# Iteration 4: seed-safety helper — snapshot counts and set organic-bajra price via Studio API (usage: python iter4_seed_price.py counts|set <price>)
import sys, os, time, json
import httpx, pyotp
from pymongo import MongoClient

sys.path.insert(0, "/app/backend")
from routes import AdminProductIn  # noqa

env = dict(l.strip().split("=", 1) for l in open("/app/backend/.env") if "=" in l)
mdb = MongoClient(env["MONGO_URL"].strip('"'))[env["DB_NAME"].strip('"')]
FE = dict(l.strip().split("=", 1) for l in open("/app/frontend/.env") if "=" in l)
API = FE["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
SLUG = "organic-bajra"


def counts():
    p = mdb.products.find_one({"slug": SLUG}, {"_id": 0})
    print(json.dumps({"products": mdb.products.count_documents({}), "recipes": mdb.recipes.count_documents({}),
                      "categories": mdb.categories.count_documents({}), "bajra_price": p.get("price"), "bajra_mrp": p.get("mrp"),
                      "bajra_updated": p.get("updated_at")}))


def set_price(price):
    c = httpx.Client(base_url=API, timeout=60)
    r = c.post("/studio/auth/login", json={"email": "qa.product-manager@qa.aaharnest.com", "password": "QaStudio#2026!x"})
    print("login", r.status_code)
    csrf = r.json()["csrf"]
    r = c.post("/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-Studio-CSRF": csrf})
    print("mfa", r.status_code, r.text[:100])
    c.get("/csrf")
    c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
    p = mdb.products.find_one({"slug": SLUG}, {"_id": 0})
    body = {k: v for k, v in p.items() if k in AdminProductIn.model_fields}
    body["price"] = price
    r = c.put(f"/admin/products/{SLUG}", json=body)
    print("put", r.status_code, r.text[:200] if r.status_code != 200 else r.json()["product"].get("price"))


if __name__ == "__main__":
    if sys.argv[1] == "counts":
        counts()
    else:
        set_price(int(sys.argv[2]))
