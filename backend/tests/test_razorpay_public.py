"""Razorpay (keys absent) + COD regression over the public URL.
Uses a temp TEST customer inserted in Mongo and the QA Order Manager staff account."""
import asyncio
import os
import time
import uuid
from datetime import datetime, timezone, timedelta

import pyotp
import pytest
import requests
from dotenv import load_dotenv
from pymongo import MongoClient

load_dotenv("/app/frontend/.env")
load_dotenv("/app/backend/.env")
BASE = os.environ["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"
mdb = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]

import sys
sys.path.insert(0, "/app/backend")
from security import hash_password  # noqa: E402

PW = "RzpPub#2026x"
ADDR = {"full_name": "TEST RZP", "mobile": "9876543210", "address": "12 Test Street", "city": "Bhubaneswar",
        "state": "Odisha", "pincode": "751001"}


@pytest.fixture(scope="module")
def ctx():
    email = f"test_rzp.{uuid.uuid4().hex[:6]}@qa.aaharnest.com"
    uid = str(uuid.uuid4())
    mdb.users.insert_one({"id": uid, "email": email, "password_hash": hash_password(PW), "display_name": "TEST RZP",
                          "role": "customer", "email_verified": True, "account_status": "ACTIVE"})
    prod = mdb.products.find_one({"status": "PUBLISHED", "stock": {"$gte": 20}}, {"_id": 0, "slug": 1, "stock": 1})
    s = requests.Session()
    s.get(f"{BASE}/csrf")
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    r = s.post(f"{BASE}/auth/login", json={"email": email, "password": PW})
    assert r.status_code == 200, r.text
    s.headers["X-CSRF-Token"] = s.cookies.get("an_csrf")
    c = {"s": s, "uid": uid, "slug": prod["slug"], "stock0": prod["stock"], "made": []}
    yield c
    for n in c["made"]:
        o = mdb.orders.find_one({"order_number": n})
        if o and o.get("status") != "CANCELLED":
            for line in o.get("items") or []:
                mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": line["qty"], "sales_count": -line["qty"]}})
    mdb.orders.delete_many({"order_number": {"$in": c["made"]}})
    mdb.coin_ledger.delete_many({"order_number": {"$in": c["made"]}})
    mdb.carts.delete_many({"cart_key": f"user:{uid}"})
    mdb.sessions.delete_many({"user_id": uid})
    mdb.users.delete_one({"id": uid})


def staff_login():
    s = requests.Session()
    r = s.post(f"{BASE}/studio/auth/login", json={"email": "qa.order-manager@qa.aaharnest.com", "password": "QaStudio#2026!x"})
    assert r.status_code == 200, r.text
    csrf = r.json()["csrf"]
    last = mdb.staff.find_one({"email": "qa.order-manager@qa.aaharnest.com"}) or {}
    code = pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()
    r = s.post(f"{BASE}/studio/auth/mfa/verify", json={"code": code}, headers={"X-Studio-CSRF": csrf})
    if r.status_code != 200:
        time.sleep(31)
        r = s.post(f"{BASE}/studio/auth/mfa/verify", json={"code": pyotp.TOTP("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP").now()}, headers={"X-Studio-CSRF": csrf})
    assert r.status_code == 200, r.text
    s.get(f"{BASE}/csrf")
    s.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": s.cookies.get("an_csrf") or ""})
    return s


class TestRazorpayKeysAbsent:
    # payments config
    def test_config_disabled(self):
        r = requests.get(f"{BASE}/payments/config")
        assert r.status_code == 200
        assert r.json() == {"razorpay_enabled": False, "mode": None, "hold_minutes": 30}

    # online order refused
    def test_online_order_rejected(self, ctx):
        s = ctx["s"]
        s.post(f"{BASE}/cart/items", json={"slug": ctx["slug"], "qty": 1})
        r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "razorpay", "save_address": False})
        assert r.status_code == 400
        assert "Online payment is not available right now" in r.json()["detail"]

    def test_unknown_method_rejected(self, ctx):
        r = ctx["s"].post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "bitcoin", "save_address": False})
        assert r.status_code == 400

    # COD still works
    def test_cod_order(self, ctx):
        s = ctx["s"]
        s.post(f"{BASE}/cart/items", json={"slug": ctx["slug"], "qty": 1})
        r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "cod", "save_address": False})
        assert r.status_code == 200, r.text
        o = r.json()["order"]
        ctx["made"].append(o["order_number"])
        assert o["status"] == "PLACED" and o["payment_method"] == "cod"
        assert "razorpay" not in r.json()
        g = s.get(f"{BASE}/orders/{o['order_number']}")
        assert g.status_code == 200 and g.json()["order"]["payment_method"] == "cod"

    # webhook signature
    def test_webhook_bad_and_missing_sig(self):
        r = requests.post(f"{BASE}/studio/webhooks/razorpay", data=b'{"event":"payment.captured"}', headers={"X-Razorpay-Signature": "bad"})
        assert r.status_code == 400
        r = requests.post(f"{BASE}/studio/webhooks/razorpay", data=b'{"event":"payment.captured"}')
        assert r.status_code == 400

    # verify endpoint
    def test_verify_unauth(self):
        r = requests.post(f"{BASE}/payments/razorpay/verify", json={"order_number": "AN000000"})
        assert r.status_code == 401

    def test_verify_missing_fields(self, ctx):
        r = ctx["s"].post(f"{BASE}/payments/razorpay/verify", json={"order_number": "AN000000"})
        assert r.status_code == 400 and r.json()["detail"] == "Missing payment details."

    def test_verify_full_fields_keys_absent(self, ctx):
        r = ctx["s"].post(f"{BASE}/payments/razorpay/verify", json={"order_number": "AN000000", "razorpay_order_id": "order_x",
                                                                    "razorpay_payment_id": "pay_x", "razorpay_signature": "x"})
        assert r.status_code == 400

    # pending order: retry fails gracefully, cancel releases
    def test_pending_order_retry_and_cancel(self, ctx):
        s = ctx["s"]
        src = mdb.orders.find_one({"order_number": ctx["made"][0]}, {"_id": 0})
        n = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + "9" + uuid.uuid4().hex[:5].upper()
        exp = (datetime.now(timezone.utc) + timedelta(minutes=20)).isoformat()
        mdb.orders.insert_one({**src, "id": str(uuid.uuid4()), "order_number": n, "status": "PENDING_PAYMENT",
                               "payment_method": "razorpay", "payment_status": "PENDING", "payment_expires_at": exp,
                               "razorpay_order_id": "order_fake123", "status_history": [{"status": "PENDING_PAYMENT", "at": exp}]})
        ctx["made"].append(n)
        # stock for inserted copy was never decremented; take it now so cancel restoring is net zero
        for line in src["items"]:
            mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        lst = s.get(f"{BASE}/orders").json()
        items = lst.get("orders") if isinstance(lst, dict) else lst
        assert any(o["order_number"] == n and o["status"] == "PENDING_PAYMENT" for o in items)
        retry = s.post(f"{BASE}/payments/razorpay/order", json={"order_number": n})
        before = mdb.products.find_one({"slug": src["items"][0]["slug"]})["stock"]
        r = s.post(f"{BASE}/payments/razorpay/cancel", json={"order_number": n})
        assert r.status_code == 200 and r.json()["order"]["status"] == "CANCELLED"
        after = mdb.products.find_one({"slug": src["items"][0]["slug"]})["stock"]
        assert after == before + src["items"][0]["qty"]
        r = s.post(f"{BASE}/payments/razorpay/cancel", json={"order_number": n})
        assert r.status_code == 409
        assert retry.status_code == 400, f"retry with keys absent returned {retry.status_code}: {retry.text[:120]}"

    # expiry on read
    def test_expired_pending_auto_cancels(self, ctx):
        s = ctx["s"]
        src = mdb.orders.find_one({"order_number": ctx["made"][0]}, {"_id": 0})
        n = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + "8" + uuid.uuid4().hex[:5].upper()
        mdb.orders.insert_one({**src, "id": str(uuid.uuid4()), "order_number": n, "status": "PENDING_PAYMENT",
                               "payment_method": "razorpay", "payment_status": "PENDING",
                               "payment_expires_at": "2000-01-01T00:00:00+00:00", "razorpay_order_id": "order_fake456"})
        ctx["made"].append(n)
        for line in src["items"]:
            mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        o = s.get(f"{BASE}/orders/{n}").json()["order"]
        assert o["status"] == "CANCELLED" and o["payment_status"] == "CANCELLED"

    # studio guards
    def test_studio_pending_guards(self, ctx):
        st = staff_login()
        src = mdb.orders.find_one({"order_number": ctx["made"][0]}, {"_id": 0})
        n = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + "7" + uuid.uuid4().hex[:5].upper()
        exp = (datetime.now(timezone.utc) + timedelta(minutes=20)).isoformat()
        mdb.orders.insert_one({**src, "id": str(uuid.uuid4()), "order_number": n, "status": "PENDING_PAYMENT",
                               "payment_method": "razorpay", "payment_status": "PENDING", "payment_expires_at": exp,
                               "razorpay_order_id": "order_fake789"})
        ctx["made"].append(n)
        for line in src["items"]:
            mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        d = st.get(f"{BASE}/studio/orders/{n}")
        assert d.status_code == 200 and d.json()["order"].get("razorpay_order_id") == "order_fake789"
        r = st.put(f"{BASE}/studio/orders/{n}/shipment", json={"carrier": "TEST"})
        assert r.status_code == 409
        r = st.put(f"{BASE}/admin/orders/{n}/status", json={"status": "SHIPPED"})
        assert r.status_code == 409, r.text
        r = st.put(f"{BASE}/admin/orders/{n}/status", json={"status": "CANCELLED"})
        assert r.status_code == 200, r.text
        o = mdb.orders.find_one({"order_number": n})
        assert o["status"] == "CANCELLED" and o["payment_status"] == "CANCELLED"
        # refund guard for unpaid online order
        r = st.post(f"{BASE}/studio/refunds", json={"order_number": n, "amount": 10, "description": "TEST refund guard"})
        assert r.status_code in (400, 403), r.text


class TestInvoiceAndRetryIter6:
    # retry with razorpay_order_id present + keys absent -> 400 friendly
    def test_retry_with_rzp_id_400(self, ctx):
        s = ctx["s"]
        if not ctx["made"]:
            s.post(f"{BASE}/cart/items", json={"slug": ctx["slug"], "qty": 1})
            r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "cod", "save_address": False})
            ctx["made"].append(r.json()["order"]["order_number"])
        src = mdb.orders.find_one({"order_number": ctx["made"][0]}, {"_id": 0})
        n = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + "6" + uuid.uuid4().hex[:5].upper()
        exp = (datetime.now(timezone.utc) + timedelta(minutes=20)).isoformat()
        mdb.orders.insert_one({**src, "id": str(uuid.uuid4()), "order_number": n, "status": "PENDING_PAYMENT",
                               "payment_method": "razorpay", "payment_status": "PENDING", "payment_expires_at": exp,
                               "razorpay_order_id": "order_fakeR6"})
        ctx["made"].append(n)
        ctx["pending6"] = n
        for line in src["items"]:
            mdb.products.update_one({"slug": line["slug"]}, {"$inc": {"stock": -line["qty"], "sales_count": line["qty"]}})
        r = s.post(f"{BASE}/payments/razorpay/order", json={"order_number": n})
        assert r.status_code == 400, r.text
        assert "Online payment is not available right now" in r.json()["detail"]

    # invoice: pending -> 409, cod -> 200
    def test_customer_invoice_rules(self, ctx):
        s = ctx["s"]
        r = s.get(f"{BASE}/orders/{ctx['pending6']}/invoice")
        assert r.status_code == 409, r.text
        assert "payment is received" in r.json()["detail"]
        r = s.get(f"{BASE}/orders/{ctx['made'][0]}/invoice")
        assert r.status_code == 200 and r.headers["content-type"].startswith("application/pdf")

    def test_customer_invoice_unpaid_cancelled_online_409(self, ctx):
        src = mdb.orders.find_one({"order_number": ctx["made"][0]}, {"_id": 0})
        n = "AN" + datetime.now(timezone.utc).strftime("%y%m%d") + "5" + uuid.uuid4().hex[:5].upper()
        mdb.orders.insert_one({**src, "id": str(uuid.uuid4()), "order_number": n, "status": "CANCELLED",
                               "payment_method": "razorpay", "payment_status": "CANCELLED"})
        ctx["made"].append(n)
        r = ctx["s"].get(f"{BASE}/orders/{n}/invoice")
        assert r.status_code == 409
        mdb.orders.update_one({"order_number": n}, {"$set": {"status": "PLACED", "payment_status": "PAID"}})
        r = ctx["s"].get(f"{BASE}/orders/{n}/invoice")
        assert r.status_code == 200
        # avoid stock restore on cleanup for this synthetic copy
        mdb.orders.update_one({"order_number": n}, {"$set": {"status": "CANCELLED"}})

    def test_admin_invoice_rules(self, ctx):
        st = staff_login()
        r = st.get(f"{BASE}/admin/orders/{ctx['pending6']}/invoice")
        assert r.status_code == 409, r.text
        r = st.get(f"{BASE}/admin/orders/{ctx['made'][0]}/invoice")
        assert r.status_code == 200, r.text
        # pending filter in studio orders list
        r = st.get(f"{BASE}/studio/orders", params={"status": "PENDING_PAYMENT"})
        assert r.status_code == 200, r.text
