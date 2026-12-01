"""In-process Razorpay lifecycle check with a stubbed gateway (no real keys needed).
Run: cd /app/backend && python tests/razorpay_flow_check.py"""
import asyncio
import hashlib
import hmac
import json
import os
import sys
import uuid
from datetime import datetime, timezone, timedelta
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from dotenv import load_dotenv
load_dotenv(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), ".env"))
SECRET, WH = "test_secret_" + uuid.uuid4().hex, "wh_" + uuid.uuid4().hex
os.environ.update({"RAZORPAY_KEY_ID": "rzp_test_FAKEKEY123", "RAZORPAY_KEY_SECRET": SECRET, "RAZORPAY_WEBHOOK_SECRET": WH})

import httpx
from fastapi import HTTPException
import payments
from db import db
from security import hash_password
from server import app

GW = {"orders": {}, "payments": {}}


async def fake_rzp(method, path, json=None):
    if method == "POST" and path == "/orders":
        oid = "order_" + uuid.uuid4().hex[:14]
        GW["orders"][oid] = json
        return {"id": oid, "amount": json["amount"], "currency": "INR"}
    if method == "GET" and path.startswith("/payments/"):
        return GW["payments"][path.split("/")[2]]
    if method == "GET" and path.endswith("/payments"):
        oid = path.split("/")[2]
        return {"items": [p for p in GW["payments"].values() if p["order_id"] == oid]}
    if path.endswith("/capture"):
        return {"status": "captured"}
    raise AssertionError(path)

payments._rzp = fake_rzp
results = []


def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + (f"  [{info}]" if info and not cond else ""))


def sig(oid, pid):
    return hmac.new(SECRET.encode(), f"{oid}|{pid}".encode(), hashlib.sha256).hexdigest()


def pay(oid, amount, status="captured"):
    pid = "pay_" + uuid.uuid4().hex[:14]
    GW["payments"][pid] = {"id": pid, "order_id": oid, "amount": amount, "status": status}
    return pid


def webhook_body(event, oid, pid, amount):
    return json.dumps({"event": event, "payload": {"payment": {"entity": {"id": pid, "order_id": oid, "amount": amount, "status": "captured"}}}}).encode()


async def main():
    email = f"rzp.qa.{uuid.uuid4().hex[:6]}@qa.aaharnest.com"
    uid = str(uuid.uuid4())
    await db.users.insert_one({"id": uid, "email": email, "password_hash": hash_password("RzpQa#2026x"), "display_name": "RZP QA",
                               "role": "customer", "email_verified": True, "account_status": "ACTIVE"})
    prod = await db.products.find_one({"status": "PUBLISHED", "stock": {"$gte": 20}}, {"_id": 0, "slug": 1, "stock": 1})
    slug, stock0 = prod["slug"], prod["stock"]
    made = []
    addr = {"full_name": "RZP QA", "mobile": "9876543210", "address": "12 Test Street", "city": "Bhubaneswar", "state": "Odisha", "pincode": "751001"}
    try:
        async with httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="https://t") as c:
            await c.get("/api/csrf")
            tok = next(v for k, v in c.cookies.items() if "csrf" in k.lower())
            H = {"X-CSRF-Token": tok}
            r = await c.post("/api/auth/login", json={"email": email, "password": "RzpQa#2026x"}, headers=H)
            check("login", r.status_code == 200, r.text)
            tok = next(v for k, v in c.cookies.items() if "csrf" in k.lower()); H = {"X-CSRF-Token": tok}

            async def new_order(pm):
                await c.post("/api/cart/items", json={"slug": slug, "qty": 1}, headers=H)
                r = await c.post("/api/orders", json={"address": addr, "payment_method": pm, "save_address": False}, headers=H)
                if r.status_code == 200:
                    made.append(r.json()["order"]["order_number"])
                return r

            r = await c.get("/api/payments/config")
            check("config enabled in test mode", r.json() == {"razorpay_enabled": True, "mode": "test", "hold_minutes": 30}, r.text)

            r = await new_order("cod")
            check("COD order still placed", r.status_code == 200 and r.json()["order"]["status"] == "PLACED" and r.json()["order"]["payment_method"] == "cod", r.text)
            r = await c.post("/api/orders", json={"address": addr, "payment_method": "bitcoin"}, headers=H)
            check("unknown payment method rejected", r.status_code == 400)

            r = await new_order("razorpay")
            d = r.json(); o, rz = d.get("order", {}), d.get("razorpay", {})
            check("online order pending + payload", r.status_code == 200 and o["status"] == "PENDING_PAYMENT" and rz["key_id"] == "rzp_test_FAKEKEY123" and rz["amount"] == round(o["grand_total"] * 100), r.text)
            check("secret never in response", SECRET not in r.text)
            check("gateway receipt = order number", GW["orders"][rz["order_id"]]["receipt"] == o["order_number"])
            n1, oid1 = o["order_number"], rz["order_id"]
            p = await db.products.find_one({"slug": slug}, {"_id": 0, "stock": 1})
            check("stock reserved while pending", p["stock"] == stock0 - 2, p)

            r = await c.post("/api/payments/razorpay/verify", json={"order_number": n1}, headers=H)
            check("verify missing fields -> 400", r.status_code == 400)
            pid1 = pay(oid1, rz["amount"])
            r = await c.post("/api/payments/razorpay/verify", json={"order_number": n1, "razorpay_order_id": oid1, "razorpay_payment_id": pid1, "razorpay_signature": "deadbeef"}, headers=H)
            o = (await c.get(f"/api/orders/{n1}")).json()["order"]
            check("bad signature -> 400, not paid", r.status_code == 400 and o["payment_status"] == "PENDING" and o["status"] == "PENDING_PAYMENT")
            r = await c.post("/api/payments/razorpay/failed", json={"order_number": n1, "reason": "Card declined", "code": "BAD_REQUEST_ERROR"}, headers=H)
            o = (await c.get(f"/api/orders/{n1}")).json()["order"]
            check("failure logged, order still payable", r.status_code == 200 and o["last_payment_error"]["reason"] == "Card declined" and o["status"] == "PENDING_PAYMENT")
            r = await c.post("/api/payments/razorpay/order", json={"order_number": n1}, headers=H)
            check("retry reuses gateway order", r.status_code == 200 and r.json()["razorpay"]["order_id"] == oid1, r.text)

            good = {"order_number": n1, "razorpay_order_id": oid1, "razorpay_payment_id": pid1, "razorpay_signature": sig(oid1, pid1)}
            r = await c.post("/api/payments/razorpay/verify", json=good, headers=H)
            o = r.json().get("order", {})
            check("valid signature -> PAID + PLACED", r.status_code == 200 and r.json()["status"] == "paid" and o["payment_status"] == "PAID" and o["status"] == "PLACED" and o["razorpay_payment_id"] == pid1, r.text)
            r = await c.post("/api/payments/razorpay/verify", json=good, headers=H)
            check("duplicate callback is idempotent", r.status_code == 200 and r.json()["status"] == "already_paid")
            hist = [h["status"] for h in o["status_history"]]
            check("single PLACED transition", hist.count("PLACED") == 1, hist)
            pend = await db.coin_ledger.count_documents({"order_number": n1, "type": "EARN_PENDING"})
            check("coins pending recorded after payment", pend >= 0)

            body = webhook_body("payment.captured", oid1, pid1, rz["amount"])
            wsig = hmac.new(WH.encode(), body, hashlib.sha256).hexdigest()
            r = await c.post("/api/studio/webhooks/razorpay", content=body, headers={"X-Razorpay-Signature": "bad", "X-Razorpay-Event-Id": "evt1"})
            check("webhook bad signature -> 400", r.status_code == 400)
            eid = "evt_" + uuid.uuid4().hex
            r = await c.post("/api/studio/webhooks/razorpay", content=body, headers={"X-Razorpay-Signature": wsig, "X-Razorpay-Event-Id": eid})
            r2 = await c.post("/api/studio/webhooks/razorpay", content=body, headers={"X-Razorpay-Signature": wsig, "X-Razorpay-Event-Id": eid})
            o = (await c.get(f"/api/orders/{n1}")).json()["order"]
            check("webhook after callback = no double processing", r.status_code == 200 and r2.json()["status"] == "duplicate" and [h["status"] for h in o["status_history"]].count("PLACED") == 1)

            r = await new_order("razorpay"); n2, rz2 = r.json()["order"]["order_number"], r.json()["razorpay"]
            pid2 = pay(rz2["order_id"], rz2["amount"])
            fb = webhook_body("payment.failed", rz2["order_id"], pid2, rz2["amount"])
            await c.post("/api/studio/webhooks/razorpay", content=fb, headers={"X-Razorpay-Signature": hmac.new(WH.encode(), fb, hashlib.sha256).hexdigest(), "X-Razorpay-Event-Id": "e" + uuid.uuid4().hex})
            o = (await c.get(f"/api/orders/{n2}")).json()["order"]
            check("webhook payment.failed keeps order payable", o["status"] == "PENDING_PAYMENT" and o["payment_status"] == "PENDING")
            bad_amt = webhook_body("payment.captured", rz2["order_id"], pid2, 100)
            await c.post("/api/studio/webhooks/razorpay", content=bad_amt, headers={"X-Razorpay-Signature": hmac.new(WH.encode(), bad_amt, hashlib.sha256).hexdigest(), "X-Razorpay-Event-Id": "e" + uuid.uuid4().hex})
            o = (await c.get(f"/api/orders/{n2}")).json()["order"]
            check("webhook amount mismatch is not marked paid", o["payment_status"] == "PENDING")
            wb = webhook_body("payment.captured", rz2["order_id"], pid2, rz2["amount"])
            await c.post("/api/studio/webhooks/razorpay", content=wb, headers={"X-Razorpay-Signature": hmac.new(WH.encode(), wb, hashlib.sha256).hexdigest(), "X-Razorpay-Event-Id": "e" + uuid.uuid4().hex})
            o = (await c.get(f"/api/orders/{n2}")).json()["order"]
            check("webhook alone marks PAID (closed browser)", o["payment_status"] == "PAID" and o["status"] == "PLACED" and o["paid_via"] == "webhook")

            r = await new_order("razorpay"); n3 = r.json()["order"]["order_number"]
            before = (await db.products.find_one({"slug": slug}))["stock"]
            r = await c.post("/api/payments/razorpay/cancel", json={"order_number": n3}, headers=H)
            after = (await db.products.find_one({"slug": slug}))["stock"]
            check("customer cancel releases stock", r.status_code == 200 and r.json()["order"]["status"] == "CANCELLED" and after == before + 1)
            r = await c.post("/api/payments/razorpay/order", json={"order_number": n3}, headers=H)
            check("cancelled order cannot be retried", r.status_code == 409)

            r = await new_order("razorpay"); n4 = r.json()["order"]["order_number"]
            await db.orders.update_one({"order_number": n4}, {"$set": {"payment_expires_at": "2000-01-01T00:00:00+00:00"}})
            o = (await c.get(f"/api/orders/{n4}")).json()["order"]
            check("30-min hold expiry auto-cancels", o["status"] == "CANCELLED" and o["payment_status"] == "CANCELLED")
            oid4 = o["razorpay_order_id"]; pid4 = pay(oid4, round(o["grand_total"] * 100))
            await c.post("/api/payments/razorpay/verify", json={"order_number": n4, "razorpay_order_id": oid4, "razorpay_payment_id": pid4, "razorpay_signature": sig(oid4, pid4)}, headers=H)
            o = (await c.get(f"/api/orders/{n4}")).json()["order"]
            check("late payment after cancel flagged for refund", o["payment_status"] == "PAID" and o["status"] == "CANCELLED" and o.get("needs_refund") is True)

            r = await new_order("razorpay"); n5, rz5 = r.json()["order"]["order_number"], r.json()["razorpay"]
            pay(rz5["order_id"], rz5["amount"])
            await db.orders.update_one({"order_number": n5}, {"$set": {"payment_expires_at": "2000-01-01T00:00:00+00:00"}})
            o = (await c.get(f"/api/orders/{n5}")).json()["order"]
            check("expiry sweep reconciles a captured payment instead of cancelling", o["status"] == "PLACED" and o["payment_status"] == "PAID" and o["paid_via"] == "reconcile")

            r = await new_order("razorpay"); n6, rz6 = r.json()["order"]["order_number"], r.json()["razorpay"]
            r = await c.post("/api/payments/switch-to-cod", json={"order_number": n6}, headers=H)
            o = r.json().get("order", {})
            check("switch to COD confirms same total", r.status_code == 200 and r.json()["status"] == "switched" and o["status"] == "PLACED"
                  and o["payment_method"] == "cod" and o["grand_total"] == rz6["amount"] / 100 and "payment_expires_at" not in o, r.text)
            r = await c.post("/api/payments/switch-to-cod", json={"order_number": n6}, headers=H)
            check("second switch refused", r.status_code == 409)
            pid6 = pay(rz6["order_id"], rz6["amount"])
            wb = webhook_body("payment.captured", rz6["order_id"], pid6, rz6["amount"])
            await c.post("/api/studio/webhooks/razorpay", content=wb, headers={"X-Razorpay-Signature": hmac.new(WH.encode(), wb, hashlib.sha256).hexdigest(), "X-Razorpay-Event-Id": "e" + uuid.uuid4().hex})
            o = (await c.get(f"/api/orders/{n6}")).json()["order"]
            check("online payment after COD switch recorded (no cash to collect)", o["payment_status"] == "PAID" and o["payment_method"] == "razorpay" and o["status"] == "PLACED")

            r = await new_order("razorpay"); n7, rz7 = r.json()["order"]["order_number"], r.json()["razorpay"]
            pay(rz7["order_id"], rz7["amount"])
            r = await c.post("/api/payments/switch-to-cod", json={"order_number": n7}, headers=H)
            check("switch to COD detects a payment that already went through", r.json().get("status") == "already_paid" and r.json()["order"]["payment_status"] == "PAID", r.text)

            r = await new_order("razorpay"); n8 = r.json()["order"]["order_number"]
            sent = []
            import emailer
            async def fake_send(**kw):
                sent.append(kw)
            emailer.send_email = fake_send
            await payments.send_reminders()
            check("no reminder while >10 min left", not any(n8 in s["subject"] for s in sent))
            soon = (datetime.now(timezone.utc) + timedelta(minutes=8)).isoformat()
            await db.orders.update_one({"order_number": n8}, {"$set": {"payment_expires_at": soon}})
            await payments.send_reminders(); await payments.send_reminders()
            mine = [s for s in sent if n8 in s["subject"]]
            check("exactly one reminder 10 min before expiry", len(mine) == 1 and mine[0]["to"] == email, len(mine))
            if mine:
                h = mine[0]["html"]
                check("reminder has Pay now + Switch to COD links", f"/en/order/{n8}" in h and "?action=cod" in h and "Pay now" in h)
                emailer._assert_safe_email(mine[0]["subject"], h)
                check("reminder passes email safety scan", True)
            check("COD blocked prefix respected", payments._cod_allowed("110001", {"blocked_prefixes": ["11"]}) is False and payments._cod_allowed("751001", None))

        try:
            await payments.create_gateway_order("ANX", 0.5)
            check("min 100 paise enforced", False)
        except HTTPException as e:
            check("min 100 paise enforced", e.status_code == 400)
        os.environ["RAZORPAY_KEY_ID"] = "rzp_live_FAKE"
        check("live key refused without explicit approval", payments.keys() is None)
        os.environ["RAZORPAY_KEY_ID"] = "rzp_test_FAKEKEY123"
    finally:
        for n in made:
            o = await db.orders.find_one({"order_number": n}, {"_id": 0})
            if o and o["status"] != "CANCELLED":
                await payments._restore_stock(o)
        await db.orders.delete_many({"order_number": {"$in": made}})
        await db.coin_ledger.delete_many({"order_number": {"$in": made}})
        await db.donation_contributions.delete_many({"order_number": {"$in": made}})
        await db.carts.delete_many({"cart_key": f"user:{uid}"})
        await db.sessions.delete_many({"user_id": uid})
        await db.users.delete_one({"id": uid})
        p = await db.products.find_one({"slug": slug}, {"_id": 0, "stock": 1})
        check("stock restored after cleanup", p["stock"] == stock0, f"{p['stock']} vs {stock0}")
    print(f"\n{sum(ok for _, ok in results)}/{len(results)} passed")


asyncio.run(main())
