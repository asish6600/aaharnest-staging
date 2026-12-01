"""Admin Studio authentication, MFA, sessions, staff management and audit log API.
Mounted at /api/studio/*."""
import io
import os
import base64
import secrets
from datetime import timedelta

import pyotp
import qrcode
from fastapi import APIRouter, Depends, HTTPException, Request, Response
from pydantic import BaseModel, EmailStr, Field

from db import db
from security import hash_password, verify_password, rate_limit, client_ip
from emailer import send_email
from studio_security import (
    ROLES, PERMISSIONS, MAX_FAILED_LOGINS, LOCKOUT_MINUTES, IDLE_MINUTES, ABSOLUTE_HOURS,
    now, now_iso, _aware, hash_token, encrypt_secret, decrypt_secret, public_staff,
    password_problems, assert_strong, consume_totp, consume_recovery_code, new_recovery_codes,
    audit, set_studio_cookie, clear_studio_cookie, create_staff_session, load_session,
    session_and_staff, require_perm, check_studio_csrf,
)

router = APIRouter(prefix="/api/studio")

_DUMMY_HASH = hash_password(secrets.token_urlsafe(16))


def _next_stage(staff: dict, password_ok_policy: bool = True) -> str:
    if staff.get("must_change_password") or not password_ok_policy:
        return "password_change"
    if not staff.get("mfa_enabled"):
        return "mfa_setup"
    return "mfa"


async def _session_payload(sess: dict, staff: dict) -> dict:
    return {"stage": sess["stage"], "csrf": sess["csrf"], "staff": public_staff(staff),
            "idle_minutes": IDLE_MINUTES, "expires_at": _aware(sess["expires_at"]).isoformat()}


# ============================= login =============================
class LoginIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1, max_length=256)


@router.post("/auth/login")
async def studio_login(body: LoginIn, request: Request, response: Response):
    email = body.email.lower()
    ip = client_ip(request)
    rate_limit(f"studio-login-ip:{ip}", 20, 900)
    rate_limit(f"studio-login:{ip}:{email}", 4, 900)  # below the 5-strike account lockout, so one IP cannot lock a staff account
    staff = await db.staff.find_one({"email": email}, {"_id": 0})
    generic = HTTPException(status_code=401, detail="Incorrect email or password.")
    if staff and staff.get("locked_until") and _aware(staff["locked_until"]) > now():
        await audit("auth.login_blocked", actor=staff, request=request, outcome="denied", meta={"reason": "locked"})
        raise HTTPException(status_code=423, detail=f"Too many failed attempts. This account is locked for up to {LOCKOUT_MINUTES} minutes.")
    if not staff:
        verify_password(_DUMMY_HASH, body.password)  # equalise timing
        await audit("auth.login_failed", request=request, outcome="failure", meta={"email": email, "reason": "unknown"})
        raise generic
    if not verify_password(staff.get("password_hash", ""), body.password):
        fails = int(staff.get("failed_logins", 0)) + 1
        upd = {"failed_logins": fails}
        if fails >= MAX_FAILED_LOGINS:
            upd.update({"locked_until": (now() + timedelta(minutes=LOCKOUT_MINUTES)).isoformat(), "failed_logins": 0})
        await db.staff.update_one({"id": staff["id"]}, {"$set": upd})
        await audit("auth.login_failed", actor=staff, request=request, outcome="failure",
                    meta={"reason": "bad_password", "attempt": fails, "locked": fails >= MAX_FAILED_LOGINS})
        raise generic
    if staff.get("status") != "ACTIVE":
        await audit("auth.login_failed", actor=staff, request=request, outcome="denied", meta={"reason": "disabled"})
        raise generic
    await db.staff.update_one({"id": staff["id"]}, {"$set": {"failed_logins": 0, "locked_until": None}})
    stage = _next_stage(staff, not password_problems(body.password, email))
    token, sess = await create_staff_session(staff, stage, request)
    set_studio_cookie(response, token)
    await audit("auth.password_ok", actor=staff, request=request, meta={"next_stage": stage})
    return await _session_payload(sess, staff)


class CodeIn(BaseModel):
    code: str | None = Field(default=None, max_length=12)
    recovery_code: str | None = Field(default=None, max_length=20)


@router.post("/auth/mfa/verify")
async def studio_mfa_verify(body: CodeIn, request: Request):
    sess, staff = await session_and_staff(request, ("mfa",))
    rate_limit(f"studio-mfa:{sess['id']}", 6, 300)
    ok = False
    if body.code:
        ok = await consume_totp(staff, body.code)
    elif body.recovery_code:
        ok = await consume_recovery_code(staff, body.recovery_code)
    if not ok:
        attempts = int(sess.get("mfa_attempts", 0)) + 1
        await audit("auth.mfa_failed", actor=staff, request=request, outcome="failure", meta={"attempt": attempts})
        if attempts >= 5:
            await db.staff_sessions.delete_one({"id": sess["id"]})
            raise HTTPException(status_code=401, detail="Too many invalid codes. Please sign in again.")
        await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"mfa_attempts": attempts}})
        raise HTTPException(status_code=400, detail="That code is not valid. Try the current code from your authenticator app.")
    await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"stage": "full", "mfa_at": now_iso()}})
    await db.staff.update_one({"id": staff["id"]}, {"$set": {"last_login_at": now_iso()}})
    await audit("auth.login", actor=staff, request=request, meta={"method": "recovery_code" if body.recovery_code else "totp"})
    sess["stage"] = "full"
    return await _session_payload(sess, staff)


@router.post("/auth/mfa/setup")
async def studio_mfa_setup(request: Request):
    sess, staff = await session_and_staff(request, ("mfa_setup",))
    secret = pyotp.random_base32()
    await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"pending_mfa_enc": encrypt_secret(secret)}})
    uri = pyotp.TOTP(secret).provisioning_uri(name=staff["email"], issuer_name="AaharNest Admin Studio")
    img = qrcode.make(uri)
    buf = io.BytesIO()
    img.save(buf, format="PNG")
    return {"otpauth_uri": uri, "secret": secret,
            "qr_data_url": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()}


class EnableIn(BaseModel):
    code: str = Field(min_length=6, max_length=8)


@router.post("/auth/mfa/enable")
async def studio_mfa_enable(body: EnableIn, request: Request):
    sess, staff = await session_and_staff(request, ("mfa_setup",))
    rate_limit(f"studio-mfa-enable:{sess['id']}", 8, 300)
    enc = (await db.staff_sessions.find_one({"id": sess["id"]}, {"_id": 0, "pending_mfa_enc": 1}) or {}).get("pending_mfa_enc")
    if not enc:
        raise HTTPException(status_code=400, detail="Start authenticator setup first.")
    if not pyotp.TOTP(decrypt_secret(enc)).verify(body.code.strip(), valid_window=1):
        await audit("auth.mfa_enrol_failed", actor=staff, request=request, outcome="failure")
        raise HTTPException(status_code=400, detail="That code didn't match. Check your phone's time and try again.")
    plain, hashed = new_recovery_codes()
    await db.staff.update_one({"id": staff["id"]}, {"$set": {
        "mfa_enabled": True, "mfa_secret_enc": enc, "recovery_codes": hashed, "mfa_enrolled_at": now_iso(),
        "last_login_at": now_iso(), "updated_at": now_iso()}})
    await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"stage": "full"}, "$unset": {"pending_mfa_enc": ""}})
    await audit("auth.mfa_enrolled", actor=staff, request=request, target_type="staff", target_id=staff["id"])
    staff["mfa_enabled"] = True
    staff["recovery_codes"] = hashed
    sess["stage"] = "full"
    return {**(await _session_payload(sess, staff)), "recovery_codes": plain}


class PasswordChangeIn(BaseModel):
    current_password: str = Field(min_length=1, max_length=256)
    new_password: str = Field(min_length=1, max_length=256)


@router.post("/auth/password/change")
async def studio_password_change(body: PasswordChangeIn, request: Request):
    sess, staff = await session_and_staff(request, ("password_change", "full"))
    rate_limit(f"studio-pwchange:{staff['id']}", 6, 900)
    full = await db.staff.find_one({"id": staff["id"]}, {"_id": 0})
    if not verify_password(full.get("password_hash", ""), body.current_password):
        await audit("auth.password_change_failed", actor=staff, request=request, outcome="failure")
        raise HTTPException(status_code=400, detail="Your current password is incorrect.")
    assert_strong(body.new_password, staff["email"])
    if verify_password(full["password_hash"], body.new_password):
        raise HTTPException(status_code=400, detail="Choose a password different from your current one.")
    await db.staff.update_one({"id": staff["id"]}, {"$set": {
        "password_hash": hash_password(body.new_password), "must_change_password": False,
        "password_changed_at": now_iso(), "updated_at": now_iso()}})
    # every other session is ended; this one continues to the next step
    await db.staff_sessions.delete_many({"staff_id": staff["id"], "id": {"$ne": sess["id"]}})
    next_stage = "full" if sess["stage"] == "full" else ("mfa" if full.get("mfa_enabled") else "mfa_setup")
    await db.staff_sessions.update_one({"id": sess["id"]}, {"$set": {"stage": next_stage}})
    await audit("auth.password_changed", actor=staff, request=request, target_type="staff", target_id=staff["id"])
    sess["stage"] = next_stage
    return await _session_payload(sess, full)


@router.get("/auth/me")
async def studio_me(request: Request):
    sess = await load_session(request)
    if not sess:
        raise HTTPException(status_code=401, detail="Not signed in to the Admin Studio.")
    staff = await db.staff.find_one({"id": sess["staff_id"]}, {"_id": 0})
    if not staff or staff.get("status") != "ACTIVE":
        raise HTTPException(status_code=401, detail="This staff account is not active.")
    return await _session_payload(sess, staff)


@router.post("/auth/logout")
async def studio_logout(request: Request, response: Response):
    sess = await load_session(request)
    if sess:
        check_studio_csrf(request, sess)
        staff = await db.staff.find_one({"id": sess["staff_id"]}, {"_id": 0})
        await db.staff_sessions.delete_one({"id": sess["id"]})
        await audit("auth.logout", actor=staff, request=request)
    clear_studio_cookie(response)
    return {"status": "ok"}


# ---------------- password reset (email link + authenticator code) ----------------
class ForgotIn(BaseModel):
    email: EmailStr


@router.post("/auth/password/forgot")
async def studio_forgot(body: ForgotIn, request: Request):
    email = body.email.lower()
    rate_limit(f"studio-forgot:{client_ip(request)}", 5, 900)
    staff = await db.staff.find_one({"email": email, "status": "ACTIVE"}, {"_id": 0})
    if staff:
        token = secrets.token_urlsafe(32)
        await db.staff_reset_tokens.delete_many({"staff_id": staff["id"]})
        await db.staff_reset_tokens.insert_one({"token_hash": hash_token(token), "staff_id": staff["id"],
                                                "created_at": now_iso(), "expires_at": now() + timedelta(minutes=30)})
        base = os.environ.get("ADMIN_APP_URL", "").rstrip("/")
        link = f"{base}/reset-password?token={token}"
        try:
            await send_email(to=email, subject="Reset your AaharNest Admin Studio password",
                             html=f"<p>A password reset was requested for your Admin Studio account.</p>"
                                  f"<p><a href=\"{link}\">Reset password</a> (valid for 30 minutes). You will also need your authenticator code.</p>"
                                  f"<p>If you didn't request this, ignore this email and tell your Super Admin.</p>")
        except Exception:
            pass
        await audit("auth.password_reset_requested", actor=staff, request=request)
    return {"status": "ok", "message": "If that staff account exists, a reset link has been emailed."}


class ResetIn(BaseModel):
    token: str = Field(min_length=20, max_length=200)
    new_password: str = Field(min_length=1, max_length=256)
    code: str | None = Field(default=None, max_length=12)
    recovery_code: str | None = Field(default=None, max_length=20)


@router.post("/auth/password/reset")
async def studio_reset(body: ResetIn, request: Request):
    rate_limit(f"studio-reset:{client_ip(request)}", 8, 900)
    rec = await db.staff_reset_tokens.find_one({"token_hash": hash_token(body.token)}, {"_id": 0})
    if not rec or _aware(rec["expires_at"]) < now():
        raise HTTPException(status_code=400, detail="This reset link is invalid or has expired.")
    staff = await db.staff.find_one({"id": rec["staff_id"]}, {"_id": 0})
    if not staff:
        raise HTTPException(status_code=400, detail="This reset link is invalid or has expired.")
    if staff.get("mfa_enabled"):
        ok = (body.code and await consume_totp(staff, body.code)) or \
             (body.recovery_code and await consume_recovery_code(staff, body.recovery_code))
        if not ok:
            await audit("auth.password_reset_failed", actor=staff, request=request, outcome="failure")
            raise HTTPException(status_code=400, detail="Enter a valid authenticator or recovery code.")
    assert_strong(body.new_password, staff["email"])
    await db.staff.update_one({"id": staff["id"]}, {"$set": {"password_hash": hash_password(body.new_password),
                              "must_change_password": False, "failed_logins": 0, "locked_until": None, "updated_at": now_iso()}})
    await db.staff_reset_tokens.delete_many({"staff_id": staff["id"]})
    await db.staff_sessions.delete_many({"staff_id": staff["id"]})
    await audit("auth.password_reset", actor=staff, request=request, target_type="staff", target_id=staff["id"])
    return {"status": "ok", "message": "Password updated. Please sign in."}


# ============================= own sessions =============================
def _pub_session(s: dict, current_id: str) -> dict:
    return {"id": s["id"], "created_at": s["created_at"], "last_seen_at": s["last_seen_at"], "ip": s.get("ip"),
            "user_agent": s.get("user_agent"), "stage": s["stage"], "current": s["id"] == current_id}


@router.get("/auth/sessions")
async def my_sessions(request: Request, staff=Depends(require_perm())):
    rows = await db.staff_sessions.find({"staff_id": staff["id"]}, {"_id": 0}).sort("created_at", -1).to_list(50)
    return {"sessions": [_pub_session(s, staff["_session_id"]) for s in rows]}


@router.delete("/auth/sessions/{session_id}")
async def revoke_my_session(session_id: str, request: Request, staff=Depends(require_perm())):
    res = await db.staff_sessions.delete_one({"id": session_id, "staff_id": staff["id"]})
    if not res.deleted_count:
        raise HTTPException(status_code=404, detail="Session not found.")
    await audit("auth.session_revoked", actor=staff, request=request, target_type="session", target_id=session_id)
    return {"status": "ok"}


class RegenIn(BaseModel):
    code: str = Field(min_length=6, max_length=8)


@router.post("/auth/recovery-codes")
async def regen_recovery(body: RegenIn, request: Request, staff=Depends(require_perm())):
    fresh = await db.staff.find_one({"id": staff["id"]}, {"_id": 0})
    if not await consume_totp(fresh, body.code):
        raise HTTPException(status_code=403, detail="Enter a valid authenticator code.")
    plain, hashed = new_recovery_codes()
    await db.staff.update_one({"id": staff["id"]}, {"$set": {"recovery_codes": hashed}})
    await audit("auth.recovery_codes_regenerated", actor=staff, request=request, target_type="staff", target_id=staff["id"])
    return {"recovery_codes": plain}


# ============================= staff & roles =============================
@router.get("/roles")
async def list_roles(staff=Depends(require_perm())):
    return {"roles": [{"key": k, "label": v["label"], "permissions": v["perms"]} for k, v in ROLES.items()],
            "permissions": PERMISSIONS}


@router.get("/staff")
async def list_staff(staff=Depends(require_perm("staff.manage"))):
    rows = await db.staff.find({}, {"_id": 0}).sort("created_at", 1).to_list(500)
    sess_counts = {}
    for s in await db.staff_sessions.find({}, {"_id": 0, "staff_id": 1}).to_list(5000):
        sess_counts[s["staff_id"]] = sess_counts.get(s["staff_id"], 0) + 1
    out = []
    for r in rows:
        p = public_staff(r)
        p["active_sessions"] = sess_counts.get(r["id"], 0)
        p["locked"] = bool(r.get("locked_until") and _aware(r["locked_until"]) > now())
        out.append(p)
    return {"staff": out}


class StaffCreateIn(BaseModel):
    email: EmailStr
    name: str = Field(min_length=2, max_length=80)
    roles: list[str] = Field(min_length=1)


def _check_roles(actor: dict, roles: list[str], target_id: str | None = None):
    bad = [r for r in roles if r not in ROLES]
    if bad:
        raise HTTPException(status_code=400, detail=f"Unknown role: {', '.join(bad)}")
    if target_id and target_id == actor["id"]:
        raise HTTPException(status_code=403, detail="You cannot change your own roles or status.")
    if "super_admin" in roles and "super_admin" not in actor.get("roles", []):
        raise HTTPException(status_code=403, detail="Only a Super Admin can grant Super Admin.")


@router.post("/staff")
async def create_staff(body: StaffCreateIn, request: Request, actor=Depends(require_perm("staff.manage"))):
    _check_roles(actor, body.roles)
    email = body.email.lower()
    if await db.staff.find_one({"email": email}):
        raise HTTPException(status_code=409, detail="A staff account with this email already exists.")
    temp = "An-" + secrets.token_urlsafe(12) + "9!"
    doc = {"id": secrets.token_hex(12), "email": email, "name": body.name.strip(), "roles": sorted(set(body.roles)),
           "password_hash": hash_password(temp), "must_change_password": True, "mfa_enabled": False,
           "status": "ACTIVE", "created_at": now_iso(), "updated_at": now_iso(), "created_by": actor["id"]}
    await db.staff.insert_one(dict(doc))
    await audit("staff.created", actor=actor, request=request, target_type="staff", target_id=doc["id"],
                after={"email": email, "roles": doc["roles"]})
    return {"staff": public_staff(doc), "temporary_password": temp,
            "note": "Share this one-time password securely. The user must change it and enrol MFA at first sign-in."}


class StaffPatchIn(BaseModel):
    roles: list[str] | None = None
    status: str | None = None  # ACTIVE | DISABLED
    name: str | None = Field(default=None, max_length=80)


async def _super_admins_left(excluding: str) -> int:
    return await db.staff.count_documents({"roles": "super_admin", "status": "ACTIVE", "id": {"$ne": excluding}})


@router.patch("/staff/{staff_id}")
async def update_staff(staff_id: str, body: StaffPatchIn, request: Request, actor=Depends(require_perm("staff.manage"))):
    target = await db.staff.find_one({"id": staff_id}, {"_id": 0})
    if not target:
        raise HTTPException(status_code=404, detail="Staff member not found.")
    if staff_id == actor["id"] and (body.roles is not None or body.status is not None):
        raise HTTPException(status_code=403, detail="You cannot change your own roles or status.")
    if "super_admin" in target.get("roles", []) and "super_admin" not in actor.get("roles", []):
        raise HTTPException(status_code=403, detail="Only a Super Admin can modify a Super Admin.")
    upd: dict = {}
    if body.roles is not None:
        _check_roles(actor, body.roles, staff_id)
        if not body.roles:
            raise HTTPException(status_code=400, detail="Assign at least one role.")
        if "super_admin" in target.get("roles", []) and "super_admin" not in body.roles and await _super_admins_left(staff_id) == 0:
            raise HTTPException(status_code=400, detail="At least one active Super Admin must remain.")
        upd["roles"] = sorted(set(body.roles))
    if body.status is not None:
        if body.status not in ("ACTIVE", "DISABLED"):
            raise HTTPException(status_code=400, detail="Status must be ACTIVE or DISABLED.")
        if body.status == "DISABLED" and "super_admin" in target.get("roles", []) and await _super_admins_left(staff_id) == 0:
            raise HTTPException(status_code=400, detail="At least one active Super Admin must remain.")
        upd["status"] = body.status
    if body.name:
        upd["name"] = body.name.strip()
    if not upd:
        raise HTTPException(status_code=400, detail="Nothing to update.")
    upd["updated_at"] = now_iso()
    await db.staff.update_one({"id": staff_id}, {"$set": upd})
    if upd.get("status") == "DISABLED" or "roles" in upd:
        await db.staff_sessions.delete_many({"staff_id": staff_id})  # permissions apply from a fresh sign-in
    await audit("staff.updated" if "roles" not in upd else "staff.permissions_changed", actor=actor, request=request,
                target_type="staff", target_id=staff_id,
                before={k: target.get(k) for k in upd if k != "updated_at"}, after={k: v for k, v in upd.items() if k != "updated_at"})
    return {"staff": public_staff({**target, **upd})}


@router.post("/staff/{staff_id}/revoke-sessions")
async def revoke_staff_sessions(staff_id: str, request: Request, actor=Depends(require_perm("staff.manage"))):
    res = await db.staff_sessions.delete_many({"staff_id": staff_id, "id": {"$ne": actor["_session_id"]}})
    await audit("staff.sessions_revoked", actor=actor, request=request, target_type="staff", target_id=staff_id,
                meta={"count": res.deleted_count})
    return {"revoked": res.deleted_count}


@router.post("/staff/{staff_id}/reset-access")
async def reset_staff_access(staff_id: str, request: Request, actor=Depends(require_perm("staff.manage"))):
    """Issue a new one-time password and require MFA re-enrolment (lost device)."""
    target = await db.staff.find_one({"id": staff_id}, {"_id": 0})
    if not target:
        raise HTTPException(status_code=404, detail="Staff member not found.")
    if staff_id == actor["id"]:
        raise HTTPException(status_code=403, detail="Use your own security settings instead.")
    if "super_admin" in target.get("roles", []) and "super_admin" not in actor.get("roles", []):
        raise HTTPException(status_code=403, detail="Only a Super Admin can reset a Super Admin.")
    temp = "An-" + secrets.token_urlsafe(12) + "9!"
    await db.staff.update_one({"id": staff_id}, {"$set": {
        "password_hash": hash_password(temp), "must_change_password": True, "mfa_enabled": False,
        "mfa_secret_enc": None, "recovery_codes": [], "failed_logins": 0, "locked_until": None, "updated_at": now_iso()}})
    await db.staff_sessions.delete_many({"staff_id": staff_id})
    await audit("staff.access_reset", actor=actor, request=request, target_type="staff", target_id=staff_id)
    return {"temporary_password": temp}


# ============================= audit log (read-only) =============================
@router.get("/audit")
async def list_audit(request: Request, q: str | None = None, action: str | None = None, outcome: str | None = None,
                     page: int = 1, page_size: int = 25, staff=Depends(require_perm("audit.view"))):
    import re as _re
    query: dict = {}
    if action:
        query["action"] = {"$regex": "^" + _re.escape(action)}
    if outcome in ("success", "failure", "denied"):
        query["outcome"] = outcome
    if q:
        rx = {"$regex": _re.escape(q.strip()), "$options": "i"}
        query["$or"] = [{"actor_email": rx}, {"target_id": rx}, {"action": rx}]
    page_size = max(5, min(page_size, 100))
    total = await db.audit_logs.count_documents(query)
    rows = await db.audit_logs.find(query, {"_id": 0}).sort("seq", -1).skip((max(page, 1) - 1) * page_size).limit(page_size).to_list(page_size)
    return {"items": rows, "total": total, "page": page, "page_size": page_size}


@router.get("/audit/verify")
async def verify_audit_chain(staff=Depends(require_perm("audit.view"))):
    """Recompute the hash chain to detect tampering."""
    import hashlib
    prev, broken = "", []
    count = 0
    async for rec in db.audit_logs.find({}, {"_id": 0}).sort("seq", 1):
        count += 1
        h = rec.pop("hash", "")
        expect = hashlib.sha256((rec.get("prev_hash", "") + repr(sorted((k, str(v)) for k, v in rec.items()))).encode()).hexdigest()
        if rec.get("prev_hash", "") != prev or h != expect:
            broken.append(rec.get("seq"))
        prev = h
    return {"records": count, "intact": not broken, "broken_at": broken[:20]}
