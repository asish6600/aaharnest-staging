"""Iteration 8 shared helpers: temp TEST_ customers, csrf-aware session, cleanup."""
import os
import sys
import uuid

import requests
from dotenv import load_dotenv
from pymongo import MongoClient

load_dotenv("/app/frontend/.env")
load_dotenv("/app/backend/.env")
BASE = os.environ["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
mdb = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
sys.path.insert(0, "/app/backend")
from security import hash_password  # noqa: E402

PW = "Tscheck#2026x"


def make_user(tag):
    email = f"tscheck_{tag}.{uuid.uuid4().hex[:6]}@qa.aaharnest.com"
    uid = "tscheck_" + uuid.uuid4().hex[:10]
    mdb.users.insert_one({"id": uid, "email": email, "password_hash": hash_password(PW), "display_name": "TEST_" + tag,
                          "role": "customer", "email_verified": True, "account_status": "ACTIVE"})
    s = requests.Session()
    s.get(f"{BASE}/csrf")
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    r = s.post(f"{BASE}/auth/login", json={"email": email, "password": PW})
    assert r.status_code == 200, r.text
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    return s, uid, email


def cleanup_user(uid):
    mdb.orders.delete_many({"user_id": uid})
    mdb.addresses.delete_many({"user_id": uid})
    mdb.carts.delete_many({"cart_key": f"user:{uid}"})
    mdb.sessions.delete_many({"user_id": uid})
    mdb.users.delete_many({"id": uid})


def restock(slug, qty):
    mdb.products.update_one({"slug": slug}, {"$inc": {"stock": qty, "sales_count": -qty}})
