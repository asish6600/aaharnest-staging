"""Razorpay Standard Checkout for customer orders. Server-authoritative: an order is only
marked paid after a verified HMAC signature (client callback) or a verified webhook."""
import os
import hmac
import hashlib
import logging
import asyncio
from datetime import datetime, timezone, timedelta

import httpx
from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, Request
from pydantic import BaseModel, Field

import loyalty
from db import db
from security import get_current_user, verify_csrf, rate_limit

logger = logging.getLogger("aaharnest.payments")
router = APIRouter(prefix="/api")

RZP_API = "https://api.razorpay.com/v1"
PENDING = "PENDING_PAYMENT"
HOLD_MINUTES = 30
REMIND_BEFORE = 10
MIN_PAISE = 100
DONE_PAY = ("PAID", "REFUNDED", "PARTIALLY_REFUNDED")


def now_iso():
    return datetime.now(timezone.utc).isoformat()


def keys():
    """(key_id, secret) only for test keys, unless live is explicitly allowed by the owner."""
    kid, sec = os.environ.get("RAZORPAY_KEY_ID"), os.environ.get("RAZORPAY_KEY_SECRET")
    if not kid or not sec:
        return None
    if not kid.startswith("rzp_test_") and os.environ.get("RAZORPAY_ALLOW_LIVE") != "true":
        return None
    return kid, sec


def to_paise(rupees) -> int:
    return int(round(float(rupees) * 100))


def sign_ok(order_id: str, payment_id: str, signature: str, secret: str) -> bool:
    expected = hmac.new(secret.encode(), f"{order_id}|{payment_id}".encode(), hashlib.sha256).hexdigest()
    return hmac.compare_digest(expected, signature or "")


def invoiceable(o: dict) -> bool:
    """A tax invoice exists for COD once placed, and for online orders only once paid."""
    if o.get("payment_method") == "razorpay":
        return o.get("payment_status") in DONE_PAY
    return o.get("status") != PENDING


async def ensure_indexes():
    await db.orders.create_index("razorpay_order_id", sparse=True)
    await db.orders.create_index([("status", 1), ("payment_expires_at", 1)])
    await db.webhook_events.create_index("at")


async def _rzp(method: str, path: str, json: dict | None = None) -> dict:
    """Call Razorpay; maps auth failures to 401 and every other failure to 500."""
    k = keys()
    if not k:
        raise HTTPException(status_code=400, detail="Online payment is not available right now. Please choose Cash on Delivery.")
    try:
        async with httpx.AsyncClient(timeout=20) as c:
            resp = await c.request(method, f"{RZP_API}{path}", auth=k, json=json)
    except httpx.HTTPError as e:
        logger.error("razorpay %s %s unreachable: %s", method, path, type(e).__name__)
        raise HTTPException(status_code=500, detail="Could not reach the payment gateway. Nothing was charged; please try again.")
    if resp.status_code == 401:
        logger.error("razorpay auth failed for %s %s", method, path)
        raise HTTPException(status_code=401, detail="The payment gateway rejected our credentials. Please choose Cash on Delivery or try later.")
    data = resp.json() if resp.content else {}
    if resp.status_code >= 400:
        logger.error("razorpay %s %s -> %s %s", method, path, resp.status_code, (data.get("error") or {}).get("code"))
        raise HTTPException(status_code=500, detail="The payment gateway could not process this request. Nothing was charged; please try again.")
    return data


async def create_gateway_order(order_number: str, amount_rupees) -> dict:
    paise = to_paise(amount_rupees)
    if paise < MIN_PAISE:
        raise HTTPException(status_code=400, detail="Online payment needs a total of at least ₹1. Please choose Cash on Delivery.")
    return await _rzp("POST", "/orders", {"amount": paise, "currency": "INR", "receipt": order_number[:40],
                                          "notes": {"order_number": order_number}})


def checkout_payload(order: dict, user: dict) -> dict:
    addr = order.get("address") or {}
    return {"key_id": keys()[0], "order_id": order["razorpay_order_id"], "amount": to_paise(order["grand_total"]),
            "currency": "INR", "order_number": order["order_number"], "name": "AaharNest",
            "description": f"Order {order['order_number']}", "expires_at": order.get("payment_expires_at"),
            "prefill": {"name": addr.get("full_name") or user.get("display_name") or "", "email": user.get("email") or "",
                        "contact": addr.get("mobile") or ""}}


def hold_until() -> str:
    return (datetime.now(timezone.utc) + timedelta(minutes=HOLD_MINUTES)).isoformat()


async def _log_attempt(order_number: str, kind: str, info: dict):
    ev = {"kind": kind, "at": now_iso(), **{k: str(v)[:200] for k, v in info.items() if v is not None}}
    await db.orders.update_one({"order_number": order_number},
                               {"$push": {"payment_attempts": {"$each": [ev], "$slice": -30}},
                                "$set": {"updated_at": now_iso(), **({"last_payment_error": ev} if kind == "failed" else {})}})


async def _restore_stock(order: dict):
    for line in order.get("items") or []:
        if line.get("custom_combo"):
            for m in line.get("members") or []:
                await db.products.update_one({"slug": m["slug"]}, {"$inc": {"stock": m["qty"] * line["qty"], "sales_count": -m["qty"] * line["qty"]}})
            continue
        inc = {"stock": line["qty"], "sales_count": -line["qty"]}
        if line.get("is_deal"):
            inc["deal_stock"] = line["qty"]
        await db.products.update_one({"slug": line["slug"]}, {"$inc": inc})


async def release_unpaid(order_number: str, reason: str, actor: str = "system") -> bool:
    """Cancel an unpaid online order once: give stock and coins back. No-op if already paid/cancelled."""
    ts = now_iso()
    o = await db.orders.find_one_and_update(
        {"order_number": order_number, "status": PENDING, "payment_status": {"$nin": list(DONE_PAY)}},
        {"$set": {"status": "CANCELLED", "payment_status": "CANCELLED", "cancel_reason": reason, "updated_at": ts},
         "$push": {"status_history": {"status": "CANCELLED", "at": ts, "note": reason}}},
        projection={"_id": 0})
    if not o:
        return False
    await _restore_stock(o)
    try:
        await loyalty.on_status(o, "CANCELLED", actor=actor)
    except Exception as e:
        logger.error("coins release failed for %s: %s", order_number, e)
    await db.donation_contributions.update_many({"order_number": order_number}, {"$set": {"status": "CANCELLED"}})
    logger.info("released unpaid order %s (%s)", order_number, reason)
    return True


async def mark_paid(order_number: str, rzp_order_id: str, payment_id: str, source: str, amount_paise: int | None = None) -> str:
    """Idempotent. Returns 'paid', 'late' (paid after auto-cancel → needs refund) or 'noop'."""
    ts = now_iso()
    base = {"order_number": order_number, "razorpay_order_id": rzp_order_id, "payment_status": {"$nin": list(DONE_PAY)}}
    paid = {"payment_status": "PAID", "razorpay_payment_id": payment_id, "paid_at": ts, "paid_via": source,
            "updated_at": ts, "last_payment_error": None}
    o = await db.orders.find_one_and_update(
        {**base, "status": PENDING},
        {"$set": {**paid, "status": "PLACED"}, "$unset": {"payment_expires_at": ""},
         "$push": {"status_history": {"status": "PLACED", "at": ts, "note": f"Payment received ({source})"}}},
        projection={"_id": 0}, return_document=True)
    if o:
        await _log_attempt(order_number, "paid", {"payment_id": payment_id, "source": source, "amount": amount_paise})
        try:
            await loyalty.record_pending(o)
        except Exception as e:
            logger.warning("coins pending failed for %s: %s", order_number, e)
        user = await db.users.find_one({"id": o["user_id"]}, {"_id": 0, "email": 1, "display_name": 1}) or {}
        from routes import _dispatch_invoice
        asyncio.create_task(_dispatch_invoice(dict(o), user))
        return "paid"
    o = await db.orders.find_one_and_update(
        {**base, "status": "CANCELLED"},
        {"$set": {**paid, "needs_refund": True}}, projection={"_id": 0})
    if o:
        await _log_attempt(order_number, "paid_after_cancel", {"payment_id": payment_id, "source": source})
        logger.warning("payment %s arrived after %s was cancelled — refund required", payment_id, order_number)
        return "late"
    o = await db.orders.find_one_and_update(  # paid online after switching to COD: no cash to collect
        {**base, "switched_to_cod_at": {"$exists": True}, "payment_method": "cod"},
        {"$set": {**paid, "payment_method": "razorpay"},
         "$push": {"status_history": {"status": "PAYMENT_RECEIVED", "at": ts, "note": "Paid online after switching to COD — do not collect cash"}}},
        projection={"_id": 0})
    if o:
        await _log_attempt(order_number, "paid_after_cod_switch", {"payment_id": payment_id, "source": source})
        return "paid"
    return "noop"


async def _gateway_check(payment_id: str, order: dict) -> None:
    """Best-effort confirmation of amount/order; captures an authorized payment. Signature is the source of trust."""
    try:
        p = await _rzp("GET", f"/payments/{payment_id}")
    except HTTPException:
        return
    if p.get("order_id") != order["razorpay_order_id"] or int(p.get("amount") or 0) != to_paise(order["grand_total"]):
        raise HTTPException(status_code=400, detail="Payment details do not match this order. You have not been charged twice; please contact support.")
    if p.get("status") == "authorized":
        try:
            await _rzp("POST", f"/payments/{payment_id}/capture", {"amount": p["amount"], "currency": "INR"})
        except HTTPException:
            logger.warning("capture failed for %s; webhook/auto-capture will settle it", payment_id)


async def _gateway_paid(rzp_order_id: str | None) -> dict | None:
    """A captured/authorized payment on this Razorpay order, if any (None when unknown/unreachable)."""
    if not rzp_order_id or not keys():
        return None
    try:
        pays = await _rzp("GET", f"/orders/{rzp_order_id}/payments")
    except HTTPException:
        return None
    return next((p for p in pays.get("items") or [] if p.get("status") in ("captured", "authorized")), None)


async def send_reminders() -> int:
    """One 'complete your payment' email per unpaid order once it is within 10 minutes of expiry."""
    now = datetime.now(timezone.utc)
    q = {"status": PENDING, "payment_reminder_at": {"$exists": False},
         "payment_expires_at": {"$gt": now.isoformat(), "$lte": (now + timedelta(minutes=REMIND_BEFORE)).isoformat()}}
    n = 0
    async for o in db.orders.find(q, {"_id": 0}).limit(200):
        if await _gateway_paid(o.get("razorpay_order_id")):
            continue  # paid meanwhile; the expiry sweep/webhook settles it
        claimed = await db.orders.update_one({"order_number": o["order_number"], "payment_reminder_at": {"$exists": False}},
                                             {"$set": {"payment_reminder_at": now_iso()}})
        if not claimed.modified_count:
            continue
        user = await db.users.find_one({"id": o["user_id"]}, {"_id": 0, "email": 1})
        if not (user or {}).get("email"):
            continue
        try:
            from emailer import payment_reminder_email_html, send_email
            from growth import site_url
            subject, html = payment_reminder_email_html(o, base=await site_url())
            await send_email(to=user["email"], subject=subject, html=html)
            await _log_attempt(o["order_number"], "reminder_sent", {})
            n += 1
        except Exception as e:
            logger.warning("payment reminder failed for %s: %s", o["order_number"], type(e).__name__)
            await _log_attempt(o["order_number"], "reminder_failed", {"reason": type(e).__name__})
    return n


async def _payments_job():
    await send_reminders()
    await expire_stale()


def _cod_allowed(pin: str, cfg: dict | None) -> bool:
    return not any(str(pin or "").startswith(b) for b in (cfg or {}).get("blocked_prefixes", []))


async def expire_stale(user_id: str | None = None) -> int:
    """Auto-cancel online orders unpaid past the hold. Checks the gateway first so a late success is never lost."""
    q = {"status": PENDING, "payment_expires_at": {"$lt": now_iso()}}
    if user_id:
        q["user_id"] = user_id
    n = 0
    async for o in db.orders.find(q, {"_id": 0, "order_number": 1, "razorpay_order_id": 1}).limit(200):
        if o.get("razorpay_order_id") and keys():
            try:
                pays = await _rzp("GET", f"/orders/{o['razorpay_order_id']}/payments")
            except HTTPException:
                continue  # gateway unreachable: try again next sweep rather than cancel blind
            ok = next((p for p in pays.get("items") or [] if p.get("status") in ("captured", "authorized")), None)
            if ok:
                await mark_paid(o["order_number"], o["razorpay_order_id"], ok["id"], "reconcile", ok.get("amount"))
                continue
        if await release_unpaid(o["order_number"], f"Payment not completed within {HOLD_MINUTES} minutes"):
            n += 1
    return n


async def handle_payment_event(ev: dict) -> bool:
    """Webhook payment.captured / order.paid / payment.failed. Returns True if it applied to an order."""
    pay = ((ev.get("payload") or {}).get("payment") or {}).get("entity") or {}
    rzp_order_id = pay.get("order_id")
    if not rzp_order_id:
        return False
    o = await db.orders.find_one({"razorpay_order_id": rzp_order_id}, {"_id": 0, "order_number": 1, "grand_total": 1})
    if not o:
        return False
    if ev.get("event") == "payment.failed":
        err = pay.get("error_description") or pay.get("error_code")
        await _log_attempt(o["order_number"], "failed", {"payment_id": pay.get("id"), "source": "webhook", "reason": err})
        return True
    if int(pay.get("amount") or 0) != to_paise(o["grand_total"]):
        logger.error("webhook amount mismatch for %s", o["order_number"])
        await _log_attempt(o["order_number"], "amount_mismatch", {"payment_id": pay.get("id"), "amount": pay.get("amount")})
        return True
    await mark_paid(o["order_number"], rzp_order_id, pay["id"], "webhook", pay.get("amount"))
    return True


async def _owned(order_number: str, user: dict) -> dict:
    o = await db.orders.find_one({"order_number": order_number, "user_id": user["id"]}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    return o


# ---------------- customer endpoints ----------------
@router.get("/payments/config")
async def payments_config():
    k = keys()
    return {"razorpay_enabled": bool(k), "mode": ("test" if k and k[0].startswith("rzp_test_") else "live") if k else None,
            "hold_minutes": HOLD_MINUTES}


class OrderRef(BaseModel):
    order_number: str = Field(min_length=4, max_length=40)


@router.post("/payments/razorpay/order")
async def retry_gateway_order(body: OrderRef, request: Request, user=Depends(get_current_user)):
    """Re-open payment for an unpaid online order (retry after cancel/failure)."""
    verify_csrf(request)
    rate_limit(f"rzp-order:{user['id']}", 20, 600)
    await expire_stale(user["id"])
    o = await _owned(body.order_number, user)
    if o.get("payment_status") in DONE_PAY:
        raise HTTPException(status_code=409, detail="This order is already paid.")
    if o.get("status") != PENDING:
        raise HTTPException(status_code=409, detail="This order can no longer be paid online. Please place a new order.")
    if not keys():
        raise HTTPException(status_code=400, detail="Online payment is not available right now. Please try again later or contact support.")
    if not o.get("razorpay_order_id"):
        g = await create_gateway_order(o["order_number"], o["grand_total"])
        await db.orders.update_one({"order_number": o["order_number"]}, {"$set": {"razorpay_order_id": g["id"]}})
        o["razorpay_order_id"] = g["id"]
    await _log_attempt(o["order_number"], "opened", {})
    return {"razorpay": checkout_payload(o, user)}


class VerifyIn(BaseModel):
    order_number: str | None = None
    razorpay_order_id: str | None = None
    razorpay_payment_id: str | None = None
    razorpay_signature: str | None = None


@router.post("/payments/razorpay/verify")
async def verify_payment(body: VerifyIn, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    rate_limit(f"rzp-verify:{user['id']}", 30, 600)
    if not all([body.order_number, body.razorpay_order_id, body.razorpay_payment_id, body.razorpay_signature]):
        raise HTTPException(status_code=400, detail="Missing payment details.")
    k = keys()
    if not k:
        raise HTTPException(status_code=400, detail="Online payment is not available right now.")
    o = await _owned(body.order_number, user)
    if o.get("razorpay_order_id") != body.razorpay_order_id or not sign_ok(body.razorpay_order_id, body.razorpay_payment_id, body.razorpay_signature, k[1]):
        await _log_attempt(o["order_number"], "bad_signature", {"payment_id": body.razorpay_payment_id})
        logger.warning("payment signature mismatch on %s", o["order_number"])
        raise HTTPException(status_code=400, detail="We could not verify this payment, so the order is not marked paid. If money was debited it will be reconciled automatically.")
    if o.get("payment_status") in DONE_PAY:
        return {"status": "already_paid", "order": await _owned(o["order_number"], user)}
    await _gateway_check(body.razorpay_payment_id, o)
    result = await mark_paid(o["order_number"], body.razorpay_order_id, body.razorpay_payment_id, "checkout")
    return {"status": result, "order": await _owned(o["order_number"], user)}


class FailIn(BaseModel):
    order_number: str = Field(min_length=4, max_length=40)
    reason: str | None = Field(default=None, max_length=300)
    code: str | None = Field(default=None, max_length=80)
    payment_id: str | None = Field(default=None, max_length=80)
    dismissed: bool = False


@router.post("/payments/razorpay/failed")
async def report_failure(body: FailIn, request: Request, user=Depends(get_current_user)):
    """Client-side failure/dismiss signal — informational only, never changes payment state."""
    verify_csrf(request)
    rate_limit(f"rzp-fail:{user['id']}", 30, 600)
    o = await _owned(body.order_number, user)
    await _log_attempt(o["order_number"], "dismissed" if body.dismissed else "failed",
                       {"reason": body.reason, "code": body.code, "payment_id": body.payment_id, "source": "client"})
    return {"ok": True}


@router.post("/payments/switch-to-cod")
async def switch_to_cod(body: OrderRef, request: Request, user=Depends(get_current_user)):
    """Unpaid online order -> Cash on Delivery at the same total. Items are already held, so
    stock is guaranteed; we re-check COD availability and that no payment went through."""
    verify_csrf(request)
    rate_limit(f"rzp-cod:{user['id']}", 10, 600)
    await expire_stale(user["id"])
    o = await _owned(body.order_number, user)
    if o.get("payment_status") in DONE_PAY:
        raise HTTPException(status_code=409, detail="This order is already paid online.")
    if o.get("status") != PENDING:
        raise HTTPException(status_code=409, detail="This order can no longer be switched. Please place a new order.")
    if not _cod_allowed((o.get("address") or {}).get("pincode"), await db.app_config.find_one({"key": "serviceability"}, {"_id": 0})):
        raise HTTPException(status_code=400, detail="Cash on Delivery isn't available for this PIN code. Please pay online.")
    paid = await _gateway_paid(o.get("razorpay_order_id"))
    if paid:
        await mark_paid(o["order_number"], o["razorpay_order_id"], paid["id"], "reconcile", paid.get("amount"))
        return {"status": "already_paid", "order": await _owned(o["order_number"], user)}
    ts = now_iso()
    done = await db.orders.find_one_and_update(
        {"order_number": o["order_number"], "status": PENDING, "payment_status": {"$nin": list(DONE_PAY)}},
        {"$set": {"status": "PLACED", "payment_method": "cod", "payment_status": "PENDING", "switched_to_cod_at": ts, "updated_at": ts},
         "$unset": {"payment_expires_at": ""},
         "$push": {"status_history": {"status": "PLACED", "at": ts, "note": "Switched to Cash on Delivery by customer"}}},
        projection={"_id": 0}, return_document=True)
    if not done:
        raise HTTPException(status_code=409, detail="This order changed just now. Please refresh.")
    await _log_attempt(o["order_number"], "switched_to_cod", {})
    try:
        await loyalty.record_pending(done)
    except Exception as e:
        logger.warning("coins pending failed for %s: %s", o["order_number"], e)
    from routes import _dispatch_invoice
    asyncio.create_task(_dispatch_invoice(dict(done), user))
    return {"status": "switched", "order": await _owned(o["order_number"], user)}


@router.post("/payments/razorpay/cancel")
async def cancel_unpaid(body: OrderRef, request: Request, user=Depends(get_current_user)):
    verify_csrf(request)
    o = await _owned(body.order_number, user)
    if o.get("status") != PENDING:
        raise HTTPException(status_code=409, detail="Only an unpaid online order can be cancelled here.")
    await release_unpaid(o["order_number"], "Cancelled by customer before payment", actor=user.get("email") or "customer")
    return {"order": await _owned(o["order_number"], user)}


@router.post("/cron/payments-expire", status_code=202)
async def cron_expire(request: Request, bg: BackgroundTasks):
    from seo_growth import _cron_common, _safe
    if await _cron_common(request, "payments-expire"):
        bg.add_task(_safe, _payments_job(), "payments-expire")
    return {"accepted": True}
