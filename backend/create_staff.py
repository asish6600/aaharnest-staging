"""Server-side staff provisioning (run on the server, never from the browser).

  python create_staff.py add EMAIL "Full Name" super_admin [other_role ...]
      → prints a one-time password; the user must change it and enrol MFA at first sign-in.
  python create_staff.py unlock EMAIL        → clear lockout
  python create_staff.py reset-mfa EMAIL     → force MFA re-enrolment (lost phone)
  python create_staff.py list

QA-only (preview environments): `qa-seed` creates one fully-enrolled account per role with
known TOTP secrets for automated testing. Refuses to run when ENVIRONMENT=production.
"""
import asyncio
import os
import secrets
import sys

from db import db
from security import hash_password
from studio_security import ROLES, now_iso, encrypt_secret, audit, assert_strong

SYSTEM = {"id": "system-cli", "email": "server-cli"}


async def add(email, name, roles, password=None, totp=None):
    email = email.lower()
    for r in roles:
        if r not in ROLES:
            sys.exit(f"unknown role {r}; choose from {', '.join(ROLES)}")
    if await db.staff.find_one({"email": email}):
        print(f"exists: {email}")
        return
    temp = password or ("An-" + secrets.token_urlsafe(12) + "9!")
    assert_strong(temp, email)
    doc = {"id": secrets.token_hex(12), "email": email, "name": name, "roles": roles, "password_hash": hash_password(temp),
           "must_change_password": password is None, "mfa_enabled": bool(totp),
           "mfa_secret_enc": encrypt_secret(totp) if totp else None, "recovery_codes": [],
           "status": "ACTIVE", "created_at": now_iso(), "updated_at": now_iso(), "created_by": "server-cli"}
    await db.staff.insert_one(doc)
    await audit("staff.created", actor=SYSTEM, target_type="staff", target_id=doc["id"], after={"email": email, "roles": roles})
    print(f"created {email} roles={roles}" + ("" if password else f" one-time password: {temp}"))


async def main():
    cmd = sys.argv[1] if len(sys.argv) > 1 else "list"
    if cmd == "add":
        await add(sys.argv[2], sys.argv[3], sys.argv[4:])
    elif cmd == "unlock":
        await db.staff.update_one({"email": sys.argv[2].lower()}, {"$set": {"failed_logins": 0, "locked_until": None}})
        await audit("staff.unlocked", actor=SYSTEM, target_type="staff", target_id=sys.argv[2].lower())
        print("unlocked")
    elif cmd == "reset-mfa":
        await db.staff.update_one({"email": sys.argv[2].lower()}, {"$set": {"mfa_enabled": False, "mfa_secret_enc": None, "recovery_codes": []}})
        await db.staff_sessions.delete_many({"staff_id": (await db.staff.find_one({"email": sys.argv[2].lower()}) or {}).get("id")})
        await audit("staff.mfa_reset", actor=SYSTEM, target_type="staff", target_id=sys.argv[2].lower())
        print("MFA reset; user will enrol at next sign-in")
    elif cmd == "qa-seed":
        if (os.environ.get("APP_ENV") or os.environ.get("ENVIRONMENT") or "").lower() == "production":
            sys.exit("refusing to create QA accounts in production")
        pw = os.environ.get("QA_STAFF_PASSWORD") or sys.exit("set QA_STAFF_PASSWORD")
        secret = os.environ.get("QA_TOTP_SECRET") or sys.exit("set QA_TOTP_SECRET")
        for role in ROLES:
            await add(f"qa.{role.replace('_', '-')}@qa.aaharnest.com", f"QA {ROLES[role]['label']}", [role], pw, secret)
        await add("qa.approver@qa.aaharnest.com", "QA Second Approver", ["refund_manager"], pw, secret)
    else:
        for s in await db.staff.find({}, {"_id": 0, "email": 1, "roles": 1, "status": 1, "mfa_enabled": 1}).to_list(500):
            print(s)


asyncio.run(main())
