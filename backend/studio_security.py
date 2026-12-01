"""Admin Studio security core: staff roles/permissions, staff sessions, CSRF,
password policy, TOTP MFA, step-up confirmation and the append-only audit trail.

Staff accounts live in `db.staff` — fully separate from customer `db.users`, so a
customer session can never satisfy an admin check.
"""
import os
import re
import hashlib
import secrets
import logging
from datetime import datetime, timezone, timedelta

import pyotp
from cryptography.fernet import Fernet, InvalidToken
from fastapi import Request, HTTPException

from db import db
from security import hash_password, verify_password, client_ip

logger = logging.getLogger("aaharnest.studio")

STUDIO_COOKIE = "an_studio"
IDLE_MINUTES = int(os.environ.get("STUDIO_IDLE_MINUTES", "30"))
ABSOLUTE_HOURS = int(os.environ.get("STUDIO_ABSOLUTE_HOURS", "12"))
MAX_FAILED_LOGINS = 5
LOCKOUT_MINUTES = 15
STAGES = ("password_change", "mfa_setup", "mfa", "full")

# ----------------------------- roles & permissions -----------------------------
PERMISSIONS = {
    "dashboard.view": "View the overview dashboard",
    "finance.view": "View revenue and sales figures",
    "products.manage": "Products, categories, pricing and product images",
    "inventory.manage": "Stock counts, SKUs and out-of-stock overrides",
    "deals.manage": "Today's Deals and Combo Boxes",
    "orders.view": "Look up orders",
    "orders.manage": "Change order, fulfilment and delivery status",
    "customers.view": "See full customer contact details",
    "refunds.view": "View refund and return requests",
    "refunds.manage": "Create, verify and initiate refunds",
    "refunds.approve": "Approve refunds as second authoriser",
    "support.manage": "Support tickets, replies and notes",
    "chatbot.manage": "Review AI chatbot conversations and escalate",
    "reviews.manage": "Moderate customer reviews",
    "content.manage": "Homepage banners, recipes, articles, FAQs, promotions",
    "documents.manage": "Organic certifications and supplier documents",
    "grievances.manage": "Grievance redressal records",
    "legal.manage": "Legal and policy pages",
    "staff.manage": "Create staff and assign roles",
    "audit.view": "Read the audit log",
    "settings.manage": "Integrations and studio settings",
    "seo.manage": "Google Growth & SEO Studio: Google integrations, SEO metadata, feeds and audits",
}

ROLES = {
    "super_admin": {"label": "Super Admin", "perms": list(PERMISSIONS)},
    "product_manager": {"label": "Product Manager", "perms": [
        "dashboard.view", "products.manage", "inventory.manage", "deals.manage", "documents.manage"]},
    "order_manager": {"label": "Order Manager", "perms": [
        "dashboard.view", "orders.view", "orders.manage", "customers.view"]},
    "customer_support": {"label": "Customer Support", "perms": [
        "dashboard.view", "support.manage", "chatbot.manage", "orders.view", "reviews.manage", "refunds.view"]},
    "refund_manager": {"label": "Refund Manager", "perms": [
        "dashboard.view", "refunds.view", "refunds.manage", "refunds.approve", "orders.view", "finance.view"]},
    "content_manager": {"label": "Content Manager", "perms": [
        "dashboard.view", "content.manage", "deals.manage", "reviews.manage", "seo.manage"]},
    "compliance_manager": {"label": "Compliance Manager", "perms": [
        "dashboard.view", "documents.manage", "grievances.manage", "legal.manage", "audit.view"]},
}


def perms_for(roles: list[str]) -> set[str]:
    out: set[str] = set()
    for r in roles or []:
        out.update(ROLES.get(r, {}).get("perms", []))
    return out


# ----------------------------- helpers -----------------------------
def now() -> datetime:
    return datetime.now(timezone.utc)


def now_iso() -> str:
    return now().isoformat()


def _aware(dt):
    if isinstance(dt, str):
        dt = datetime.fromisoformat(dt)
    if dt is not None and dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt


def hash_token(token: str) -> str:
    return hashlib.sha256(token.encode()).hexdigest()


def _fernet() -> Fernet:
    key = os.environ.get("STUDIO_SECRET_KEY")
    if not key:
        raise RuntimeError("STUDIO_SECRET_KEY is not configured")
    return Fernet(key.encode())


def encrypt_secret(s: str) -> str:
    return _fernet().encrypt(s.encode()).decode()


def decrypt_secret(s: str) -> str:
    try:
        return _fernet().decrypt(s.encode()).decode()
    except InvalidToken:
        raise HTTPException(status_code=500, detail="MFA secret could not be read.")


def public_staff(s: dict) -> dict:
    return {
        "id": s["id"], "email": s["email"], "name": s.get("name"), "roles": s.get("roles", []),
        "role_labels": [ROLES[r]["label"] for r in s.get("roles", []) if r in ROLES],
        "permissions": sorted(perms_for(s.get("roles", []))),
        "status": s.get("status", "ACTIVE"), "mfa_enabled": bool(s.get("mfa_enabled")),
        "last_login_at": s.get("last_login_at"), "created_at": s.get("created_at"),
        "recovery_codes_left": len(s.get("recovery_codes") or []),
    }


# ----------------------------- password policy -----------------------------
def password_problems(pw: str, email: str = "") -> list[str]:
    probs = []
    if len(pw) < 12:
        probs.append("at least 12 characters")
    if not re.search(r"[a-z]", pw):
        probs.append("a lowercase letter")
    if not re.search(r"[A-Z]", pw):
        probs.append("an uppercase letter")
    if not re.search(r"[0-9]", pw):
        probs.append("a number")
    if not re.search(r"[^A-Za-z0-9]", pw):
        probs.append("a symbol")
    local = (email or "").split("@")[0].lower()
    if local and len(local) >= 4 and local in pw.lower():
        probs.append("not contain your email name")
    if pw.lower() in {"password123!", "aaharnest@123", "admin@12345678"}:
        probs.append("not be a common password")
    return probs


def assert_strong(pw: str, email: str = ""):
    probs = password_problems(pw, email)
    if probs:
        raise HTTPException(status_code=400, detail="Password must have " + ", ".join(probs) + ".")


# ----------------------------- TOTP -----------------------------
def verify_totp(staff: dict, code: str) -> bool:
    if not staff.get("mfa_secret_enc") or not code:
        return False
    code = re.sub(r"\s", "", code)
    totp = pyotp.TOTP(decrypt_secret(staff["mfa_secret_enc"]))
    return bool(totp.verify(code, valid_window=1))


async def consume_totp(staff: dict, code: str) -> bool:
    """Verify a TOTP code and block its reuse within its validity window."""
    code = re.sub(r"\s", "", code or "")
    if not verify_totp(staff, code):
        return False
    h = hash_token(f"{staff['id']}:{code}")
    res = await db.staff.update_one({"id": staff["id"], "mfa_used_codes": {"$ne": h}},
                                    {"$push": {"mfa_used_codes": {"$each": [h], "$slice": -10}}})
    return res.modified_count == 1


async def consume_recovery_code(staff: dict, code: str) -> bool:
    code = (code or "").strip().upper()
    for h in staff.get("recovery_codes") or []:
        if verify_password(h, code):
            await db.staff.update_one({"id": staff["id"]}, {"$pull": {"recovery_codes": h}})
            return True
    return False


def new_recovery_codes() -> tuple[list[str], list[str]]:
    plain = [f"{secrets.token_hex(2).upper()}-{secrets.token_hex(2).upper()}-{secrets.token_hex(2).upper()}" for _ in range(10)]
    return plain, [hash_password(c) for c in plain]


# ----------------------------- audit trail -----------------------------
_SENSITIVE = re.compile(r"pass|token|otp|secret|code|card|cvv|csrf|session|recovery", re.I)


def sanitize(v, depth=0):
    if depth > 4:
        return "…"
    if isinstance(v, dict):
        return {k: ("[redacted]" if _SENSITIVE.search(str(k)) else sanitize(x, depth + 1))
                for k, x in v.items() if k != "_id"}
    if isinstance(v, list):
        return [sanitize(x, depth + 1) for x in v[:50]]
    if isinstance(v, str) and len(v) > 500:
        return v[:500] + "…"
    if isinstance(v, datetime):
        return v.isoformat()
    return v


async def audit(action: str, *, actor: dict | None = None, request: Request | None = None,
                target_type: str = "", target_id: str = "", before=None, after=None,
                meta=None, outcome: str = "success"):
    """Append one audit event. Each record chains the previous record's hash, so a
    deleted or edited row is detectable. There is no API to update or delete events."""
    try:
        last = await db.audit_logs.find({}, {"_id": 0, "hash": 1}).sort("seq", -1).limit(1).to_list(1)
        prev = last[0]["hash"] if last else ""
        seq_doc = await db.app_config.find_one_and_update(
            {"key": "audit_seq"}, {"$inc": {"value": 1}}, upsert=True, return_document=True)
        seq = int((seq_doc or {}).get("value", 1))
        rec = {
            "id": secrets.token_hex(12), "seq": seq, "at": now_iso(), "action": action, "outcome": outcome,
            "actor_id": (actor or {}).get("id"), "actor_email": (actor or {}).get("email"),
            "actor_roles": (actor or {}).get("roles", []),
            "target_type": target_type, "target_id": str(target_id or ""),
            "before": sanitize(before) if before is not None else None,
            "after": sanitize(after) if after is not None else None,
            "meta": sanitize(meta) if meta is not None else None,
            "ip": client_ip(request) if request else None,
            "user_agent": (request.headers.get("user-agent", "")[:200] if request else None),
            "prev_hash": prev,
        }
        rec["hash"] = hashlib.sha256((prev + repr(sorted((k, str(v)) for k, v in rec.items()))).encode()).hexdigest()
        await db.audit_logs.insert_one(rec)
    except Exception as e:  # auditing must never break the operation, but must be visible
        logger.error(f"AUDIT WRITE FAILED for {action}: {e}")


def diff(before: dict | None, after: dict | None) -> tuple[dict, dict]:
    before, after = before or {}, after or {}
    keys = {k for k in set(before) | set(after) if before.get(k) != after.get(k)}
    return {k: before.get(k) for k in keys}, {k: after.get(k) for k in keys}


# ----------------------------- sessions -----------------------------
def set_studio_cookie(response, token: str):
    response.set_cookie(STUDIO_COOKIE, token, httponly=True, secure=True, samesite="strict", path="/api")


def clear_studio_cookie(response):
    response.delete_cookie(STUDIO_COOKIE, path="/api", secure=True, httponly=True, samesite="strict")


async def create_staff_session(staff: dict, stage: str, request: Request) -> tuple[str, dict]:
    token = secrets.token_urlsafe(32)
    t = now()
    sess = {
        "id": secrets.token_hex(10), "token_hash": hash_token(token), "staff_id": staff["id"],
        "stage": stage, "csrf": secrets.token_urlsafe(24), "created_at": t.isoformat(),
        "last_seen_at": t.isoformat(), "expires_at": t + timedelta(hours=ABSOLUTE_HOURS),
        "ip": client_ip(request), "user_agent": request.headers.get("user-agent", "")[:200],
        "mfa_attempts": 0,
    }
    await db.staff_sessions.insert_one(dict(sess))
    return token, sess


async def load_session(request: Request) -> dict | None:
    token = request.cookies.get(STUDIO_COOKIE)
    if not token:
        return None
    sess = await db.staff_sessions.find_one({"token_hash": hash_token(token)}, {"_id": 0})
    if not sess:
        return None
    t = now()
    if _aware(sess["expires_at"]) < t or _aware(sess["last_seen_at"]) < t - timedelta(minutes=IDLE_MINUTES):
        await db.staff_sessions.delete_one({"id": sess["id"]})
        return None
    if _aware(sess["last_seen_at"]) < t - timedelta(seconds=30):
        await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"last_seen_at": t.isoformat()}})
    return sess


def check_studio_csrf(request: Request, sess: dict):
    if request.method in ("GET", "HEAD", "OPTIONS"):
        return
    header = request.headers.get("X-Studio-CSRF")
    if not header or not secrets.compare_digest(header, sess.get("csrf", "")):
        raise HTTPException(status_code=403, detail="Invalid or missing studio security token. Reload the Admin Studio.")


async def session_and_staff(request: Request, stages: tuple[str, ...] = ("full",)) -> tuple[dict, dict]:
    sess = await load_session(request)
    if not sess:
        raise HTTPException(status_code=401, detail="Your Admin Studio session has ended. Please sign in again.")
    if sess["stage"] not in stages:
        raise HTTPException(status_code=403, detail=f"Complete sign-in first ({sess['stage']}).")
    check_studio_csrf(request, sess)
    staff = await db.staff.find_one({"id": sess["staff_id"]}, {"_id": 0})
    if not staff or staff.get("status") != "ACTIVE":
        await db.staff_sessions.delete_one({"id": sess["id"]})
        raise HTTPException(status_code=401, detail="This staff account is not active.")
    staff["_session_id"] = sess["id"]
    staff["_perms"] = perms_for(staff.get("roles", []))
    return sess, staff


def require_perm(*perms: str):
    """FastAPI dependency: a fully signed-in (password + MFA) staff member holding ANY of `perms`."""
    async def dep(request: Request):
        _, staff = await session_and_staff(request)
        if perms and not (staff["_perms"] & set(perms)):
            await audit("access.denied", actor=staff, request=request, target_type="endpoint",
                        target_id=f"{request.method} {request.url.path}", outcome="denied",
                        meta={"required": list(perms)})
            raise HTTPException(status_code=403, detail="You don't have permission for this action.")
        return staff
    return dep


def has(staff: dict, perm: str) -> bool:
    return perm in staff.get("_perms", set())


async def step_up(staff: dict, code: str | None, request: Request, action: str):
    """Sensitive financial actions require a fresh authenticator code."""
    fresh = await db.staff.find_one({"id": staff["id"]}, {"_id": 0})
    if not code or not await consume_totp(fresh, code):
        await audit("stepup.failed", actor=staff, request=request, meta={"for": action}, outcome="failure")
        raise HTTPException(status_code=403, detail="Enter a valid authenticator code to confirm this action.")


# ----------------------------- legacy /api/admin/* gate -----------------------------
# The pre-existing admin endpoints (routes.py, admin_routes.py, reviews.py, growth.py,
# support_bot.py) all depend on security.get_admin_user. That now delegates here, so
# every one of them requires a studio session + MFA + the permission below.
_LEGACY_RULES = [
    (r"^/api/admin/products/[^/]+/flags$", "products.manage", "product.flags"),
    (r"^/api/admin/products", "products.manage", "product"),
    (r"^/api/admin/upload-image$", "products.manage|content.manage|documents.manage", "media.upload"),
    (r"^/api/admin/inventory", "inventory.manage", "inventory"),
    (r"^/api/admin/(deals|combos)", "deals.manage", "deal"),
    (r"^/api/admin/orders/[^/]+/invoice$", "orders.view|refunds.view", "order.invoice"),
    (r"^/api/admin/orders", "orders.view|orders.manage", "order"),
    (r"^/api/admin/campaigns", "content.manage", "campaign"),
    (r"^/api/admin/tickets", "support.manage", "ticket"),
    (r"^/api/admin/reviews", "reviews.manage", "review"),
    (r"^/api/admin/(site-integrations|traffic)", "settings.manage", "settings"),
    (r"^/api/admin/stats$", "dashboard.view", "stats"),
]
_WRITE_OVERRIDE = {"order": "orders.manage"}


async def _legacy_snapshot(resource: str, path: str) -> tuple[str, dict | None]:
    parts = path.rstrip("/").split("/")
    key = parts[4] if len(parts) > 4 else ""
    fields = {"_id": 0, "slug": 1, "name": 1, "price": 1, "mrp": 1, "stock": 1, "status": 1, "sku": 1,
              "out_of_stock": 1, "is_todays_deal": 1, "deal_price": 1, "deal_visible": 1, "featured": 1,
              "top_seller_rank": 1, "low_stock_threshold": 1, "category": 1, "image": 1}
    if resource in ("product", "product.flags", "inventory", "deal") and key and key not in ("reorder", "preview"):
        return key, await db.products.find_one({"slug": key}, fields)
    if resource == "order" and key:
        return key, await db.orders.find_one({"order_number": key}, {"_id": 0, "order_number": 1, "status": 1})
    if resource == "campaign" and key:
        return key, await db.campaigns.find_one({"campaign_slug": key}, {"_id": 0, "status": 1, "discount_value": 1, "campaign_name": 1})
    if resource == "ticket" and key:
        return key, await db.support_tickets.find_one({"ticket_number": key.upper()}, {"_id": 0, "status": 1})
    return key, None


async def legacy_admin_gate(request: Request) -> dict:
    path, method = request.url.path, request.method
    perm, resource = "*", "admin"
    for rx, p, res in _LEGACY_RULES:
        if re.match(rx, path):
            perm, resource = p, res
            break
    if method not in ("GET", "HEAD") and resource in _WRITE_OVERRIDE:
        perm = _WRITE_OVERRIDE[resource]
    needed = set(perm.split("|")) if perm != "*" else {"staff.manage"}  # unknown → super admin only
    staff = await require_perm(*needed)(request)
    if method not in ("GET", "HEAD", "OPTIONS"):
        target, before = await _legacy_snapshot(resource, path)
        request.state.audit = {"actor": staff, "resource": resource, "target": target, "before": before,
                               "verb": {"POST": "create", "PUT": "update", "PATCH": "update", "DELETE": "delete"}.get(method, method.lower())}
    return staff


async def finish_legacy_audit(request: Request, status_code: int):
    info = getattr(request.state, "audit", None)
    if not info:
        return
    _, after = await _legacy_snapshot(info["resource"], request.url.path)
    b, a = diff(info["before"], after)
    action = f"{info['resource']}.{info['verb']}"
    if info["resource"] == "product" and info["verb"] == "update" and "status" in a:
        action = "product.publish" if a["status"] == "PUBLISHED" else "product.unpublish"
    await audit(action, actor=info["actor"], request=request, target_type=info["resource"].split(".")[0],
                target_id=info["target"], before=b or info["before"], after=a or after,
                outcome="success" if status_code < 400 else "failure", meta={"http_status": status_code})
