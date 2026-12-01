"""AaharNest Coins — ledger-based loyalty wallet.

Ledger (`coin_ledger`) is append-only; every entry has a unique idempotency key.
`coin_wallets.balance` is a projection updated with atomic $inc; redemption uses a
conditional update (balance >= n) so concurrent checkouts can't overspend.
Rules (launch defaults, admin-configurable in app_config `coins`):
  earn = floor(eligible_item_spend × earn_pct% ÷ coin_value)   (2% at ₹0.10/coin → 0.2 coins per ₹)
  eligible_item_spend = item line total after item/deal discounts, minus the item's
  pro-rata share of coins redeemed on the order; shipping, tax and donations excluded.
  redeem cap = max_redeem_pct% of product subtotal; min_redeem coins; no cash-out/transfer.
Lifecycle: order placed → EARN_PENDING per item; DELIVERED → EARN_CREDIT (once);
CANCELLED → pending voided + REDEEM_REFUND; REFUNDED/returned → EARN_REVERSAL for
credited items (balance may go negative; recovered from future earnings) + REDEEM_REFUND.
Partial refund completed (Studio refunds) → per returned item: EARN_REVERSAL (if credited) or
EARN_PENDING_REDUCTION (if still pending; shrinks the later credit), plus the refund-amount share
of redeemed coins as REDEEM_REFUND. Full refund/cancel later only takes the remainder.
Historical entries keep the rule snapshot they were created with.
"""
import math
import uuid

from pymongo.errors import DuplicateKeyError

from db import db
from studio_security import now_iso

DEFAULTS = {"enabled": True, "earn_pct": 2.0, "coin_value": 0.10, "max_redeem_pct": 10.0, "min_redeem": 10,
            "expiry_days": 0, "excluded_categories": []}
CREDIT_TYPES = ("EARN_CREDIT", "REDEEM", "REDEEM_REFUND", "EARN_REVERSAL", "EXPIRY", "ADMIN_ADJUSTMENT")


async def config() -> dict:
    doc = await db.app_config.find_one({"key": "coins"}, {"_id": 0}) or {}
    return {**DEFAULTS, **(doc.get("value") or {})}


def earn_for(amount: float, cfg: dict) -> int:
    if not cfg["enabled"] or amount <= 0:
        return 0
    return int(math.floor(amount * cfg["earn_pct"] / 100 / cfg["coin_value"] + 1e-9))


async def ensure_indexes():
    await db.coin_ledger.create_index("idem", unique=True)
    await db.coin_ledger.create_index([("user_id", 1), ("at", -1)])
    await db.coin_wallets.create_index("user_id", unique=True)


async def _entry(user_id: str, typ: str, coins: int, idem: str, *, order=None, item=None, item_idx=None, parent=None,
                 status="POSTED", reason="", actor="system", cfg=None) -> bool:
    """Insert one immutable ledger row; returns False if this idempotency key already exists."""
    try:
        await db.coin_ledger.insert_one({"id": uuid.uuid4().hex, "user_id": user_id, "type": typ, "coins": int(coins), "status": status,
                                         "order_number": order, "item": item, "item_idx": item_idx, "parent": parent,
                                         "idem": idem, "reason": reason, "actor": actor,
                                         "rules": {k: (cfg or {}).get(k) for k in ("earn_pct", "coin_value")} if cfg else None, "at": now_iso()})
        return True
    except DuplicateKeyError:
        return False


async def _apply(user_id: str, delta: int):
    await db.coin_wallets.update_one({"user_id": user_id}, {"$inc": {"balance": int(delta)}, "$setOnInsert": {"created_at": now_iso()}}, upsert=True)


async def balance(user_id: str) -> int:
    w = await db.coin_wallets.find_one({"user_id": user_id}, {"_id": 0, "balance": 1})
    return int((w or {}).get("balance", 0))


async def quote(user_id: str, product_subtotal: float) -> dict:
    cfg = await config()
    bal = await balance(user_id)
    cap = int(math.floor(product_subtotal * cfg["max_redeem_pct"] / 100 / cfg["coin_value"]))
    usable = min(max(bal, 0), cap) if cfg["enabled"] else 0
    if usable < cfg["min_redeem"]:
        usable = 0
    return {"enabled": cfg["enabled"], "balance": bal, "max_redeemable": usable, "coin_value": cfg["coin_value"],
            "discount": round(usable * cfg["coin_value"], 2), "min_redeem": cfg["min_redeem"], "max_redeem_pct": cfg["max_redeem_pct"]}


async def redeem(user_id: str, order_number: str, coins: int) -> bool:
    """Atomically take coins (fails if the balance moved below n meanwhile)."""
    if coins <= 0:
        return True
    res = await db.coin_wallets.update_one({"user_id": user_id, "balance": {"$gte": coins}}, {"$inc": {"balance": -coins}})
    if not res.modified_count:
        return False
    if not await _entry(user_id, "REDEEM", -coins, f"redeem:{order_number}", order=order_number):
        await _apply(user_id, coins)  # duplicate attempt → give back
    return True


async def record_pending(order: dict):
    """Estimated rewards per item, shown as pending until delivery."""
    cfg = await config()
    excluded = set(cfg.get("excluded_categories") or [])
    redeemed_rs = float(order.get("coins_discount") or 0)
    sub = float(order.get("product_subtotal") or 0) or 1
    for i, it in enumerate(order["items"]):
        if it.get("category") in excluded:
            continue
        spend = it["line_total"] - redeemed_rs * it["line_total"] / sub
        n = earn_for(spend, cfg)
        if n > 0:
            await _entry(order["user_id"], "EARN_PENDING", n, f"pending:{order['order_number']}:{i}", order=order["order_number"],
                         item=it.get("slug"), status="PENDING", cfg=cfg)


def _idx(p: dict) -> int:
    return int(p["idem"].rsplit(":", 1)[1])


async def _taken_back(num: str, i: int) -> int:
    """Coins of item i already clawed back by partial returns (reversals of credited + reductions of pending)."""
    rows = await db.coin_ledger.find({"order_number": num, "item_idx": i, "type": {"$in": ["EARN_REVERSAL", "EARN_PENDING_REDUCTION"]}},
                                     {"_id": 0, "coins": 1}).to_list(200)
    return -sum(r["coins"] for r in rows)


async def _redeem_refunded(num: str) -> int:
    rows = await db.coin_ledger.find({"order_number": num, "type": "REDEEM_REFUND"}, {"_id": 0, "coins": 1}).to_list(200)
    return sum(r["coins"] for r in rows)


async def on_status(order: dict, status: str, actor: str = "system"):
    uid, num = order.get("user_id"), order["order_number"]
    if not uid:
        return
    pend = await db.coin_ledger.find({"order_number": num, "type": "EARN_PENDING"}, {"_id": 0}).to_list(200)
    if status == "DELIVERED":
        for p in pend:
            if p["status"] != "PENDING":
                continue
            n = p["coins"] - await _taken_back(num, _idx(p))  # partial returns before delivery shrink the credit
            if n > 0 and await _entry(uid, "EARN_CREDIT", n, f"credit:{p['idem']}", order=num, item=p["item"], actor=actor):
                await _apply(uid, n)
            await db.coin_ledger.update_one({"idem": p["idem"]}, {"$set": {"status": "CREDITED" if n > 0 else "REVERSED"}})
            await db.coin_ledger.update_many({"parent": p["idem"], "status": "ACTIVE"}, {"$set": {"status": "APPLIED"}})
    elif status in ("CANCELLED", "REFUNDED"):
        for p in pend:
            if p["status"] == "PENDING":
                await db.coin_ledger.update_one({"idem": p["idem"]}, {"$set": {"status": "VOID"}})
                await db.coin_ledger.update_many({"parent": p["idem"], "status": "ACTIVE"}, {"$set": {"status": "APPLIED"}})
            elif p["status"] == "CREDITED" and status == "REFUNDED":
                n = p["coins"] - await _taken_back(num, _idx(p))
                if n > 0 and await _entry(uid, "EARN_REVERSAL", -n, f"reverse:{p['idem']}", order=num, item=p["item"], actor=actor,
                                          reason="Item returned/refunded — may take the balance below zero; recovered from future earnings"):
                    await _apply(uid, -n)
                await db.coin_ledger.update_one({"idem": p["idem"]}, {"$set": {"status": "REVERSED"}})
        left = int(order.get("coins_redeemed") or 0) - await _redeem_refunded(num)
        if left > 0 and await _entry(uid, "REDEEM_REFUND", left, f"redeem-refund:{num}", order=num, actor=actor, reason=f"Order {status.lower()}"):
            await _apply(uid, left)


async def on_partial_refund(order: dict, refund: dict, actor: str = "system"):
    """A completed refund for part of an order: claw back coins earned on the returned items and
    return the matching share of coins used at checkout. Idempotent per refund id.
    With `refund.items` ([{index, qty}]) the returned items are exact; otherwise the refund amount's
    share of the order total is applied to every item."""
    uid, num, rid = order.get("user_id"), order["order_number"], refund["id"]
    if not uid:
        return
    items = order.get("items") or []
    gt = float(order.get("grand_total") or 0) or 1
    frac_amt = min(1.0, float(refund.get("amount") or 0) / gt)
    lines = refund.get("items") or []
    fr = {int(l["index"]): min(1.0, int(l["qty"]) / max(int(items[int(l["index"])].get("qty") or 1), 1))
          for l in lines if 0 <= int(l["index"]) < len(items)} if lines else {i: frac_amt for i in range(len(items))}
    why = f"Partial return/refund {refund.get('refund_number', '')}".strip()
    for i, f in fr.items():
        p = await db.coin_ledger.find_one({"idem": f"pending:{num}:{i}"}, {"_id": 0})
        if not p or p["status"] not in ("PENDING", "CREDITED"):
            continue
        n = min(int(math.floor(p["coins"] * f + 1e-9)), p["coins"] - await _taken_back(num, i))
        if n <= 0:
            continue
        if p["status"] == "CREDITED":
            if await _entry(uid, "EARN_REVERSAL", -n, f"reverse:{rid}:{i}", order=num, item=p["item"], item_idx=i, actor=actor,
                            reason=f"{why} — may take the balance below zero; recovered from future earnings"):
                await _apply(uid, -n)
        else:  # not yet delivered → shrink the pending reward (no balance change)
            await _entry(uid, "EARN_PENDING_REDUCTION", -n, f"reduce:{rid}:{i}", order=num, item=p["item"], item_idx=i,
                         status="ACTIVE", parent=p["idem"], actor=actor, reason=why)
    used = int(order.get("coins_redeemed") or 0)
    back = min(int(math.floor(used * frac_amt + 1e-9)), used - await _redeem_refunded(num))
    if back > 0 and await _entry(uid, "REDEEM_REFUND", back, f"redeem-refund:{rid}", order=num, actor=actor, reason=why):
        await _apply(uid, back)


async def wallet(user_id: str) -> dict:
    rows = await db.coin_ledger.find({"user_id": user_id}, {"_id": 0, "idem": 0, "user_id": 0}).sort("at", -1).to_list(300)
    earned = sum(r["coins"] for r in rows if r["type"] == "EARN_CREDIT")
    redeemed = -sum(r["coins"] for r in rows if r["type"] == "REDEEM") - sum(r["coins"] for r in rows if r["type"] == "REDEEM_REFUND")
    pending = sum(r["coins"] for r in rows if (r["type"] == "EARN_PENDING" and r["status"] == "PENDING")
                  or (r["type"] == "EARN_PENDING_REDUCTION" and r["status"] == "ACTIVE"))
    cfg = await config()
    return {"balance": await balance(user_id), "pending": pending, "lifetime_earned": earned, "lifetime_redeemed": max(redeemed, 0),
            "coin_value": cfg["coin_value"], "enabled": cfg["enabled"], "expiry_days": cfg["expiry_days"], "transactions": rows}


async def ledger_sum(user_id: str) -> int:
    rows = await db.coin_ledger.aggregate([{"$match": {"user_id": user_id, "type": {"$in": list(CREDIT_TYPES)}}},
                                           {"$group": {"_id": None, "s": {"$sum": "$coins"}}}]).to_list(1)
    return int(rows[0]["s"]) if rows else 0


async def adjust(user_id: str, coins: int, reason: str, actor: str) -> None:
    await _entry(user_id, "ADMIN_ADJUSTMENT", coins, f"adj:{uuid.uuid4().hex}", reason=reason, actor=actor)
    await _apply(user_id, coins)
