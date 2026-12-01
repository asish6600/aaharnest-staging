"""Iteration 7: POST /api/payments/switch-to-cod + cron auth. Uses temp TEST customers (no email to owner)."""
import os
import sys
import uuid
from datetime import datetime, timezone, timedelta

import pytest
import requests
from dotenv import load_dotenv
from pymongo import MongoClient

load_dotenv("/app/frontend/.env")
load_dotenv("/app/backend/.env")
BASE = os.environ["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
mdb = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
sys.path.insert(0, "/app/backend")
from security import hash_password  # noqa: E402

PW = "RzpCod#2026x"
ADDR = {"full_name": "TEST COD", "mobile": "9876543210", "address": "1 Test", "city": "Bhubaneswar", "state": "Odisha", "pincode": "751001"}
MADE, USERS = [], []


def _user():
    email = f"test_cod.{uuid.uuid4().hex[:6]}@qa.aaharnest.com"
    uid = str(uuid.uuid4())
    mdb.users.insert_one({"id": uid, "email": email, "password_hash": hash_password(PW), "display_name": "TEST COD",
                          "role": "customer", "email_verified": True, "account_status": "ACTIVE"})
    USERS.append(uid)
    s = requests.Session()
    s.get(f"{BASE}/csrf")
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    r = s.post(f"{BASE}/auth/login", json={"email": email, "password": PW})
    assert r.status_code == 200, r.text
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    return s, uid


def _order(uid, **extra):
    now = datetime.now(timezone.utc)
    prod = mdb.products.find_one({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1})
    n = "AN" + now.strftime("%y%m%d") + "7" + uuid.uuid4().hex[:5].upper()
    doc = {"id": str(uuid.uuid4()), "order_number": n, "user_id": uid,
           "items": [{"slug": prod["slug"], "name": "TEST_" + prod["name"], "qty": 1, "price": 123, "line_total": 123}],
           "address": ADDR, "subtotal": 123, "shipping": 0, "grand_total": 123, "eta": "3-5 days",
           "status": "PENDING_PAYMENT", "payment_method": "razorpay", "payment_status": "PENDING",
           "payment_expires_at": (now + timedelta(minutes=20)).isoformat(), "razorpay_order_id": "order_fake123",
           "created_at": now.isoformat(), "updated_at": now.isoformat(),
           "status_history": [{"status": "PENDING_PAYMENT", "at": now.isoformat()}]}
    doc.update(extra)
    mdb.orders.insert_one(doc)
    MADE.append(n)
    return n


@pytest.fixture(scope="module")
def users():
    a = _user()
    b = _user()
    yield a, b
    mdb.orders.delete_many({"order_number": {"$in": MADE}})
    mdb.coin_ledger.delete_many({"order_number": {"$in": MADE}})
    mdb.payment_attempts.delete_many({"order_number": {"$in": MADE}})
    mdb.sessions.delete_many({"user_id": {"$in": USERS}})
    mdb.users.delete_many({"id": {"$in": USERS}})


class TestSwitchToCod:
    def test_switch_happy_then_409(self, users):
        (s, uid), _ = users
        n = _order(uid)
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 200, r.text
        d = r.json()
        assert d["status"] == "switched"
        o = d["order"]
        assert o["status"] == "PLACED" and o["payment_method"] == "cod" and o["grand_total"] == 123
        assert "payment_expires_at" not in o and o.get("switched_to_cod_at")
        db = mdb.orders.find_one({"order_number": n})
        assert db["status"] == "PLACED" and db["payment_method"] == "cod" and db["payment_status"] == "PENDING"
        r2 = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r2.status_code == 409, r2.text

    def test_cod_placed_order_409(self, users):
        (s, uid), _ = users
        n = _order(uid, status="PLACED", payment_method="cod", payment_status="PENDING", payment_expires_at=None, razorpay_order_id=None)
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 409

    def test_paid_order_409(self, users):
        (s, uid), _ = users
        n = _order(uid, status="PLACED", payment_status="PAID", razorpay_payment_id="pay_fake")
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 409
        assert "already paid" in r.json()["detail"].lower()

    def test_expired_pending_409(self, users):
        (s, uid), _ = users
        n = _order(uid, payment_expires_at=(datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat())
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 409
        o = mdb.orders.find_one({"order_number": n})
        if o["status"] == "CANCELLED":  # auto-release restored stock that this fake order never took; undo
            for line in o["items"]:
                mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        assert o["status"] == "CANCELLED"

    def test_unauth_401(self, users):
        (_, uid), _ = users
        n = _order(uid)
        s = requests.Session()
        s.get(f"{BASE}/csrf")
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n}, headers={"X-CSRF-Token": s.cookies.get("an_csrf") or ""})
        assert r.status_code == 401, r.text

    def test_other_users_order_404(self, users):
        (_, uid), (s2, _) = users
        n = _order(uid)
        r = s2.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 404
        assert mdb.orders.find_one({"order_number": n})["status"] == "PENDING_PAYMENT"

    def test_missing_csrf_rejected(self, users):
        (s, uid), _ = users
        n = _order(uid)
        r = requests.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n}, cookies=s.cookies)
        assert r.status_code in (401, 403), r.text
        assert mdb.orders.find_one({"order_number": n})["status"] == "PENDING_PAYMENT"

    def test_cod_blocked_pin_400(self, users):
        (s, uid), _ = users
        cfg = mdb.app_config.find_one({"key": "serviceability"}) or {}
        pref = (cfg.get("blocked_prefixes") or [None])[0]
        if not pref:
            pytest.skip("no COD blocked prefixes configured")
        n = _order(uid, address={**ADDR, "pincode": (pref + "000000")[:6]})
        r = s.post(f"{BASE}/payments/switch-to-cod", json={"order_number": n})
        assert r.status_code == 400


class TestCron:
    def test_cron_no_bearer_401(self):
        r = requests.post(f"{BASE}/cron/payments-expire")
        assert r.status_code == 401
