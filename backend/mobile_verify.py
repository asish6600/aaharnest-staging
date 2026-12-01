"""Customer mobile verification (provider-independent SMS OTP).

One verified mobile ⇄ one customer account, enforced by a unique index on
`mobile_claims.mobile` (atomic insert also settles simultaneous attempts).
Providers: SMS_PROVIDER=msg91 (MSG91_AUTH_KEY, MSG91_TEMPLATE_ID) — otherwise a
development simulator that never sends; the code is returned to the UI only on
preview/localhost hosts and is never logged.
"""
import hashlib
import hmac
import logging
import os
import re
import secrets
from datetime import datetime, timedelta, timezone

import httpx
from pymongo.errors import DuplicateKeyError

from db import db
from studio_security import now_iso

logger = logging.getLogger("aaharnest.mobile")
OTP_TTL_MIN, COOLDOWN_S, MAX_ATTEMPTS, MAX_PER_HOUR = 10, 60, 5, 5


def normalize(mobile: str) -> str | None:
    m = re.sub(r"[\s\-()]", "", mobile or "")
    m = re.sub(r"^(\+?91|0)(?=\d{10}$)", "", m)
    return m if re.fullmatch(r"[6-9]\d{9}", m) else None


def _hash(code: str, uid: str) -> str:
    key = (os.environ.get("OTP_SECRET") or os.environ.get("JWT_SECRET") or os.environ.get("STUDIO_SECRET_KEY") or "aaharnest-otp").encode()
    return hmac.new(key, f"{uid}:{code}".encode(), hashlib.sha256).hexdigest()


class SmsProvider:
    name = "simulator"
    live = False

    async def send(self, mobile: str, code: str):
        return None  # development only — nothing leaves the server


class Msg91Provider(SmsProvider):
    name, live = "msg91", True

    async def send(self, mobile: str, code: str):
        async with httpx.AsyncClient(timeout=15) as c:
            r = await c.post("https://control.msg91.com/api/v5/otp", params={
                "template_id": os.environ["MSG91_TEMPLATE_ID"], "mobile": f"91{mobile}", "otp": code},
                headers={"authkey": os.environ["MSG91_AUTH_KEY"]})
            r.raise_for_status()


def provider() -> SmsProvider:
    if os.environ.get("SMS_PROVIDER", "").lower() == "msg91" and os.environ.get("MSG91_AUTH_KEY") and os.environ.get("MSG91_TEMPLATE_ID"):
        return Msg91Provider()
    return SmsProvider()


async def ensure_indexes():
    await db.mobile_claims.create_index("mobile", unique=True)
    await db.mobile_claims.create_index("user_id", unique=True)
    await db.mobile_otps.create_index("user_id")


def _now():
    return datetime.now(timezone.utc)


async def request_code(user: dict, mobile: str, host: str) -> dict:
    if user.get("mobile_verified"):
        raise ValueError("locked")
    m = normalize(mobile)
    if not m:
        raise ValueError("Please enter a valid 10-digit Indian mobile number.")
    claim = await db.mobile_claims.find_one({"mobile": m}, {"_id": 0})
    if claim and claim["user_id"] != user["id"]:
        raise ValueError("This mobile number is already linked to another AaharNest account.")
    hour_ago = (_now() - timedelta(hours=1)).isoformat()
    recent = await db.mobile_otps.find({"user_id": user["id"], "created_at": {"$gte": hour_ago}}, {"_id": 0}).sort("created_at", -1).to_list(10)
    if recent and (_now() - datetime.fromisoformat(recent[0]["created_at"])).total_seconds() < COOLDOWN_S:
        raise ValueError(f"Please wait a minute before requesting another code.")
    if len(recent) >= MAX_PER_HOUR:
        raise ValueError("Too many codes requested. Please try again in an hour.")
    code = f"{secrets.randbelow(1000000):06d}"
    prov = provider()
    await db.mobile_otps.update_many({"user_id": user["id"], "used": False}, {"$set": {"used": True}})
    await db.mobile_otps.insert_one({"user_id": user["id"], "mobile": m, "hash": _hash(code, user["id"]), "attempts": 0, "used": False,
                                     "created_at": now_iso(), "expires_at": (_now() + timedelta(minutes=OTP_TTL_MIN)).isoformat(), "provider": prov.name})
    try:
        await prov.send(m, code)
    except Exception as e:
        logger.warning(f"SMS send failed via {prov.name}: {type(e).__name__}")
        raise ValueError("We couldn't send the code right now. Please try again shortly.")
    out = {"sent": True, "provider": prov.name, "live": prov.live, "masked": f"+91 •••••• {m[-4:]}", "expires_in_min": OTP_TTL_MIN}
    if not prov.live and os.environ.get("APP_ENV", "").lower() != "production" and any(h in host for h in ("preview.emergentagent.com", "localhost", "127.0.0.1")):
        out["dev_code"] = code  # simulator on preview only — no SMS provider configured
    return out


async def verify_code(user: dict, code: str) -> str:
    otp = await db.mobile_otps.find_one({"user_id": user["id"], "used": False}, sort=[("created_at", -1)])
    if not otp or datetime.fromisoformat(otp["expires_at"]) < _now():
        raise ValueError("This code has expired. Please request a new one.")
    if otp["attempts"] >= MAX_ATTEMPTS:
        raise ValueError("Too many wrong attempts. Please request a new code.")
    if not hmac.compare_digest(otp["hash"], _hash((code or "").strip(), user["id"])):
        await db.mobile_otps.update_one({"_id": otp["_id"]}, {"$inc": {"attempts": 1}})
        raise ValueError("That code isn't right. Please check and try again.")
    await db.mobile_otps.update_one({"_id": otp["_id"]}, {"$set": {"used": True}})
    try:
        await db.mobile_claims.insert_one({"mobile": otp["mobile"], "user_id": user["id"], "at": now_iso()})
    except DuplicateKeyError:
        raise ValueError("This mobile number is already linked to another AaharNest account.")
    await db.users.update_one({"id": user["id"]}, {"$set": {"mobile": otp["mobile"], "mobile_verified": True, "mobile_verified_at": now_iso()}})
    return otp["mobile"]
