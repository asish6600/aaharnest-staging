"""Admin Studio operations API (/api/studio/*): dashboard, orders, refunds, support
tickets, AI chat review, grievances, compliance documents, content, categories.

Every handler depends on require_perm(...) — authorisation is enforced here, never
only in the React UI."""
import asyncio
import csv
import io
import os
import re
import hmac
import uuid
import hashlib
import logging
from datetime import timedelta

import httpx
from fastapi import APIRouter, Depends, HTTPException, Request, UploadFile, File, Form
from fastapi.responses import Response
from pydantic import BaseModel, Field

import storage
from db import db
from catalog_logic import now_utc, present_product, low_stock, available_stock
from studio_security import require_perm, has, audit, step_up, now, now_iso, _aware, diff

logger = logging.getLogger("aaharnest.studio_ops")
router = APIRouter(prefix="/api/studio")


def _rx(q: str):
    return {"$regex": re.escape(q.strip()), "$options": "i"}


def _page(page: int, size: int) -> tuple[int, int]:
    size = max(5, min(int(size or 20), 100))
    return (max(int(page or 1), 1) - 1) * size, size


# ============================= DASHBOARD =============================
@router.get("/dashboard")
async def dashboard(staff=Depends(require_perm("dashboard.view"))):
    out: dict = {"generated_at": now_iso(), "sections": []}
    t = now_utc()
    if has(staff, "orders.view") or has(staff, "finance.view"):
        out["orders"] = {
            "total": await db.orders.count_documents({}),
            "awaiting_fulfilment": await db.orders.count_documents({"status": {"$in": ["PLACED", "CONFIRMED", "PROCESSING", "PACKED"]}}),
            "shipped": await db.orders.count_documents({"status": {"$in": ["SHIPPED", "OUT_FOR_DELIVERY"]}}),
            "delivered": await db.orders.count_documents({"status": "DELIVERED"}),
            "cancelled": await db.orders.count_documents({"status": "CANCELLED"}),
        }
        recent = await db.orders.find({}, {"_id": 0, "order_number": 1, "status": 1, "grand_total": 1, "created_at": 1,
                                            "payment_method": 1}).sort("created_at", -1).limit(6).to_list(6)
        if not has(staff, "finance.view"):
            for r in recent:
                r.pop("grand_total", None)
        out["recent_orders"] = recent
    if has(staff, "finance.view"):
        days = {}
        start = (t - timedelta(days=13)).date()
        total = today = week = 0
        async for o in db.orders.find({"status": {"$nin": ["CANCELLED"]}}, {"_id": 0, "grand_total": 1, "created_at": 1}):
            amt = int(o.get("grand_total") or 0)
            total += amt
            d = _aware(o["created_at"]).date()
            if d == t.date():
                today += amt
            if d >= (t - timedelta(days=6)).date():
                week += amt
            if d >= start:
                days[d.isoformat()] = days.get(d.isoformat(), 0) + amt
        refunded = 0
        async for r in db.refunds.find({"status": "COMPLETED"}, {"_id": 0, "amount": 1}):
            refunded += int(r.get("amount") or 0)
        out["revenue"] = {"gross_total": total, "today": today, "last_7_days": week, "refunded_total": refunded,
                          "daily": [{"day": (start + timedelta(days=i)).isoformat(),
                                     "amount": days.get((start + timedelta(days=i)).isoformat(), 0)} for i in range(14)],
                          "note": "Gross order value excluding cancelled orders. COD orders count before cash is collected."}
    if has(staff, "refunds.view"):
        out["refunds"] = {"pending": await db.refunds.count_documents({"status": {"$in": ["REQUESTED", "VERIFIED", "APPROVED", "PROCESSING"]}}),
                          "awaiting_approval": await db.refunds.count_documents({"status": "VERIFIED"})}
    if has(staff, "support.manage"):
        out["tickets"] = {"open": await db.support_tickets.count_documents({"status": {"$in": ["OPEN", "IN_PROGRESS"]}}),
                          "high_priority": await db.support_tickets.count_documents({"status": {"$in": ["OPEN", "IN_PROGRESS"]}, "priority": {"$in": ["HIGH", "URGENT"]}})}
    if has(staff, "grievances.manage"):
        out["grievances"] = {"unresolved": await db.grievances.count_documents({"status": {"$nin": ["RESOLVED", "CLOSED"]}})}
    if has(staff, "products.manage") or has(staff, "inventory.manage") or has(staff, "deals.manage"):
        prods = await db.products.find({}, {"_id": 0}).to_list(2000)
        lows = [p for p in prods if low_stock(p) and not (p.get("out_of_stock") or int(p.get("stock") or 0) <= 0)]
        outs = [p for p in prods if p.get("out_of_stock") or int(p.get("stock") or 0) <= 0]
        slim = lambda p: {"slug": p["slug"], "name": p.get("name"), "stock": int(p.get("stock") or 0), "image": p.get("image"), "sku": p.get("sku")}
        out["inventory"] = {"products": len(prods), "published": sum(1 for p in prods if p.get("status") == "PUBLISHED"),
                            "low_stock": len(lows), "out_of_stock": len(outs),
                            "low_stock_items": [slim(p) for p in lows[:6]], "out_of_stock_items": [slim(p) for p in outs[:6]]}
        recent = sorted(prods, key=lambda p: str(p.get("created_at") or ""), reverse=True)[:5]
        out["recent_products"] = [{**slim(p), "created_at": p.get("created_at"), "status": p.get("status")} for p in recent]
        deals = [present_product(p, t) for p in prods if p.get("is_todays_deal") and p.get("deal_visible")]
        out["deals"] = [{"slug": d["slug"], "name": d.get("name"), "deal_price": d.get("deal_price"),
                         "price": d.get("regular_price"), "live": bool((d.get("deal") or {}).get("live"))} for d in deals[:8]]
    return out


# ============================= ORDERS =============================
def _mask_email(e: str) -> str:
    if not e or "@" not in e:
        return e or ""
    a, b = e.split("@", 1)
    return (a[:2] + "•••@" + b)


def _mask_phone(p: str) -> str:
    p = str(p or "")
    return ("••••••" + p[-4:]) if len(p) >= 4 else p


def _order_view(o: dict, staff: dict, email: str | None = None) -> dict:
    o = {k: v for k, v in o.items() if k != "_id"}
    full = has(staff, "customers.view")
    addr = dict(o.get("address") or {})
    if not full:
        addr = {"name": addr.get("name") or addr.get("full_name"), "city": addr.get("city"), "state": addr.get("state"),
                "pincode": addr.get("pincode"), "mobile": _mask_phone(addr.get("mobile"))}
    o["address"] = addr
    o["customer_email"] = email if full else _mask_email(email or "")
    o["pii_masked"] = not full
    for k in ("razorpay_signature",):
        o.pop(k, None)
    return o


@router.get("/orders")
async def list_orders(q: str | None = None, status: str | None = None, payment_status: str | None = None,
                      page: int = 1, page_size: int = 20, staff=Depends(require_perm("orders.view"))):
    query: dict = {}
    if status:
        query["status"] = status
    if payment_status:
        query["payment_status"] = payment_status
    if q:
        user_ids = [u["id"] for u in await db.users.find({"email": _rx(q)}, {"_id": 0, "id": 1}).to_list(50)] if has(staff, "customers.view") else []
        query["$or"] = [{"order_number": _rx(q)}, {"user_id": {"$in": user_ids}}]
    skip, size = _page(page, page_size)
    total = await db.orders.count_documents(query)
    rows = await db.orders.find(query, {"_id": 0}).sort("created_at", -1).skip(skip).limit(size).to_list(size)
    emails = {u["id"]: u["email"] for u in await db.users.find({"id": {"$in": [r.get("user_id") for r in rows]}}, {"_id": 0, "id": 1, "email": 1}).to_list(size)}
    return {"items": [_order_view(r, staff, emails.get(r.get("user_id"))) for r in rows], "total": total}


@router.get("/orders/export.csv")
async def export_orders(request: Request, staff=Depends(require_perm("customers.view"))):
    if not has(staff, "orders.view"):
        raise HTTPException(status_code=403, detail="You don't have permission for this action.")
    buf = io.StringIO()
    w = csv.writer(buf)
    w.writerow(["order_number", "created_at", "status", "payment_method", "payment_status", "grand_total", "city", "state", "pincode"])
    n = 0
    async for o in db.orders.find({}, {"_id": 0}).sort("created_at", -1):
        a = o.get("address") or {}
        w.writerow([o.get("order_number"), o.get("created_at"), o.get("status"), o.get("payment_method"),
                    o.get("payment_status"), o.get("grand_total"), a.get("city"), a.get("state"), a.get("pincode")])
        n += 1
    await audit("data.export", actor=staff, request=request, target_type="orders", meta={"rows": n, "format": "csv"})
    return Response(content=buf.getvalue(), media_type="text/csv",
                    headers={"Content-Disposition": 'attachment; filename="orders.csv"', "Cache-Control": "no-store"})


@router.get("/orders/{order_number}")
async def get_order(order_number: str, staff=Depends(require_perm("orders.view", "refunds.view"))):
    o = await db.orders.find_one({"order_number": order_number}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    u = await db.users.find_one({"id": o.get("user_id")}, {"_id": 0, "email": 1})
    refunds = await db.refunds.find({"order_number": order_number}, {"_id": 0}).sort("created_at", -1).to_list(50)
    tickets = await db.support_tickets.find({"order_numbers": order_number}, {"_id": 0, "ticket_number": 1, "status": 1, "category": 1}).to_list(20)
    return {"order": _order_view(o, staff, (u or {}).get("email")), "refunds": refunds, "tickets": tickets}


class ShipmentIn(BaseModel):
    carrier: str | None = Field(default=None, max_length=60)
    tracking_number: str | None = Field(default=None, max_length=60)
    note: str | None = Field(default=None, max_length=500)


@router.put("/orders/{order_number}/shipment")
async def update_shipment(order_number: str, body: ShipmentIn, request: Request, staff=Depends(require_perm("orders.manage"))):
    o = await db.orders.find_one({"order_number": order_number}, {"_id": 0, "shipment": 1, "status": 1})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    if o.get("status") == "PENDING_PAYMENT":
        raise HTTPException(status_code=409, detail="This order is awaiting online payment and cannot be shipped yet.")
    ship = {**(o.get("shipment") or {}), **{k: v.strip() for k, v in body.model_dump().items() if v is not None},
            "updated_at": now_iso(), "updated_by": staff["email"]}
    await db.orders.update_one({"order_number": order_number}, {"$set": {"shipment": ship, "updated_at": now_iso()}})
    await audit("order.shipment_updated", actor=staff, request=request, target_type="order", target_id=order_number,
                before=o.get("shipment"), after=ship)
    return {"shipment": ship}


# ============================= REFUNDS & RETURNS =============================
REFUND_TYPES = ("REFUND", "RETURN", "CANCELLATION")
REFUND_REASONS = ("DAMAGED", "MISSING_ITEM", "INCORRECT_ITEM", "FOOD_QUALITY", "PAYMENT_ISSUE", "CANCELLED", "OTHER")
OPEN_REFUND = ("REQUESTED", "VERIFIED", "APPROVED", "PROCESSING")
DUAL_THRESHOLD = int(os.environ.get("REFUND_DUAL_APPROVAL_THRESHOLD", "0"))


def _razorpay_keys():
    import payments
    return payments.keys()


async def _push_refund(refund_id: str, status: str, staff: dict | None, note: str = "", extra: dict | None = None):
    ev = {"status": status, "at": now_iso(), "by": (staff or {}).get("email", "system"), "note": note[:500]}
    await db.refunds.update_one({"id": refund_id}, {"$set": {"status": status, "updated_at": now_iso(), **(extra or {})},
                                                    "$push": {"history": ev}})


async def _get_refund(refund_id: str) -> dict:
    r = await db.refunds.find_one({"id": refund_id}, {"_id": 0})
    if not r:
        raise HTTPException(status_code=404, detail="Refund request not found")
    return r


async def _on_refund_completed(r: dict):
    o = await db.orders.find_one({"order_number": r["order_number"]}, {"_id": 0})
    done = 0
    async for x in db.refunds.find({"order_number": r["order_number"], "status": "COMPLETED"}, {"_id": 0, "amount": 1}):
        done += int(x.get("amount") or 0)
    ps = "REFUNDED" if o and done >= int(o.get("grand_total") or 0) else "PARTIALLY_REFUNDED"
    await db.orders.update_one({"order_number": r["order_number"]}, {"$set": {"payment_status": ps, "refunded_amount": done, "updated_at": now_iso()}})
    if o and r.get("type") != "CANCELLATION":
        import loyalty
        actor = r.get("created_by_email") or "system"
        if ps == "REFUNDED":
            await loyalty.on_status(o, "REFUNDED", actor=actor)
        else:
            await loyalty.on_partial_refund(o, r, actor=actor)


@router.get("/refunds")
async def list_refunds(q: str | None = None, status: str | None = None, page: int = 1, page_size: int = 20,
                       staff=Depends(require_perm("refunds.view"))):
    query: dict = {}
    if status == "OPEN":
        query["status"] = {"$in": list(OPEN_REFUND)}
    elif status:
        query["status"] = status
    if q:
        query["$or"] = [{"refund_number": _rx(q)}, {"order_number": _rx(q)}, {"ticket_number": _rx(q)}]
    skip, size = _page(page, page_size)
    total = await db.refunds.count_documents(query)
    rows = await db.refunds.find(query, {"_id": 0}).sort("created_at", -1).skip(skip).limit(size).to_list(size)
    counts = {s: await db.refunds.count_documents({"status": s}) for s in ("REQUESTED", "VERIFIED", "APPROVED", "PROCESSING", "COMPLETED", "FAILED", "REJECTED")}
    return {"items": rows, "total": total, "counts": counts, "dual_approval_threshold": DUAL_THRESHOLD,
            "razorpay_configured": bool(_razorpay_keys())}


@router.get("/refunds/{refund_id}")
async def get_refund(refund_id: str, staff=Depends(require_perm("refunds.view"))):
    return {"refund": await _get_refund(refund_id)}


class RefundItemIn(BaseModel):
    index: int = Field(ge=0)
    qty: int = Field(gt=0)


class RefundCreateIn(BaseModel):
    order_number: str = Field(min_length=4, max_length=40)
    type: str = "REFUND"
    reason: str = "OTHER"
    amount: int = Field(gt=0)
    description: str = Field(min_length=5, max_length=2000)
    ticket_number: str | None = Field(default=None, max_length=30)
    items: list[RefundItemIn] = Field(default_factory=list, max_length=100)


@router.post("/refunds")
async def create_refund(body: RefundCreateIn, request: Request, staff=Depends(require_perm("refunds.manage", "support.manage"))):
    if body.type not in REFUND_TYPES or body.reason not in REFUND_REASONS:
        raise HTTPException(status_code=400, detail="Invalid refund type or reason.")
    o = await db.orders.find_one({"order_number": body.order_number.strip()}, {"_id": 0})
    if not o:
        raise HTTPException(status_code=404, detail="Order not found")
    committed = 0
    async for x in db.refunds.find({"order_number": o["order_number"], "status": {"$nin": ["REJECTED", "FAILED"]}}, {"_id": 0, "amount": 1}):
        committed += int(x.get("amount") or 0)
    if committed + body.amount > int(o.get("grand_total") or 0):
        raise HTTPException(status_code=400, detail=f"Amount exceeds the refundable balance (₹{int(o.get('grand_total') or 0) - committed}).")
    oitems = o.get("items") or []
    lines: dict[int, int] = {}
    for l in body.items:
        if l.index >= len(oitems):
            raise HTTPException(status_code=400, detail="A returned item is not part of this order.")
        lines[l.index] = lines.get(l.index, 0) + l.qty
    for i, q in lines.items():
        if q > int(oitems[i].get("qty") or 1):
            raise HTTPException(status_code=400, detail=f"Returned quantity for {oitems[i].get('name', 'an item')} exceeds what was ordered.")
    online = o.get("payment_method") not in (None, "cod") and o.get("razorpay_payment_id")
    if o.get("payment_method") == "razorpay" and o.get("payment_status") not in ("PAID", "PARTIALLY_REFUNDED"):
        raise HTTPException(status_code=400, detail="This online order has no captured payment to refund.")
    seq = await db.refunds.count_documents({})
    r = {"id": str(uuid.uuid4()), "refund_number": f"RF{now().strftime('%y%m%d')}{seq + 1:04d}",
         "order_number": o["order_number"], "user_id": o.get("user_id"), "type": body.type, "reason": body.reason,
         "amount": body.amount, "description": body.description.strip(), "ticket_number": body.ticket_number,
         "items": [{"index": i, "qty": q, "name": oitems[i].get("name")} for i, q in sorted(lines.items())],
         "method": "RAZORPAY" if online else "MANUAL_PAYOUT", "payment_method": o.get("payment_method"),
         "status": "REQUESTED", "created_by": staff["id"], "created_by_email": staff["email"],
         "provider_refund_id": None, "provider_status": None, "payout_reference": None,
         "created_at": now_iso(), "updated_at": now_iso(),
         "history": [{"status": "REQUESTED", "at": now_iso(), "by": staff["email"], "note": body.description[:200]}]}
    await db.refunds.insert_one(dict(r))
    await audit("refund.requested", actor=staff, request=request, target_type="refund", target_id=r["refund_number"],
                after={"order": r["order_number"], "amount": r["amount"], "type": r["type"], "reason": r["reason"]})
    return {"refund": r}


class RefundActionIn(BaseModel):
    action: str  # verify | approve | reject | initiate | reconcile | record_payout
    note: str | None = Field(default="", max_length=500)
    mfa_code: str | None = Field(default=None, max_length=8)
    payout_reference: str | None = Field(default=None, max_length=80)


@router.post("/refunds/{refund_id}/action")
async def refund_action(refund_id: str, body: RefundActionIn, request: Request, staff=Depends(require_perm("refunds.manage", "refunds.approve"))):
    r = await _get_refund(refund_id)
    a, note = body.action, (body.note or "").strip()
    before = {"status": r["status"]}

    if a == "verify":
        if not has(staff, "refunds.manage") or r["status"] != "REQUESTED":
            raise HTTPException(status_code=400, detail="Only a REQUESTED refund can be verified, by a Refund Manager.")
        await _push_refund(refund_id, "VERIFIED", staff, note or "Evidence verified", {"verified_by": staff["id"], "verified_by_email": staff["email"]})
    elif a == "reject":
        if r["status"] not in ("REQUESTED", "VERIFIED", "APPROVED"):
            raise HTTPException(status_code=400, detail="This refund can no longer be rejected.")
        if len(note) < 5:
            raise HTTPException(status_code=400, detail="Give a reason for rejecting.")
        await _push_refund(refund_id, "REJECTED", staff, note)
    elif a == "approve":
        if not has(staff, "refunds.approve") or r["status"] != "VERIFIED":
            raise HTTPException(status_code=400, detail="Only a VERIFIED refund can be approved, by an authorised approver.")
        if r["amount"] > DUAL_THRESHOLD and staff["id"] in (r.get("created_by"), r.get("verified_by")):
            raise HTTPException(status_code=403, detail="A second authorised person must approve this refund (you created or verified it).")
        await step_up(staff, body.mfa_code, request, "refund.approve")
        await _push_refund(refund_id, "APPROVED", staff, note or "Approved", {"approved_by": staff["id"], "approved_by_email": staff["email"]})
    elif a == "initiate":
        if not has(staff, "refunds.manage") or r["status"] != "APPROVED":
            raise HTTPException(status_code=400, detail="Only an APPROVED refund can be initiated.")
        await step_up(staff, body.mfa_code, request, "refund.initiate")
        if r["method"] == "RAZORPAY":
            keys = _razorpay_keys()
            if not keys:
                raise HTTPException(status_code=400, detail="Razorpay is not configured on the server, so this online refund cannot be initiated.")
            o = await db.orders.find_one({"order_number": r["order_number"]}, {"_id": 0, "razorpay_payment_id": 1})
            try:
                async with httpx.AsyncClient(timeout=20) as c:
                    resp = await c.post(f"https://api.razorpay.com/v1/payments/{o['razorpay_payment_id']}/refund", auth=keys,
                                        json={"amount": int(r["amount"]) * 100, "speed": "normal",
                                              "receipt": r["refund_number"][:40], "notes": {"refund_id": r["id"]}})
                data = resp.json()
            except Exception as e:
                await audit("refund.initiate_failed", actor=staff, request=request, target_type="refund", target_id=r["refund_number"], outcome="failure", meta={"error": type(e).__name__})
                raise HTTPException(status_code=400, detail="Could not reach Razorpay. Nothing was refunded; try again.")
            if resp.status_code >= 400:
                msg = (data.get("error") or {}).get("description", "Razorpay rejected the refund.")
                await audit("refund.initiate_failed", actor=staff, request=request, target_type="refund", target_id=r["refund_number"], outcome="failure", meta={"provider": msg})
                raise HTTPException(status_code=400, detail=f"Razorpay: {msg}")
            await _push_refund(refund_id, "PROCESSING", staff, "Submitted to Razorpay",
                               {"provider_refund_id": data.get("id"), "provider_status": data.get("status"), "initiated_by": staff["id"]})
        else:
            await _push_refund(refund_id, "PROCESSING", staff, note or "Manual payout to be made (COD / bank / UPI)",
                               {"initiated_by": staff["id"], "initiated_by_email": staff["email"]})
    elif a == "record_payout":
        # Manual (COD) refunds complete only with a bank/UPI reference, confirmed by someone other than the initiator.
        if r["method"] != "MANUAL_PAYOUT" or r["status"] != "PROCESSING":
            raise HTTPException(status_code=400, detail="Only a PROCESSING manual payout can be recorded.")
        ref = (body.payout_reference or "").strip()
        if len(ref) < 6:
            raise HTTPException(status_code=400, detail="Enter the bank/UPI transaction reference (UTR) of the payout.")
        if staff["id"] == r.get("initiated_by") and r["amount"] > DUAL_THRESHOLD:
            raise HTTPException(status_code=403, detail="A different authorised person must confirm the payout reference.")
        await step_up(staff, body.mfa_code, request, "refund.record_payout")
        await _push_refund(refund_id, "COMPLETED", staff, f"Payout reference {ref}",
                           {"payout_reference": ref, "completed_at": now_iso(), "completed_by": staff["id"]})
        await _on_refund_completed(r)
    elif a == "reconcile":
        if r["method"] != "RAZORPAY" or not r.get("provider_refund_id"):
            raise HTTPException(status_code=400, detail="Only Razorpay refunds can be reconciled with the provider.")
        keys = _razorpay_keys()
        if not keys:
            raise HTTPException(status_code=400, detail="Razorpay is not configured on the server.")
        async with httpx.AsyncClient(timeout=20) as c:
            resp = await c.get(f"https://api.razorpay.com/v1/refunds/{r['provider_refund_id']}", auth=keys)
        data = resp.json()
        st = data.get("status")
        new = "COMPLETED" if st == "processed" else "FAILED" if st == "failed" else "PROCESSING"
        await _push_refund(refund_id, new, staff, f"Razorpay status: {st}", {"provider_status": st, "reconciled_at": now_iso()})
        if new == "COMPLETED":
            await _on_refund_completed(r)
    else:
        raise HTTPException(status_code=400, detail="Unknown action.")

    out = await _get_refund(refund_id)
    await audit(f"refund.{a}", actor=staff, request=request, target_type="refund", target_id=r["refund_number"],
                before=before, after={"status": out["status"], "provider_refund_id": out.get("provider_refund_id"),
                                      "payout_reference": out.get("payout_reference")}, meta={"note": note})
    return {"refund": out}


@router.post("/webhooks/razorpay")
async def razorpay_webhook(request: Request):
    secret = os.environ.get("RAZORPAY_WEBHOOK_SECRET")
    raw = await request.body()
    sig = request.headers.get("X-Razorpay-Signature", "")
    if not secret or not hmac.compare_digest(hmac.new(secret.encode(), raw, hashlib.sha256).hexdigest(), sig):
        raise HTTPException(status_code=400, detail="Invalid signature")
    import json
    from pymongo.errors import DuplicateKeyError
    try:
        ev = json.loads(raw)
    except ValueError:
        raise HTTPException(status_code=400, detail="Invalid payload")
    eid = request.headers.get("X-Razorpay-Event-Id") or hashlib.sha256(raw).hexdigest()
    try:  # claim the event first so concurrent duplicate deliveries can't both run
        await db.webhook_events.insert_one({"_id": f"rzp:{eid}", "event": ev.get("event"), "at": now_iso()})
    except DuplicateKeyError:
        return {"status": "duplicate"}
    try:
        await _process_rzp_event(ev, request)
    except Exception:
        await db.webhook_events.delete_one({"_id": f"rzp:{eid}"})  # let Razorpay's retry reprocess it
        raise
    return {"status": "ok"}


async def _process_rzp_event(ev: dict, request: Request):
    import payments
    if ev.get("event") in ("payment.captured", "order.paid", "payment.failed"):
        await payments.handle_payment_event(ev)
    ent = ((ev.get("payload") or {}).get("refund") or {}).get("entity") or {}
    r = await db.refunds.find_one({"provider_refund_id": ent.get("id")}, {"_id": 0})
    if r and ev.get("event") in ("refund.processed", "refund.failed") and r["status"] == "PROCESSING":
        new = "COMPLETED" if ev["event"] == "refund.processed" else "FAILED"
        await _push_refund(r["id"], new, None, f"Razorpay webhook {ev['event']}", {"provider_status": ent.get("status")})
        if new == "COMPLETED":
            await _on_refund_completed(r)
        await audit(f"refund.webhook_{new.lower()}", target_type="refund", target_id=r["refund_number"], request=request)


# ============================= SUPPORT TICKETS =============================
TICKET_STATUSES = ("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED")
PRIORITIES = ("LOW", "NORMAL", "HIGH", "URGENT")


def _ticket_view(t: dict) -> dict:
    t = {k: v for k, v in t.items() if k != "_id"}
    created = _aware(t.get("created_at")) if t.get("created_at") else None
    first = (t.get("replies") or [{}])[0].get("at")
    t["first_response_minutes"] = int((_aware(first) - created).total_seconds() // 60) if first and created else None
    res = t.get("resolved_at")
    t["resolution_minutes"] = int((_aware(res) - created).total_seconds() // 60) if res and created else None
    return t


@router.get("/tickets")
async def list_tickets(q: str | None = None, status: str | None = None, priority: str | None = None,
                       assignee: str | None = None, page: int = 1, page_size: int = 20,
                       staff=Depends(require_perm("support.manage"))):
    query: dict = {}
    if status:
        query["status"] = status
    if priority:
        query["priority"] = priority
    if assignee == "me":
        query["assigned_to"] = staff["id"]
    elif assignee == "unassigned":
        query["assigned_to"] = {"$in": [None, ""]}
    if q:
        query["$or"] = [{"ticket_number": _rx(q)}, {"email": _rx(q)}, {"name": _rx(q)}, {"summary": _rx(q)}, {"order_numbers": _rx(q)}]
    skip, size = _page(page, page_size)
    total = await db.support_tickets.count_documents(query)
    rows = await db.support_tickets.find(query, {"_id": 0, "transcript": 0}).sort("created_at", -1).skip(skip).limit(size).to_list(size)
    counts = {s: await db.support_tickets.count_documents({"status": s}) for s in TICKET_STATUSES}
    staff_list = await db.staff.find({"status": "ACTIVE", "roles": {"$in": ["super_admin", "customer_support", "refund_manager"]}},
                                     {"_id": 0, "id": 1, "name": 1, "email": 1}).to_list(100)
    return {"items": [_ticket_view(t) for t in rows], "total": total, "counts": counts, "assignees": staff_list}


@router.get("/tickets/{ticket_number}")
async def get_ticket(ticket_number: str, staff=Depends(require_perm("support.manage"))):
    t = await db.support_tickets.find_one({"ticket_number": ticket_number.upper()}, {"_id": 0})
    if not t:
        raise HTTPException(status_code=404, detail="Ticket not found.")
    refunds = await db.refunds.find({"ticket_number": t["ticket_number"]}, {"_id": 0, "refund_number": 1, "status": 1, "amount": 1, "id": 1}).to_list(20)
    return {"ticket": _ticket_view(t), "refunds": refunds}


class TicketPatchIn(BaseModel):
    status: str | None = None
    priority: str | None = None
    assigned_to: str | None = None
    escalated: bool | None = None
    internal_note: str | None = Field(default=None, max_length=2000)


@router.patch("/tickets/{ticket_number}")
async def patch_ticket(ticket_number: str, body: TicketPatchIn, request: Request, staff=Depends(require_perm("support.manage"))):
    t = await db.support_tickets.find_one({"ticket_number": ticket_number.upper()}, {"_id": 0})
    if not t:
        raise HTTPException(status_code=404, detail="Ticket not found.")
    upd: dict = {}
    if body.status is not None:
        if body.status not in TICKET_STATUSES:
            raise HTTPException(status_code=400, detail="Invalid status.")
        upd["status"] = body.status
        if body.status in ("RESOLVED", "CLOSED") and not t.get("resolved_at"):
            upd["resolved_at"] = now_iso()
    if body.priority is not None:
        if body.priority not in PRIORITIES:
            raise HTTPException(status_code=400, detail="Invalid priority.")
        upd["priority"] = body.priority
    if body.assigned_to is not None:
        if body.assigned_to:
            a = await db.staff.find_one({"id": body.assigned_to, "status": "ACTIVE"}, {"_id": 0, "email": 1})
            if not a:
                raise HTTPException(status_code=400, detail="Assignee not found.")
            upd["assigned_to_email"] = a["email"]
        else:
            upd["assigned_to_email"] = None
        upd["assigned_to"] = body.assigned_to or None
    if body.escalated is not None:
        upd["escalated"] = body.escalated
        if body.escalated:
            upd["priority"] = "URGENT"
    push = {}
    if body.internal_note and body.internal_note.strip():
        push["notes"] = {"at": now_iso(), "by": staff["email"], "note": body.internal_note.strip(), "internal": True,
                         "status": upd.get("status", t.get("status"))}
    if not upd and not push:
        raise HTTPException(status_code=400, detail="Nothing to update.")
    upd["updated_at"] = now_iso()
    await db.support_tickets.update_one({"ticket_number": t["ticket_number"]}, {"$set": upd, **({"$push": push} if push else {})})
    b, a = diff({k: t.get(k) for k in upd}, upd)
    a.pop("updated_at", None)
    b.pop("updated_at", None)
    await audit("ticket.updated", actor=staff, request=request, target_type="ticket", target_id=t["ticket_number"],
                before=b, after=a, meta={"note_added": bool(push)})
    out = await db.support_tickets.find_one({"ticket_number": t["ticket_number"]}, {"_id": 0})
    return {"ticket": _ticket_view(out)}


# ============================= AI CHATBOT REVIEW =============================
@router.get("/chats")
async def list_chats(q: str | None = None, page: int = 1, page_size: int = 20, staff=Depends(require_perm("chatbot.manage"))):
    query = {"$or": [{"customer.email": _rx(q)}, {"customer.name": _rx(q)}, {"id": _rx(q)}]} if q else {}
    skip, size = _page(page, page_size)
    total = await db.chat_sessions.count_documents(query)
    rows = await db.chat_sessions.find(query, {"_id": 0}).sort("updated_at", -1).skip(skip).limit(size).to_list(size)
    for r in rows:
        r["message_count"] = await db.chat_messages.count_documents({"chat_id": r["id"]})
        r["ticket_count"] = await db.support_tickets.count_documents({"chat_id": r["id"]})
        c = r.get("customer") or {}
        r["customer"] = {"name": c.get("name"), "email": _mask_email(c.get("email", "")), "phone": _mask_phone(c.get("phone"))}
    stats = {"chats": await db.chat_sessions.count_documents({}),
             "tickets_from_ai": await db.support_tickets.count_documents({"source": "AI_CHAT"}),
             "escalated": await db.support_tickets.count_documents({"escalated": True})}
    return {"items": rows, "total": total, "stats": stats,
            "guardrails": ["The AI can file tickets but cannot approve refunds or change payments.",
                           "Order lookups are limited to the email the customer verified in the chat.",
                           "Refund, payment and product-quality complaints always create a human-review ticket."]}


@router.get("/chats/{chat_id}")
async def get_chat(chat_id: str, staff=Depends(require_perm("chatbot.manage"))):
    chat = await db.chat_sessions.find_one({"id": chat_id}, {"_id": 0})
    if not chat:
        raise HTTPException(status_code=404, detail="Chat not found.")
    msgs = await db.chat_messages.find({"chat_id": chat_id}, {"_id": 0}).sort("at", 1).to_list(500)
    tickets = await db.support_tickets.find({"chat_id": chat_id}, {"_id": 0, "ticket_number": 1, "status": 1, "category": 1}).to_list(20)
    return {"chat": chat, "messages": msgs, "tickets": tickets}


class EscalateIn(BaseModel):
    summary: str = Field(min_length=5, max_length=1000)
    intent: str = "OTHER"


@router.post("/chats/{chat_id}/escalate")
async def escalate_chat(chat_id: str, body: EscalateIn, request: Request, staff=Depends(require_perm("chatbot.manage"))):
    from support_bot import _create_ticket
    chat = await db.chat_sessions.find_one({"id": chat_id}, {"_id": 0})
    if not chat:
        raise HTTPException(status_code=404, detail="Chat not found.")
    msgs = await db.chat_messages.find({"chat_id": chat_id}, {"_id": 0}).sort("at", 1).to_list(500)
    t = await _create_ticket(chat, body.intent, body.summary.strip(), msgs, chat.get("lang", "en"))
    await db.support_tickets.update_one({"ticket_number": t["ticket_number"]}, {"$set": {"escalated": True, "priority": "HIGH", "source": "AI_CHAT_ESCALATED"}})
    await audit("chat.escalated", actor=staff, request=request, target_type="ticket", target_id=t["ticket_number"], meta={"chat_id": chat_id})
    return {"ticket_number": t["ticket_number"]}


# ============================= GRIEVANCES =============================
G_STATUSES = ("RECEIVED", "ACKNOWLEDGED", "UNDER_REVIEW", "RESOLVED", "CLOSED")


class GrievanceIn(BaseModel):
    complainant_name: str = Field(min_length=2, max_length=100)
    complainant_email: str = Field(min_length=5, max_length=120)
    channel: str = Field(default="EMAIL", max_length=30)
    category: str = Field(default="OTHER", max_length=40)
    description: str = Field(min_length=10, max_length=4000)
    order_number: str | None = Field(default=None, max_length=40)
    ticket_number: str | None = Field(default=None, max_length=30)


class GrievancePatch(BaseModel):
    status: str | None = None
    note: str | None = Field(default=None, max_length=2000)
    resolution: str | None = Field(default=None, max_length=4000)


def _g_view(g: dict) -> dict:
    g = {k: v for k, v in g.items() if k != "_id"}
    t = now()
    g["ack_overdue"] = g["status"] == "RECEIVED" and _aware(g["ack_due_at"]) < t
    g["resolution_overdue"] = g["status"] not in ("RESOLVED", "CLOSED") and _aware(g["resolve_due_at"]) < t
    return g


@router.get("/grievances")
async def list_grievances(q: str | None = None, status: str | None = None, page: int = 1, page_size: int = 20,
                          staff=Depends(require_perm("grievances.manage"))):
    query: dict = {}
    if status:
        query["status"] = status
    if q:
        query["$or"] = [{"number": _rx(q)}, {"complainant_email": _rx(q)}, {"complainant_name": _rx(q)}, {"order_number": _rx(q)}]
    skip, size = _page(page, page_size)
    total = await db.grievances.count_documents(query)
    rows = await db.grievances.find(query, {"_id": 0}).sort("created_at", -1).skip(skip).limit(size).to_list(size)
    counts = {s: await db.grievances.count_documents({"status": s}) for s in G_STATUSES}
    return {"items": [_g_view(g) for g in rows], "total": total, "counts": counts}


@router.post("/grievances")
async def create_grievance(body: GrievanceIn, request: Request, staff=Depends(require_perm("grievances.manage"))):
    seq = await db.grievances.count_documents({})
    t = now()
    g = {"id": str(uuid.uuid4()), "number": f"GR{t.strftime('%y%m%d')}{seq + 1:04d}", **body.model_dump(),
         "status": "RECEIVED", "created_at": t.isoformat(), "updated_at": t.isoformat(),
         "ack_due_at": (t + timedelta(hours=48)).isoformat(), "resolve_due_at": (t + timedelta(days=30)).isoformat(),
         "created_by": staff["email"], "history": [{"status": "RECEIVED", "at": t.isoformat(), "by": staff["email"], "note": "Logged"}]}
    await db.grievances.insert_one(dict(g))
    await audit("grievance.created", actor=staff, request=request, target_type="grievance", target_id=g["number"])
    return {"grievance": _g_view(g)}


@router.patch("/grievances/{gid}")
async def patch_grievance(gid: str, body: GrievancePatch, request: Request, staff=Depends(require_perm("grievances.manage"))):
    g = await db.grievances.find_one({"id": gid}, {"_id": 0})
    if not g:
        raise HTTPException(status_code=404, detail="Grievance not found.")
    upd: dict = {"updated_at": now_iso()}
    if body.status:
        if body.status not in G_STATUSES:
            raise HTTPException(status_code=400, detail="Invalid status.")
        if body.status == "RESOLVED" and not (body.resolution or g.get("resolution")):
            raise HTTPException(status_code=400, detail="Record the resolution before marking it resolved.")
        upd["status"] = body.status
    if body.resolution:
        upd["resolution"] = body.resolution.strip()
    ev = {"status": upd.get("status", g["status"]), "at": now_iso(), "by": staff["email"], "note": (body.note or "").strip()}
    await db.grievances.update_one({"id": gid}, {"$set": upd, "$push": {"history": ev}})
    await audit("grievance.updated", actor=staff, request=request, target_type="grievance", target_id=g["number"],
                before={"status": g["status"]}, after={"status": upd.get("status", g["status"])})
    return {"grievance": _g_view(await db.grievances.find_one({"id": gid}, {"_id": 0}))}


# ============================= COMPLIANCE DOCUMENTS =============================
DOC_TYPES = ("ORGANIC_CERTIFICATE", "FSSAI_LICENSE", "SUPPLIER_AGREEMENT", "LAB_REPORT", "INVOICE", "OTHER")
_DOC_MAGIC = {"pdf": [b"%PDF-"], "png": [b"\x89PNG\r\n\x1a\n"], "jpg": [b"\xff\xd8\xff"], "jpeg": [b"\xff\xd8\xff"], "webp": [b"RIFF"]}
_DOC_MIME = {"pdf": "application/pdf", "png": "image/png", "jpg": "image/jpeg", "jpeg": "image/jpeg", "webp": "image/webp"}


def validate_upload(filename: str, data: bytes, allowed: dict, max_mb: int) -> str:
    ext = (filename.rsplit(".", 1)[-1] if "." in (filename or "") else "").lower()
    if ext not in allowed:
        raise HTTPException(status_code=400, detail=f"File type not allowed. Use: {', '.join(sorted(allowed))}.")
    if not data:
        raise HTTPException(status_code=400, detail="The file is empty.")
    if len(data) > max_mb * 1024 * 1024:
        raise HTTPException(status_code=400, detail=f"File is too large (max {max_mb} MB).")
    if not any(data.startswith(m) for m in allowed[ext]) or (ext == "webp" and data[8:12] != b"WEBP"):
        raise HTTPException(status_code=400, detail="The file content does not match its extension.")
    return ext


def _doc_view(d: dict) -> dict:
    d = {k: v for k, v in d.items() if k not in ("_id", "storage_path")}
    vu = d.get("valid_until")
    st = "NO_EXPIRY"
    if vu:
        try:
            days = (_aware(vu + "T00:00:00" if len(vu) == 10 else vu) - now()).days
            st = "EXPIRED" if days < 0 else "EXPIRING" if days <= 30 else "VALID"
        except Exception:
            st = "UNKNOWN"
    d["validity"] = st
    return d


@router.get("/documents")
async def list_documents(q: str | None = None, doc_type: str | None = None, staff=Depends(require_perm("documents.manage"))):
    query: dict = {"deleted": {"$ne": True}}
    if doc_type:
        query["doc_type"] = doc_type
    if q:
        query["$or"] = [{"title": _rx(q)}, {"supplier": _rx(q)}, {"number": _rx(q)}, {"product_slugs": _rx(q)}]
    rows = await db.compliance_documents.find(query, {"_id": 0}).sort("created_at", -1).to_list(500)
    return {"items": [_doc_view(d) for d in rows], "types": DOC_TYPES}


@router.post("/documents")
async def upload_document(request: Request, file: UploadFile = File(...), title: str = Form(..., min_length=3, max_length=150),
                          doc_type: str = Form("OTHER"), supplier: str = Form("", max_length=120),
                          number: str = Form("", max_length=80), issued_by: str = Form("", max_length=120),
                          valid_until: str = Form("", max_length=10), product_slugs: str = Form("", max_length=1000),
                          staff=Depends(require_perm("documents.manage"))):
    if doc_type not in DOC_TYPES:
        raise HTTPException(status_code=400, detail="Invalid document type.")
    if valid_until and not re.fullmatch(r"\d{4}-\d{2}-\d{2}", valid_until):
        raise HTTPException(status_code=400, detail="Valid-until must be a date (YYYY-MM-DD).")
    data = await file.read()
    ext = validate_upload(file.filename, data, _DOC_MAGIC, 10)
    path = f"{storage.APP_NAME}/compliance/{uuid.uuid4()}.{ext}"
    try:
        res = await asyncio.to_thread(storage.put_object, path, data, _DOC_MIME[ext])
    except Exception:
        raise HTTPException(status_code=503, detail="Could not store the file right now. Please try again.")
    slugs = [s.strip() for s in product_slugs.split(",") if s.strip()]
    d = {"id": str(uuid.uuid4()), "title": title.strip(), "doc_type": doc_type, "supplier": supplier.strip(),
         "number": number.strip(), "issued_by": issued_by.strip(), "valid_until": valid_until or None,
         "product_slugs": slugs, "storage_path": res.get("path", path), "content_type": _DOC_MIME[ext],
         "original_filename": re.sub(r"[^\w.\- ]", "_", file.filename or "")[:120], "size": len(data),
         "uploaded_by": staff["email"], "created_at": now_iso()}
    await db.compliance_documents.insert_one(dict(d))
    await audit("document.uploaded", actor=staff, request=request, target_type="document", target_id=d["id"],
                after={"title": d["title"], "type": doc_type, "products": slugs})
    return {"document": _doc_view(d)}


@router.get("/documents/{doc_id}/file")
async def download_document(doc_id: str, request: Request, staff=Depends(require_perm("documents.manage"))):
    d = await db.compliance_documents.find_one({"id": doc_id, "deleted": {"$ne": True}}, {"_id": 0})
    if not d:
        raise HTTPException(status_code=404, detail="Document not found.")
    data, ctype = await asyncio.to_thread(storage.get_object, d["storage_path"])
    await audit("document.downloaded", actor=staff, request=request, target_type="document", target_id=doc_id)
    return Response(content=data, media_type=d.get("content_type") or ctype,
                    headers={"Content-Disposition": f'attachment; filename="{d.get("original_filename") or "document"}"', "Cache-Control": "no-store"})


@router.delete("/documents/{doc_id}")
async def archive_document(doc_id: str, request: Request, staff=Depends(require_perm("documents.manage"))):
    res = await db.compliance_documents.update_one({"id": doc_id}, {"$set": {"deleted": True, "archived_at": now_iso(), "archived_by": staff["email"]}})
    if not res.matched_count:
        raise HTTPException(status_code=404, detail="Document not found.")
    await audit("document.archived", actor=staff, request=request, target_type="document", target_id=doc_id)
    return {"status": "ok"}


# ============================= CATEGORIES =============================
class CategoryIn(BaseModel):
    name: str = Field(min_length=2, max_length=80)
    slug: str | None = Field(default=None, max_length=80)
    note: str | None = Field(default="", max_length=300)
    image: str | None = Field(default="", max_length=500)
    subcategories: list[str] = []
    status: str = "PUBLISHED"


@router.get("/categories")
async def list_categories(staff=Depends(require_perm("products.manage"))):
    cats = await db.categories.find({}, {"_id": 0}).sort("name", 1).to_list(200)
    for c in cats:
        c["product_count"] = await db.products.count_documents({"category": c["slug"]})
    return {"items": cats}


@router.post("/categories")
async def create_category(body: CategoryIn, request: Request, staff=Depends(require_perm("products.manage"))):
    slug = re.sub(r"[^a-z0-9]+", "-", (body.slug or body.name).lower()).strip("-")
    if await db.categories.find_one({"slug": slug}):
        raise HTTPException(status_code=409, detail="A category with this slug already exists.")
    if body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Invalid status.")
    doc = {**body.model_dump(), "slug": slug, "id": slug, "admin_managed": True, "created_at": now_iso()}
    await db.categories.insert_one(dict(doc))
    await audit("category.created", actor=staff, request=request, target_type="category", target_id=slug, after=body.model_dump())
    doc.pop("_id", None)
    return {"category": doc}


@router.put("/categories/{slug}")
async def update_category(slug: str, body: CategoryIn, request: Request, staff=Depends(require_perm("products.manage"))):
    c = await db.categories.find_one({"slug": slug}, {"_id": 0})
    if not c:
        raise HTTPException(status_code=404, detail="Category not found.")
    if body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Invalid status.")
    upd = {k: v for k, v in body.model_dump().items() if k != "slug"}
    upd["admin_managed"] = True
    await db.categories.update_one({"slug": slug}, {"$set": upd})
    b, a = diff({k: c.get(k) for k in upd}, upd)
    await audit("category.updated", actor=staff, request=request, target_type="category", target_id=slug, before=b, after=a)
    return {"category": await db.categories.find_one({"slug": slug}, {"_id": 0})}


# ============================= AAHARNEST COINS (admin) =============================
class CoinsCfgIn(BaseModel):
    enabled: bool = True
    earn_pct: float = Field(default=2.0, ge=0, le=20)
    coin_value: float = Field(default=0.10, gt=0, le=10)
    max_redeem_pct: float = Field(default=10.0, ge=0, le=100)
    min_redeem: int = Field(default=10, ge=0, le=100000)
    expiry_days: int = Field(default=0, ge=0, le=3650)
    excluded_categories: list[str] = Field(default_factory=list)


@router.get("/coins/config")
async def coins_cfg(staff=Depends(require_perm("settings.manage"))):
    import loyalty
    return await loyalty.config()


@router.put("/coins/config")
async def coins_cfg_set(body: CoinsCfgIn, request: Request, staff=Depends(require_perm("settings.manage"))):
    import loyalty
    before = await loyalty.config()
    await db.app_config.update_one({"key": "coins"}, {"$set": {"value": body.model_dump()}}, upsert=True)
    await audit("coins.config_updated", actor=staff, request=request, target_type="settings", target_id="coins", before=before, after=body.model_dump())
    return body.model_dump()


async def _customer(email: str) -> dict:
    u = await db.users.find_one({"email": (email or "").strip().lower()}, {"_id": 0, "id": 1, "email": 1, "display_name": 1, "mobile": 1, "mobile_verified": 1})
    if not u:
        raise HTTPException(status_code=404, detail="Customer not found.")
    return u


@router.get("/coins/customer")
async def coins_customer(email: str, staff=Depends(require_perm("settings.manage"))):
    import loyalty
    u = await _customer(email)
    w = await loyalty.wallet(u["id"])
    return {"customer": u, **w, "ledger_sum": await loyalty.ledger_sum(u["id"])}


class CoinAdjIn(BaseModel):
    email: str
    coins: int = Field(ge=-100000, le=100000)
    reason: str = Field(min_length=5, max_length=300)


@router.post("/coins/adjust")
async def coins_adjust(body: CoinAdjIn, request: Request, staff=Depends(require_perm("settings.manage"))):
    import loyalty
    if body.coins == 0:
        raise HTTPException(status_code=400, detail="Enter a non-zero amount.")
    u = await _customer(body.email)
    await loyalty.adjust(u["id"], body.coins, body.reason, staff.get("email", "staff"))
    await audit("coins.adjusted", actor=staff, request=request, target_type="user", target_id=u["id"], meta={"coins": body.coins, "reason": body.reason})
    return {"balance": await loyalty.balance(u["id"])}


@router.get("/coins/reconcile")
async def coins_reconcile(staff=Depends(require_perm("settings.manage"))):
    import loyalty
    out = []
    async for w in db.coin_wallets.find({}, {"_id": 0}):
        s = await loyalty.ledger_sum(w["user_id"])
        if s != w.get("balance", 0):
            out.append({"user_id": w["user_id"], "wallet": w.get("balance", 0), "ledger": s})
    failures = await db.coin_failures.find({}, {"_id": 0}).sort("at", -1).to_list(50)
    return {"mismatches": out, "wallets": await db.coin_wallets.count_documents({}), "failures": failures}


class MobileResetIn(BaseModel):
    email: str
    reason: str = Field(min_length=10, max_length=300)


@router.post("/customers/mobile-reset")
async def mobile_reset(body: MobileResetIn, request: Request, staff=Depends(require_perm("settings.manage"))):
    """Admin-assisted correction: unlinks the verified number so the customer can verify a new one by OTP."""
    u = await _customer(body.email)
    await db.mobile_claims.delete_one({"user_id": u["id"]})
    await db.users.update_one({"id": u["id"]}, {"$set": {"mobile_verified": False, "mobile": None}})
    await audit("customer.mobile_reset", actor=staff, request=request, target_type="user", target_id=u["id"],
                before={"mobile_last4": (u.get("mobile") or "")[-4:]}, meta={"reason": body.reason})
    return {"ok": True}


# ============================= PRODUCT SEARCH ALIASES =============================
class AliasesIn(BaseModel):
    aliases: list[str] = Field(default_factory=list, max_length=25)


@router.get("/products/{slug}/aliases")
async def get_product_aliases(slug: str, staff=Depends(require_perm("products.manage"))):
    p = await db.products.find_one({"slug": slug}, {"_id": 0, "slug": 1, "name": 1, "aliases": 1})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found.")
    return {"slug": slug, "name": p.get("name"), "aliases": p.get("aliases") or []}


@router.put("/products/{slug}/aliases")
async def set_product_aliases(slug: str, body: AliasesIn, request: Request, staff=Depends(require_perm("products.manage"))):
    import search_engine as se
    p = await db.products.find_one({"slug": slug}, {"_id": 0})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found.")
    aliases = se.clean_aliases(body.aliases)
    for a in aliases:
        if not (2 <= len(a) <= 60):
            raise HTTPException(status_code=400, detail=f"Alias '{a}' must be 2–60 characters.")
        if se.normalize(a) == se.normalize(p.get("name") or ""):
            raise HTTPException(status_code=400, detail=f"'{a}' is already the product name.")
    group = p.get("variant_group") or slug
    # Conflict check: an alias may not equal another product's alias or name.
    conflicts = []
    norms = [se.normalize(a) for a in aliases]
    if norms:
        async for o in db.products.find({"variant_group": {"$ne": group}, "slug": {"$ne": slug}},
                                        {"_id": 0, "slug": 1, "name": 1, "aliases_norm": 1}):
            for a, n in zip(aliases, norms):
                if n in (o.get("aliases_norm") or []) or n == se.normalize(o.get("name") or ""):
                    conflicts.append(f"'{a}' is already used by {o['name']}")
    if conflicts:
        raise HTTPException(status_code=409, detail="Alias conflict: " + "; ".join(sorted(set(conflicts))[:5]))
    before = p.get("aliases") or []
    # apply to every pack-size sibling so all sizes are found by the same alias
    await db.products.update_many({"$or": [{"slug": slug}, {"variant_group": group}]},
                                  {"$set": {"aliases": aliases, **se.alias_fields(aliases), "updated_at": now_iso()}})
    await audit("product.aliases_updated", actor=staff, request=request, target_type="product", target_id=slug,
                before={"aliases": before}, after={"aliases": aliases})
    return {"slug": slug, "aliases": aliases}


class LocalNamesIn(BaseModel):
    odia_name: str = Field(default="", max_length=80)
    hindi_name: str = Field(default="", max_length=80)
    bengali_name: str = Field(default="", max_length=80)


@router.get("/products/{slug}/local-names")
async def get_local_names(slug: str, staff=Depends(require_perm("products.manage"))):
    p = await db.products.find_one({"slug": slug}, {"_id": 0, "odia_name": 1, "hindi_name": 1, "bengali_name": 1, "name": 1})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found.")
    return {"slug": slug, **{k: p.get(k) or "" for k in ("odia_name", "hindi_name", "bengali_name")}}


@router.put("/products/{slug}/local-names")
async def set_local_names(slug: str, body: LocalNamesIn, request: Request, staff=Depends(require_perm("products.manage"))):
    """Admin-entered Odia / Hindi / Bengali names (any script). Searchable at the
    alias tier; applied to every pack size of the product. Never auto-translated."""
    p = await db.products.find_one({"slug": slug}, {"_id": 0})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found.")
    clean = {k: re.sub(r"\s+", " ", v).strip() for k, v in body.model_dump().items()}
    before = {k: p.get(k) or "" for k in clean}
    group = p.get("variant_group") or slug
    await db.products.update_many({"$or": [{"slug": slug}, {"variant_group": group}]},
                                  {"$set": {**clean, "updated_at": now_iso()}})
    await audit("product.local_names_updated", actor=staff, request=request, target_type="product", target_id=slug,
                before=before, after=clean)
    return {"slug": slug, **clean}


class FeaturedCatsIn(BaseModel):
    slugs: list[str] = Field(default_factory=list, max_length=3)


@router.get("/featured-categories")
async def get_featured_categories(staff=Depends(require_perm("products.manage"))):
    cfg = await db.app_config.find_one({"key": "featured_categories"}, {"_id": 0}) or {}
    return {"slugs": cfg.get("value") or ["organic-millets-grains"]}


@router.put("/featured-categories")
async def set_featured_categories(body: FeaturedCatsIn, request: Request, staff=Depends(require_perm("products.manage"))):
    slugs = list(dict.fromkeys(body.slugs))[:3]
    if not slugs:
        raise HTTPException(status_code=400, detail="Pick at least one category.")
    found = await db.categories.count_documents({"slug": {"$in": slugs}})
    if found != len(slugs):
        raise HTTPException(status_code=400, detail="Unknown category.")
    cfg = await db.app_config.find_one({"key": "featured_categories"}, {"_id": 0}) or {}
    await db.app_config.update_one({"key": "featured_categories"}, {"$set": {"value": slugs}}, upsert=True)
    await audit("settings.featured_categories_updated", actor=staff, request=request, target_type="settings",
                target_id="featured_categories", before={"slugs": cfg.get("value")}, after={"slugs": slugs})
    return {"slugs": slugs}


@router.get("/search-insights")
async def search_insights(days: int = 30, staff=Depends(require_perm("products.manage"))):
    since = (now() - timedelta(days=max(1, min(days, 365)))).isoformat()

    async def top(match: dict):
        rows = await db.search_logs.aggregate([
            {"$match": {"at": {"$gte": since}, **match}},
            {"$group": {"_id": "$norm", "count": {"$sum": 1}, "last_results": {"$last": "$results"}}},
            {"$sort": {"count": -1}}, {"$limit": 15},
        ]).to_list(15)
        return [{"term": r["_id"], "count": r["count"], "results": r["last_results"]} for r in rows]

    return {"days": days, "popular": await top({}), "zero_result": await top({"zero": True}),
            "alias_driven": await top({"alias_hit": True})}


# ============================= PRODUCTS (list + publish toggle) =============================
@router.get("/products")
async def list_products(q: str | None = None, status: str | None = None, category: str | None = None, combos: bool = False,
                        page: int = 1, page_size: int = 20, staff=Depends(require_perm("products.manage", "deals.manage", "inventory.manage"))):
    query: dict = {"is_combo": True} if combos else {"is_combo": {"$ne": True}}
    if status:
        query["status"] = status
    if category:
        query["category"] = category
    if q:
        query["$or"] = [{"name": _rx(q)}, {"sku": _rx(q)}, {"slug": _rx(q)}]
    skip, size = _page(page, page_size)
    total = await db.products.count_documents(query)
    t = now_utc()
    rows = await db.products.find(query, {"_id": 0}).sort("updated_at", -1).skip(skip).limit(size).to_list(size)
    return {"items": [present_product(p, t, admin=True) for p in rows], "total": total}


class PublishIn(BaseModel):
    status: str


@router.put("/products/{slug}/status")
async def set_product_status(slug: str, body: PublishIn, request: Request, staff=Depends(require_perm("products.manage"))):
    if body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Status must be PUBLISHED or DRAFT.")
    p = await db.products.find_one({"slug": slug}, {"_id": 0, "status": 1})
    if not p:
        raise HTTPException(status_code=404, detail="Product not found")
    await db.products.update_one({"slug": slug}, {"$set": {"status": body.status, "updated_at": now_iso()}})
    await audit("product.publish" if body.status == "PUBLISHED" else "product.unpublish", actor=staff, request=request,
                target_type="product", target_id=slug, before={"status": p.get("status")}, after={"status": body.status})
    return {"status": body.status}


# ============================= CONTENT: recipes, articles, FAQs, legal =============================
class PieceIn(BaseModel):
    title: str = Field(min_length=3, max_length=160)
    slug: str | None = Field(default=None, max_length=120)
    summary: str | None = Field(default="", max_length=600)
    image: str | None = Field(default="", max_length=500)
    body: str | None = Field(default="", max_length=20000)
    tags: list[str] = []
    ingredients: list[str] | None = None
    steps: list[str] | None = None
    status: str = "DRAFT"


_PIECE_COLL = {"recipes": "recipes", "articles": "articles"}


def body_to_sections(body: str) -> list[dict]:
    """Studio article body (plain text: '## Heading', '- item', blank-line paragraphs) -> storefront sections."""
    out, para = [], []
    flush = lambda: (out.append({"type": "p", "text": " ".join(para).strip()}), para.clear()) if para else None
    for line in (body or "").splitlines():
        t = line.strip()
        if t.startswith("## "):
            flush(); out.append({"type": "h", "text": t[3:].strip()})
        elif t.startswith("- "):
            flush()
            if out and out[-1]["type"] == "ul":
                out[-1]["items"].append(t[2:].strip())
            else:
                out.append({"type": "ul", "items": [t[2:].strip()]})
        elif not t:
            flush()
        else:
            para.append(t)
    flush()
    return out


def sections_to_body(sections: list[dict]) -> str:
    parts = []
    for b in sections or []:
        if b.get("type") == "h":
            parts.append(f"## {b.get('text', '')}")
        elif b.get("type") == "ul":
            parts.append("\n".join(f"- {i}" for i in b.get("items") or []))
        else:
            parts.append(b.get("text", ""))
    return "\n\n".join(parts)


@router.get("/content/{kind}")
async def list_pieces(kind: str, q: str | None = None, staff=Depends(require_perm("content.manage"))):
    if kind not in _PIECE_COLL:
        raise HTTPException(status_code=404, detail="Unknown content type")
    query = {"$or": [{"title": _rx(q)}, {"slug": _rx(q)}]} if q else {}
    rows = await db[_PIECE_COLL[kind]].find(query, {"_id": 0}).sort("title", 1).to_list(500)
    return {"items": rows}


@router.post("/content/{kind}")
async def create_piece(kind: str, body: PieceIn, request: Request, staff=Depends(require_perm("content.manage"))):
    if kind not in _PIECE_COLL or body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Invalid content type or status")
    slug = re.sub(r"[^a-z0-9]+", "-", (body.slug or body.title).lower()).strip("-")
    coll = db[_PIECE_COLL[kind]]
    if await coll.find_one({"slug": slug}):
        raise HTTPException(status_code=409, detail="That slug is already used.")
    doc = {k: v for k, v in body.model_dump().items() if v is not None}
    doc.update({"slug": slug, "id": slug, "admin_managed": True, "created_at": now_iso(), "updated_at": now_iso(),
                "date": now().strftime("%-d %B %Y")})
    if kind == "articles" and body.body:
        doc["sections"] = body_to_sections(body.body)
    await coll.insert_one(dict(doc))
    await audit(f"content.{kind}.created", actor=staff, request=request, target_type=kind, target_id=slug, after={"title": body.title, "status": body.status})
    doc.pop("_id", None)
    return {"item": doc}


@router.put("/content/{kind}/{slug}")
async def update_piece(kind: str, slug: str, body: PieceIn, request: Request, staff=Depends(require_perm("content.manage"))):
    if kind not in _PIECE_COLL or body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Invalid content type or status")
    coll = db[_PIECE_COLL[kind]]
    cur = await coll.find_one({"slug": slug}, {"_id": 0})
    if not cur:
        raise HTTPException(status_code=404, detail="Not found")
    upd = {k: v for k, v in body.model_dump(exclude_unset=True).items() if v is not None and k != "slug"}
    upd.update({"admin_managed": True, "updated_at": now_iso()})
    if kind == "articles" and body.body is not None and body.body.strip():
        upd["sections"] = body_to_sections(body.body)
    await coll.update_one({"slug": slug}, {"$set": upd})
    b, a = diff({k: cur.get(k) for k in ("title", "status", "summary", "image")}, {k: upd.get(k) for k in ("title", "status", "summary", "image")})
    await audit(f"content.{kind}.updated", actor=staff, request=request, target_type=kind, target_id=slug, before=b, after=a)
    return {"item": await coll.find_one({"slug": slug}, {"_id": 0})}


class FaqIn(BaseModel):
    question: str = Field(min_length=5, max_length=300)
    answer: str = Field(min_length=5, max_length=3000)
    group: str = Field(default="More questions", max_length=80)
    order: int = 0
    status: str = "DRAFT"


@router.get("/faqs")
async def list_faqs(staff=Depends(require_perm("content.manage"))):
    return {"items": await db.faqs.find({"deleted": {"$ne": True}}, {"_id": 0}).sort([("group", 1), ("order", 1)]).to_list(500)}


@router.post("/faqs")
async def create_faq(body: FaqIn, request: Request, staff=Depends(require_perm("content.manage"))):
    if body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=400, detail="Invalid status")
    doc = {"id": str(uuid.uuid4()), **body.model_dump(), "created_at": now_iso(), "updated_at": now_iso(), "updated_by": staff["email"]}
    await db.faqs.insert_one(dict(doc))
    await audit("content.faq.created", actor=staff, request=request, target_type="faq", target_id=doc["id"], after={"question": body.question, "status": body.status})
    doc.pop("_id", None)
    return {"item": doc}


@router.put("/faqs/{fid}")
async def update_faq(fid: str, body: FaqIn, request: Request, staff=Depends(require_perm("content.manage"))):
    cur = await db.faqs.find_one({"id": fid}, {"_id": 0})
    if not cur or body.status not in ("PUBLISHED", "DRAFT"):
        raise HTTPException(status_code=404, detail="FAQ not found")
    await db.faqs.update_one({"id": fid}, {"$set": {**body.model_dump(), "updated_at": now_iso(), "updated_by": staff["email"]}})
    await audit("content.faq.updated", actor=staff, request=request, target_type="faq", target_id=fid,
                before={"status": cur.get("status"), "question": cur.get("question")}, after={"status": body.status, "question": body.question})
    return {"item": await db.faqs.find_one({"id": fid}, {"_id": 0})}


@router.delete("/faqs/{fid}")
async def delete_faq(fid: str, request: Request, staff=Depends(require_perm("content.manage"))):
    res = await db.faqs.update_one({"id": fid}, {"$set": {"deleted": True, "status": "DRAFT", "updated_at": now_iso()}})
    if not res.matched_count:
        raise HTTPException(status_code=404, detail="FAQ not found")
    await audit("content.faq.deleted", actor=staff, request=request, target_type="faq", target_id=fid)
    return {"status": "ok"}


LEGAL_SLUGS = ("privacy", "terms", "shipping", "returns", "cancellation", "disclaimer")


class LegalIn(BaseModel):
    title: str = Field(min_length=3, max_length=120)
    intro: str = Field(default="", max_length=2000)
    sections: list[dict] = Field(default_factory=list)  # [{heading, body}]


@router.get("/legal")
async def list_legal(staff=Depends(require_perm("legal.manage"))):
    rows = {r["slug"]: r for r in await db.legal_pages.find({}, {"_id": 0, "versions": 0}).to_list(50)}
    return {"items": [rows.get(s, {"slug": s, "draft": None, "published": None}) for s in LEGAL_SLUGS]}


@router.get("/legal/{slug}")
async def get_legal(slug: str, staff=Depends(require_perm("legal.manage"))):
    if slug not in LEGAL_SLUGS:
        raise HTTPException(status_code=404, detail="Unknown policy")
    return {"page": await db.legal_pages.find_one({"slug": slug}, {"_id": 0}) or {"slug": slug, "draft": None, "published": None, "versions": []}}


def _clean_sections(sections: list[dict]) -> list[dict]:
    out = []
    for s in sections[:40]:
        h, b = str(s.get("heading", "")).strip()[:200], str(s.get("body", "")).strip()[:8000]
        if h or b:
            out.append({"heading": h, "body": b})
    return out


@router.put("/legal/{slug}/draft")
async def save_legal_draft(slug: str, body: LegalIn, request: Request, staff=Depends(require_perm("legal.manage"))):
    if slug not in LEGAL_SLUGS:
        raise HTTPException(status_code=404, detail="Unknown policy")
    draft = {"title": body.title.strip(), "intro": body.intro.strip(), "sections": _clean_sections(body.sections),
             "saved_at": now_iso(), "saved_by": staff["email"]}
    await db.legal_pages.update_one({"slug": slug}, {"$set": {"slug": slug, "draft": draft}}, upsert=True)
    await audit("policy.draft_saved", actor=staff, request=request, target_type="policy", target_id=slug)
    return {"draft": draft}


@router.post("/legal/{slug}/publish")
async def publish_legal(slug: str, request: Request, staff=Depends(require_perm("legal.manage"))):
    page = await db.legal_pages.find_one({"slug": slug}, {"_id": 0})
    if not page or not page.get("draft"):
        raise HTTPException(status_code=400, detail="Save a draft before publishing.")
    pub = {**page["draft"], "published_at": now_iso(), "published_by": staff["email"]}
    await db.legal_pages.update_one({"slug": slug}, {"$set": {"published": pub},
                                                     "$push": {"versions": {"$each": [pub], "$slice": -20}}})
    await audit("policy.published", actor=staff, request=request, target_type="policy", target_id=slug,
                before={"title": (page.get("published") or {}).get("title"), "published_at": (page.get("published") or {}).get("published_at")},
                after={"title": pub["title"], "published_at": pub["published_at"]})
    return {"published": pub}


@router.post("/legal/{slug}/unpublish")
async def unpublish_legal(slug: str, request: Request, staff=Depends(require_perm("legal.manage"))):
    await db.legal_pages.update_one({"slug": slug}, {"$set": {"published": None}})
    await audit("policy.unpublished", actor=staff, request=request, target_type="policy", target_id=slug)
    return {"status": "ok"}


# ============================= SETTINGS (read-only security posture) =============================
@router.get("/settings/security")
async def security_settings(staff=Depends(require_perm("settings.manage"))):
    from studio_security import IDLE_MINUTES, ABSOLUTE_HOURS, MAX_FAILED_LOGINS, LOCKOUT_MINUTES
    return {"session_idle_minutes": IDLE_MINUTES, "session_absolute_hours": ABSOLUTE_HOURS,
            "max_failed_logins": MAX_FAILED_LOGINS, "lockout_minutes": LOCKOUT_MINUTES,
            "mfa_required": True, "refund_dual_approval_threshold": DUAL_THRESHOLD,
            "razorpay_configured": bool(_razorpay_keys()),
            "razorpay_webhook_configured": bool(os.environ.get("RAZORPAY_WEBHOOK_SECRET")),
            "cors_origins": [o for o in os.environ.get("CORS_ORIGINS", "").split(",") if o],
            "note": "These values come from server environment variables and cannot be changed from the Admin Studio."}


# ============================= PUBLIC (storefront) content reads =============================
public_router = APIRouter(prefix="/api/content")


@public_router.get("/faqs")
async def public_faqs():
    rows = await db.faqs.find({"status": "PUBLISHED", "deleted": {"$ne": True}},
                              {"_id": 0, "id": 1, "question": 1, "answer": 1, "group": 1, "order": 1}).sort([("group", 1), ("order", 1)]).to_list(300)
    return {"items": rows}


@public_router.get("/legal/{slug}")
async def public_legal(slug: str):
    page = await db.legal_pages.find_one({"slug": slug}, {"_id": 0, "published": 1})
    if not page or not page.get("published"):
        raise HTTPException(status_code=404, detail="No published override")
    p = page["published"]
    return {"title": p["title"], "intro": p.get("intro", ""), "sections": p.get("sections", []), "published_at": p.get("published_at")}


# ============================= TRUST MARKS (FSSAI / ISO) =============================
TRUST_KEYS = {
    "fssai": {"label": "FSSAI", "title": "FSSAI Licensed", "subtitle": "Food Safety and Standards Authority of India"},
    "iso22000": {"label": "ISO 22000", "title": "ISO 22000", "subtitle": "Food Safety Management System"},
    "iso9001": {"label": "ISO 9001", "title": "ISO 9001", "subtitle": "Quality Management System (QMS)"},
}
_LOGO_MAGIC = {"png": [b"\x89PNG\r\n\x1a\n"], "jpg": [b"\xff\xd8\xff"], "jpeg": [b"\xff\xd8\xff"], "webp": [b"RIFF"]}


async def _trust_marks() -> dict:
    doc = await db.app_config.find_one({"key": "trust_marks"}, {"_id": 0}) or {}
    saved = doc.get("value") or {}
    out = {}
    for k, meta in TRUST_KEYS.items():
        v = saved.get(k) or {}
        num = v.get("number", "")
        until = v.get("valid_until", "")
        out[k] = {**meta, "number": num, "logo_url": v.get("logo_url", ""), "valid_until": until,
                  "enabled": v.get("enabled", True), "updated_at": v.get("updated_at"), "updated_by": v.get("updated_by"),
                  # demo/sample until a real number is recorded; expired certificates are treated the same way
                  "placeholder": not num or num.upper() in DEMO_TRUST_NUMBERS,
                  "expired": bool(until) and until < now().strftime("%Y-%m-%d")}
    return out


DEMO_TRUST_NUMBERS = {"10026XXXXXXXXX", "IN-22000-1234"}


def is_preview_host(host: str) -> bool:
    # host comes from X-Forwarded-Host, which the platform ingress overwrites (client values are replaced)
    # On the VPS (APP_ENV=production) this is always False: a spoofed Host/X-Forwarded-Host
    # header can never switch production into preview behaviour.
    if os.environ.get("APP_ENV", "").lower() == "production":
        return False
    host = (host or "").split(":")[0].lower()
    return host.endswith(".preview.emergentagent.com") or host in ("localhost", "127.0.0.1")


class TrustMarkIn(BaseModel):
    number: str = Field(default="", max_length=40)
    valid_until: str = Field(default="", max_length=10)
    enabled: bool = True


@router.get("/trust-marks")
async def get_trust_marks(staff=Depends(require_perm("documents.manage", "legal.manage"))):
    return {"marks": await _trust_marks()}


@router.put("/trust-marks/{key}")
async def update_trust_mark(key: str, body: TrustMarkIn, request: Request, staff=Depends(require_perm("documents.manage", "legal.manage"))):
    if key not in TRUST_KEYS:
        raise HTTPException(status_code=404, detail="Unknown mark")
    num = body.number.strip().upper()
    if key == "fssai" and num and not re.fullmatch(r"\d{14}", num):
        raise HTTPException(status_code=400, detail="An FSSAI licence number has exactly 14 digits.")
    if num and not re.fullmatch(r"[A-Z0-9/\-\s]{4,40}", num):
        raise HTTPException(status_code=400, detail="Use 4–40 letters, digits, spaces, / or - only.")
    if body.valid_until and not re.fullmatch(r"\d{4}-\d{2}-\d{2}", body.valid_until):
        raise HTTPException(status_code=400, detail="Valid-until must be a date.")
    before = (await _trust_marks())[key]
    upd = {f"value.{key}.number": num, f"value.{key}.valid_until": body.valid_until, f"value.{key}.enabled": body.enabled,
           f"value.{key}.updated_at": now_iso(), f"value.{key}.updated_by": staff["email"]}
    await db.app_config.update_one({"key": "trust_marks"}, {"$set": upd}, upsert=True)
    after = (await _trust_marks())[key]
    await audit("trust_mark.updated", actor=staff, request=request, target_type="trust_mark", target_id=key,
                before={k: before[k] for k in ("number", "valid_until", "enabled")}, after={k: after[k] for k in ("number", "valid_until", "enabled")})
    return {"mark": after}


@router.post("/trust-marks/{key}/logo")
async def upload_trust_logo(key: str, request: Request, file: UploadFile = File(...), staff=Depends(require_perm("documents.manage", "legal.manage"))):
    if key not in TRUST_KEYS:
        raise HTTPException(status_code=404, detail="Unknown mark")
    data = await file.read()
    ext = validate_upload(file.filename, data, _LOGO_MAGIC, 2)
    path = f"{storage.APP_NAME}/trust/{key}-{uuid.uuid4().hex[:8]}.{ext}"
    try:
        res = await asyncio.to_thread(storage.put_object, path, data, _DOC_MIME[ext])
    except Exception:
        raise HTTPException(status_code=503, detail="Could not store the logo right now. Please try again.")
    url = f"/api/files/{res.get('path', path)}"
    await db.app_config.update_one({"key": "trust_marks"}, {"$set": {f"value.{key}.logo_url": url, f"value.{key}.updated_at": now_iso(),
                                                                     f"value.{key}.updated_by": staff["email"]}}, upsert=True)
    await audit("trust_mark.logo_uploaded", actor=staff, request=request, target_type="trust_mark", target_id=key, after={"logo_url": url})
    return {"mark": (await _trust_marks())[key]}


@router.delete("/trust-marks/{key}/logo")
async def remove_trust_logo(key: str, request: Request, staff=Depends(require_perm("documents.manage", "legal.manage"))):
    if key not in TRUST_KEYS:
        raise HTTPException(status_code=404, detail="Unknown mark")
    await db.app_config.update_one({"key": "trust_marks"}, {"$set": {f"value.{key}.logo_url": ""}}, upsert=True)
    await audit("trust_mark.logo_removed", actor=staff, request=request, target_type="trust_mark", target_id=key)
    return {"mark": (await _trust_marks())[key]}


@public_router.get("/trust-marks")
async def public_trust_marks(request: Request):
    """Enabled marks with a real, unexpired number. Placeholder (demo) marks are only returned to preview hosts,
    flagged `placeholder` so the storefront labels them as samples — never on the production domain."""
    marks = await _trust_marks()
    host = request.headers.get("x-forwarded-host") or request.headers.get("host") or ""
    preview = is_preview_host(host)
    return {"marks": [{"key": k, "title": v["title"], "subtitle": v["subtitle"], "number": "" if v["placeholder"] else v["number"], "logo_url": v["logo_url"],
                       "placeholder": v["placeholder"] or v["expired"]}
                      for k, v in marks.items() if v["enabled"] and (preview or not (v["placeholder"] or v["expired"]))], "preview": preview}
