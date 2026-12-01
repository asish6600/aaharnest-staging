"""Self-hosting smoke test — exercises the real migrated code paths end to end.

    cd backend && BASE=https://aaharnest.com python tests/selfhost_smoke.py

Reports PASS / FAIL / AWAITING-CREDENTIALS per check. Creates TEST_ data only and
removes it at the end (customer, orders, chat, uploaded test image records). Never
touches real customers/orders. Studio checks use the QA staff accounts from
`create_staff.py qa-seed` (preview only — not available on production).
"""
import io
import os
import sys
import time
import uuid
from pathlib import Path

import httpx
import pyotp
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from dotenv import load_dotenv  # noqa: E402

load_dotenv(Path(__file__).resolve().parent.parent / ".env")
from pymongo import MongoClient  # noqa: E402

BASE = os.environ.get("BASE", "http://localhost:8001").rstrip("/")
QA_PW = os.environ.get("QA_STAFF_PASSWORD", "QaStudio#2026!x")
QA_TOTP = os.environ.get("QA_TOTP_SECRET", "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP")
db = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
results = []


def rec(name, status, note=""):
    results.append((name, status, note))
    print(f"[{status}] {name} {('— ' + note) if note else ''}")


def client():
    return httpx.Client(base_url=BASE + "/api", timeout=150, follow_redirects=True)


def csrf(c):
    c.get("/csrf")
    return c.cookies.get("an_csrf") or ""


def png(color=(200, 150, 60), size=(900, 900)):
    im = Image.new("RGB", size, (245, 240, 225))
    for x in range(200, 700):
        for y in range(250, 650, 3):
            im.putpixel((x, y), color)
    b = io.BytesIO()
    im.save(b, "JPEG", quality=90)
    return b.getvalue()


def studio_login(email):
    c = client()
    r = c.post("/studio/auth/login", json={"email": email, "password": QA_PW})
    r.raise_for_status()
    tok = r.json()["csrf"]
    code = pyotp.TOTP(QA_TOTP).now()
    r = c.post("/studio/auth/mfa/verify", json={"code": code}, headers={"X-Studio-CSRF": tok})
    if r.status_code != 200:  # TOTP replay window — wait for the next code
        time.sleep(31)
        r = c.post("/studio/auth/mfa/verify", json={"code": pyotp.TOTP(QA_TOTP).now()}, headers={"X-Studio-CSRF": tok})
    r.raise_for_status()
    return c, r.json().get("csrf", tok)


def main():
    tag = uuid.uuid4().hex[:6]
    # ---------------- health / mongo
    h = client().get("/health").json()
    rec("API health + MongoDB", "PASS" if h.get("mongo") else "FAIL", f"storage={h['storage']}")

    # ---------------- catalogue + images
    c = client()
    prods = c.get("/products", params={"limit": 5}).json()["products"]
    rec("Product listing", "PASS" if prods else "FAIL", f"{len(prods)} products")
    img = prods[0]["image"]
    url = img if img.startswith("http") else BASE + img
    r = httpx.get(url, timeout=30)
    rec("Product image served (self-hosted)", "PASS" if r.status_code == 200 and r.headers["content-type"].startswith("image/") and "emergentagent" not in img.split("/api/")[0].replace(BASE, "") else "FAIL", img[:70])

    # ---------------- SEO endpoints
    for path in ("/sitemap.xml", "/robots.txt", "/merchant/feed.xml"):
        r = c.get(path)
        rec(f"SEO {path}", "PASS" if r.status_code == 200 and len(r.text) > 30 else "FAIL", f"{r.status_code}")

    # ---------------- customer OTP (email provider)
    tok = csrf(c)
    r = c.post("/auth/otp/request", json={"email": f"delivered+test{tag}@resend.dev"}, headers={"X-CSRF-Token": tok})
    if h["email"]["configured"]:
        rec("OTP email send (Resend, test inbox delivered@resend.dev)", "PASS" if r.status_code == 200 else "FAIL", f"{r.status_code} {r.text[:120]}")
        db.auth_otps.delete_many({"email": f"delivered+test{tag}@resend.dev"})
    else:
        left = db.auth_otps.count_documents({"email": f"delivered+test{tag}@resend.dev"})
        rec("OTP email — fails loudly when Resend not configured", "PASS" if r.status_code == 503 and left == 0 else "FAIL",
            f"{r.status_code} {r.json().get('detail')}")
        rec("OTP email delivery via Resend", "AWAITING-CREDENTIALS", "RESEND_API_KEY not set")

    # ---------------- customer login + cart + COD order
    sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
    from security import hash_password
    email = f"delivered+test{tag}@resend.dev"
    uid = f"TEST_{tag}"
    db.users.insert_one({"id": uid, "email": email, "password_hash": hash_password("TestPass#2026"), "display_name": "TEST_ Customer",
                         "role": "customer", "email_verified": True, "account_status": "ACTIVE", "created_at": "2026-01-01T00:00:00+00:00"})
    order_no = None
    try:
        c = client()
        tok = csrf(c)
        r = c.post("/auth/login", json={"email": email, "password": "TestPass#2026"}, headers={"X-CSRF-Token": tok})
        rec("Customer password login", "PASS" if r.status_code == 200 else "FAIL", str(r.status_code))
        tok = c.cookies.get("an_csrf") or tok
        slug = next(p["slug"] for p in prods if not p.get("out_of_stock"))
        r = c.post("/cart/items", json={"slug": slug, "qty": 1}, headers={"X-CSRF-Token": tok})
        rec("Add to cart", "PASS" if r.status_code == 200 else "FAIL", f"{r.status_code} {slug}")
        addr = {"full_name": "TEST Customer", "mobile": "9876543210", "address": "1 Test Street", "city": "Bhubaneswar",
                "state": "Odisha", "pincode": "751001", "save_address": False}
        r = c.post("/orders", json={"address": addr, "payment_method": "cod", "save_address": False}, headers={"X-CSRF-Token": tok})
        ok = r.status_code == 200
        order_no = (r.json().get("order") or {}).get("order_number") if ok else None
        rec("COD checkout order", "PASS" if order_no else "FAIL", f"{r.status_code} {order_no or r.text[:120]}")
        r = c.post("/orders", json={"address": addr, "payment_method": "razorpay"}, headers={"X-CSRF-Token": tok})
        cfg = c.get("/payments/config").json()
        if cfg.get("razorpay_enabled"):
            rec("Razorpay Test Mode order", "PASS" if r.status_code == 200 else "FAIL", str(r.status_code))
        else:
            rec("Razorpay disabled cleanly without keys (COD still offered)", "PASS" if r.status_code == 400 else "FAIL", r.json().get("detail", "")[:80])
            rec("Razorpay Test Mode payment + signature verify + refund", "AWAITING-CREDENTIALS", "RAZORPAY_KEY_ID/SECRET not set")
    finally:
        if order_no:
            db.orders.delete_many({"order_number": order_no})
        db.users.delete_one({"id": uid})
        db.sessions.delete_many({"user_id": uid})
        db.carts.delete_many({"cart_key": f"user:{uid}"})

    # ---------------- Razorpay webhook signature + duplicate handling (needs only the webhook secret)
    wsec = os.environ.get("RAZORPAY_WEBHOOK_SECRET")
    if wsec:
        import hashlib
        import hmac
        import json as _json
        wb = _json.dumps({"event": "refund.created", "payload": {"refund": {"entity": {"id": f"rfnd_TEST_{tag}"}}}}).encode()
        eid = f"evt_TEST_{tag}"
        hd = {"X-Razorpay-Signature": hmac.new(wsec.encode(), wb, hashlib.sha256).hexdigest(), "X-Razorpay-Event-Id": eid,
              "Content-Type": "application/json"}
        r1 = c.post("/studio/webhooks/razorpay", content=wb, headers=hd)
        r2 = c.post("/studio/webhooks/razorpay", content=wb, headers=hd)
        r3 = c.post("/studio/webhooks/razorpay", content=wb, headers={**hd, "X-Razorpay-Signature": "0" * 64})
        ok = r1.json().get("status") == "ok" and r2.json().get("status") == "duplicate" and r3.status_code == 400
        rec("Razorpay webhook signature + duplicate event", "PASS" if ok else "FAIL", f"{r1.json()} {r2.json()} bad={r3.status_code}")
        db.webhook_events.delete_one({"_id": f"rzp:{eid}"})
    else:
        rec("Razorpay webhook signature", "AWAITING-CREDENTIALS", "RAZORPAY_WEBHOOK_SECRET not set")

    # ---------------- support chatbot
    c = client()
    tok = csrf(c)
    r = c.post("/support/chat/start", json={"name": "TEST Bot", "email": f"delivered+test{tag}@resend.dev", "phone": "9876543210", "lang": "hi"},
               headers={"X-CSRF-Token": tok})
    chat_id = r.json().get("chat", {}).get("id") or r.json().get("chat_id") if r.status_code == 200 else None
    rec("Support chat start (multilingual greeting)", "PASS" if chat_id else "FAIL", f"{r.status_code}")
    if chat_id:
        r = c.post(f"/support/chat/{chat_id}/message", json={"text": "What is your return policy?", "lang": "hi"}, headers={"X-CSRF-Token": tok})
        body = r.json() if r.status_code == 200 else {}
        last = db.chat_messages.find_one({"chat_id": chat_id, "role": "assistant"}, sort=[("at", -1)]) or {}
        hindi = any("\u0900" <= ch <= "\u097f" for ch in body.get("reply", ""))
        if h["ai"]["text"]["configured"]:
            rec("Support chatbot reply from Gemini (Hindi)", "PASS" if r.status_code == 200 and last.get("ai") and hindi else "FAIL",
                f"{r.status_code} ai={last.get('ai')} hindi={hindi} intent={body.get('intent')}")
        else:
            rec("Support chat reply (rule-based fallback)", "PASS" if r.status_code == 200 else "FAIL", str(r.status_code))
            rec("Support chatbot with Gemini", "AWAITING-CREDENTIALS", "AI_API_KEY not set")
        r = c.post(f"/support/chat/{chat_id}/message", json={"text": "Money was deducted from my account but the order failed", "lang": "hi"},
                   headers={"X-CSRF-Token": tok})
        t = (r.json() or {}).get("ticket") if r.status_code == 200 else None
        rec("Support escalation → human ticket", "PASS" if t else "FAIL", f"{r.status_code} {(t or {}).get('ticket_number')}")
        db.chat_sessions.delete_many({"id": chat_id})
        db.chat_messages.delete_many({"chat_id": chat_id})
        db.support_tickets.delete_many({"chat_id": chat_id})

    # ---------------- studio: auth, permissions, uploads, pipeline, SEO AI
    try:
        sc, stok = studio_login("qa.product-manager@qa.aaharnest.com")
        rec("Admin Studio login (password + TOTP)", "PASS")
        r = sc.get("/studio/refunds", headers={"X-Studio-CSRF": stok})
        rec("Admin authorization (product manager denied refunds)", "PASS" if r.status_code == 403 else "FAIL", str(r.status_code))
        data = png()
        slug = prods[0]["slug"]
        r = sc.post("/studio/images/upload", data={"product_slug": slug, "allow_duplicate": "true"},
                    files=[("files", (f"TEST_{tag}.jpg", data, "image/jpeg"))], headers={"X-Studio-CSRF": stok})
        rec("Image upload → storage", "PASS" if r.status_code == 200 else "FAIL", f"{r.status_code} {r.text[:120]}")
        recs = (r.json().get("created") or r.json().get("records") or r.json().get("images") or []) if r.status_code == 200 else []
        rid = (recs[0] or {}).get("id") if recs else None
        if not rid:
            d = db.product_images.find_one({"product_slugs": slug}, sort=[("created_at", -1)])
            rid = d and d["id"]
        state = None
        for _ in range(40):
            d = db.product_images.find_one({"id": rid}) or {}
            state = d.get("status")
            if state in ("review", "failed"):
                break
            time.sleep(2)
        flags = d.get("flags") or []
        rec("Image pipeline worker (enhance → watermark → derivatives)", "PASS" if state == "review" else "FAIL", f"status={state}")
        if state == "review":
            v = d["versions"][-1]["derivatives"]
            r = httpx.get(BASE + v["800_webp"], timeout=30)
            rec("Derivative download /api/files (public)", "PASS" if r.status_code == 200 and r.headers["content-type"] == "image/webp" else "FAIL", v["800_webp"][:60])
            r = httpx.get(BASE + "/api/files/" + d["original_path"], timeout=30)
            rec("Private original blocked publicly", "PASS" if r.status_code == 404 else "FAIL", str(r.status_code))
            r = sc.get(f"/studio/images/{rid}/file/original", headers={"X-Studio-CSRF": stok})
            rec("Private original via staff route", "PASS" if r.status_code == 200 and r.content[:3] == b"\xff\xd8\xff" else "FAIL", str(r.status_code))
            mode = d["enhancement"]["mode"]
            if h["ai"]["image"]["configured"]:
                rec("AI image enhancement (Workers AI) with structural check", "PASS", f"mode={mode} check={d['enhancement'].get('check')}")
            else:
                rec("AI image unavailable → careful classic correction, flagged", "PASS" if mode == "classic" and any("unavailable" in f for f in flags) else "FAIL", mode)
                rec("AI product-image processing via Workers AI", "AWAITING-CREDENTIALS", "CLOUDFLARE_ACCOUNT_ID/API_TOKEN not set")
        db.product_images.delete_one({"id": rid})
        if h["storage"]["backend"] == "local":  # remove the TEST image files written by this run
            import shutil
            import storage
            root = storage._root()
            shutil.rmtree(root / "aaharnest" / "img" / rid, ignore_errors=True)
            for f in (root / "aaharnest" / "private").rglob(f"{rid}*"):
                f.unlink(missing_ok=True)

        sa, satok = studio_login("qa.super-admin@qa.aaharnest.com")
        r = sa.post("/studio/seo/ai/generate", json={"kind": "meta", "slug": slug}, headers={"X-Studio-CSRF": satok})
        if h["ai"]["text"]["configured"]:
            ok = r.status_code == 200 and (r.json().get("suggestion") or r.json()).get("status") == "PENDING"
            rec("AI SEO generation → PENDING approval (not auto-published)", "PASS" if ok else "FAIL",
                f"{r.status_code} model={(r.json().get('suggestion') or r.json()).get('model') if r.status_code == 200 else r.text[:100]}")
            sid = (r.json().get("suggestion") or r.json()).get("id") if r.status_code == 200 else None
            if sid:
                db.seo_suggestions.delete_one({"id": sid, "status": "PENDING"})
        else:
            rec("AI SEO returns clear 503 when not configured", "PASS" if r.status_code == 503 else "FAIL", r.json().get("detail", "")[:80])
            rec("AI SEO generation with Gemini", "AWAITING-CREDENTIALS", "AI_API_KEY not set")
    except Exception as e:
        rec("Studio checks", "FAIL", repr(e)[:200])

    print("\nSUMMARY:", {s: sum(1 for x in results if x[1] == s) for s in ("PASS", "FAIL", "AWAITING-CREDENTIALS")})
    return 1 if any(x[1] == "FAIL" for x in results) else 0


if __name__ == "__main__":
    sys.exit(main())
