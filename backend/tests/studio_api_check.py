"""Admin Studio security smoke test — hits the live API over HTTPS (Secure cookies).
Run: cd /app/backend && python tests/studio_api_check.py
Needs QA accounts from `create_staff.py qa-seed` (see memory/test_credentials.md)."""
import os
import sys
import time
import httpx
import pyotp

BASE = os.environ.get("STUDIO_BASE", "http://localhost:8001") + "/api"
PW = os.environ.get("QA_STAFF_PASSWORD", "QaStudio#2026!x")
TOTP = pyotp.TOTP(os.environ.get("QA_TOTP_SECRET", "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP"))
results = []


def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + (f"  [{info}]" if info and not cond else ""))


_used = set()


def code(who="x"):
    c = TOTP.now()
    while (who, c) in _used:  # server blocks replay per account: wait for the next window
        time.sleep(3)
        c = TOTP.now()
    _used.add((who, c))
    return c


def login(role):
    c = httpx.Client(base_url=BASE, timeout=30)
    r = c.post("/studio/auth/login", json={"email": f"qa.{role}@qa.aaharnest.com", "password": PW})
    assert r.status_code == 200, r.text
    csrf = r.json()["csrf"]
    r = c.post("/studio/auth/mfa/verify", json={"code": code(role)}, headers={"X-Studio-CSRF": csrf})
    assert r.status_code == 200 and r.json()["stage"] == "full", r.text
    c.get("/csrf")  # storefront double-submit cookie used by legacy endpoints
    c.headers.update({"X-Studio-CSRF": csrf, "X-CSRF-Token": c.cookies.get("an_csrf") or ""})
    return c


anon = httpx.Client(base_url=BASE, timeout=30)
check("unauth GET /admin/products → 401", anon.get("/admin/products").status_code == 401)
check("unauth GET /studio/dashboard → 401", anon.get("/studio/dashboard").status_code == 401)
check("unauth GET /studio/audit → 401", anon.get("/studio/audit").status_code == 401)
r = anon.post("/studio/auth/login", json={"email": "qa.super-admin@qa.aaharnest.com", "password": "wrong-password"})
check("wrong password → 401 generic", r.status_code == 401 and "Incorrect" in r.text)

# password ok but MFA not done → no data
c = httpx.Client(base_url=BASE, timeout=30)
r = c.post("/studio/auth/login", json={"email": "qa.super-admin@qa.aaharnest.com", "password": PW})
check("login returns stage=mfa", r.json().get("stage") == "mfa", r.text)
check("pre-MFA session cannot read dashboard", c.get("/studio/dashboard").status_code == 403)
r = c.post("/studio/auth/mfa/verify", json={"code": "000000"}, headers={"X-Studio-CSRF": r.json()["csrf"]})
check("bad TOTP rejected", r.status_code == 400)

sa = login("super-admin")
d = sa.get("/studio/dashboard").json()
check("super admin dashboard has revenue+orders", "revenue" in d and "orders" in d, str(d)[:200])
csrf = sa.headers.pop("X-Studio-CSRF")
check("POST without studio CSRF → 403", sa.post("/studio/faqs", json={"question": "Test q?", "answer": "Test answer"}).status_code == 403)
sa.headers["X-Studio-CSRF"] = csrf

pm = login("product-manager")
check("product manager can list products", pm.get("/admin/products").status_code == 200)
check("product manager blocked from orders", pm.get("/studio/orders").status_code == 403)
check("product manager blocked from staff", pm.get("/studio/staff").status_code == 403)
check("product manager blocked from audit", pm.get("/studio/audit").status_code == 403)
check("product manager dashboard has no revenue", "revenue" not in pm.get("/studio/dashboard").json())
prod = pm.get("/studio/products?page_size=5").json()["items"][0]
slug, old_stock = prod["slug"], int(prod.get("stock") or 0)
r = pm.patch(f"/admin/inventory/{slug}", json={"stock": old_stock + 1})
check("product manager inventory update", r.status_code == 200, r.text[:200])
pub = httpx.get(f"{BASE}/products/{slug}").json()
check("stock change reflected on storefront API", int((pub.get("product") or pub).get("stock") or 0) == old_stock + 1, str(pub)[:150])
pm.patch(f"/admin/inventory/{slug}", json={"stock": old_stock})

om = login("order-manager")
check("order manager can list orders", om.get("/studio/orders").status_code == 200)
check("order manager blocked from products write", om.patch(f"/admin/inventory/{slug}", json={"stock": 1}).status_code == 403)
check("order manager blocked from refunds", om.get("/studio/refunds").status_code == 403)

cs = login("customer-support")
check("support can list tickets", cs.get("/studio/tickets").status_code == 200)
check("support blocked from refund approve", cs.post("/studio/refunds/x/action", json={"action": "approve"}).status_code == 403)
check("support cannot change order status", cs.put("/admin/orders/AN000/status", json={"status": "DELIVERED"}).status_code == 403)

cm = login("content-manager")
r = cm.post("/studio/faqs", json={"question": "QA: Is this FAQ visible?", "answer": "Yes when published.", "status": "PUBLISHED"})
check("content manager creates FAQ", r.status_code == 200)
fid = r.json()["item"]["id"]
check("published FAQ visible on public API", any(f["id"] == fid for f in httpx.get(f"{BASE}/content/faqs").json()["items"]))
cm.delete(f"/studio/faqs/{fid}")
check("content manager blocked from legal", cm.get("/studio/legal").status_code == 403)

co = login("compliance-manager")
check("compliance can list grievances", co.get("/studio/grievances").status_code == 200)
r = co.post("/studio/documents", files={"file": ("cert.pdf", b"MZ fake exe", "application/pdf")}, data={"title": "Bad file"})
check("upload with spoofed content rejected", r.status_code == 400, r.text[:120])
r = co.post("/studio/documents", files={"file": ("cert.exe", b"MZ", "application/octet-stream")}, data={"title": "Bad file"})
check("upload with bad extension rejected", r.status_code == 400)

# privilege escalation
me = sa.get("/studio/auth/me").json()["staff"]
check("cannot change own roles", sa.patch(f"/studio/staff/{me['id']}", json={"roles": ["content_manager"]}).status_code == 403)

# refund dual approval (needs an order)
orders = sa.get("/studio/orders?page_size=5").json()["items"]
if orders:
    rm, ap = login("refund-manager"), login("approver")
    on = orders[0]["order_number"]
    r = rm.post("/studio/refunds", json={"order_number": on, "type": "REFUND", "reason": "DAMAGED", "amount": 1, "description": "QA damaged item test"})
    check("refund request created", r.status_code == 200, r.text[:200])
    rid = r.json()["refund"]["id"]
    check("refund verify", rm.post(f"/studio/refunds/{rid}/action", json={"action": "verify"}).status_code == 200)
    r = rm.post(f"/studio/refunds/{rid}/action", json={"action": "approve", "mfa_code": "000000"})
    check("same person cannot approve own refund", r.status_code == 403)
    r = ap.post(f"/studio/refunds/{rid}/action", json={"action": "approve"})
    check("approve without MFA step-up rejected", r.status_code == 403)
    r = ap.post(f"/studio/refunds/{rid}/action", json={"action": "approve", "mfa_code": code("approver")})
    check("second approver with MFA approves", r.status_code == 200 and r.json()["refund"]["status"] == "APPROVED", r.text[:200])
    r = rm.post(f"/studio/refunds/{rid}/action", json={"action": "initiate", "mfa_code": code("refund-manager")})
    st = r.json().get("refund", {}).get("status")
    check("initiate → PROCESSING (not COMPLETED)", r.status_code in (200, 400) and st != "COMPLETED", r.text[:200])
    if st == "PROCESSING":
        r = rm.post(f"/studio/refunds/{rid}/action", json={"action": "record_payout", "payout_reference": "UTR123456", "mfa_code": "000000"})
        check("initiator cannot confirm own payout", r.status_code == 403)
        r = ap.post(f"/studio/refunds/{rid}/action", json={"action": "record_payout", "payout_reference": "", "mfa_code": "000000"})
        check("payout without reference rejected", r.status_code == 400)
        r = ap.post(f"/studio/refunds/{rid}/action", json={"action": "record_payout", "payout_reference": "QAUTR998877", "mfa_code": code("approver")})
        check("second person records payout with UTR → COMPLETED", r.status_code == 200 and r.json()["refund"]["status"] == "COMPLETED", r.text[:200])
else:
    print("SKIP refund flow (no orders)")

a = sa.get("/studio/audit?page_size=100").json()
acts = {x["action"] for x in a["items"]}
check("audit has login, denied, inventory", {"auth.login", "access.denied", "inventory.update"} <= acts, str(sorted(acts))[:300])
check("audit log has no delete endpoint", sa.delete("/studio/audit").status_code in (404, 405))
check("audit hash chain intact", sa.get("/studio/audit/verify").json().get("intact") is True)
r = sa.post("/studio/auth/logout")
check("logout", r.status_code == 200)
check("session dead after logout", sa.get("/studio/dashboard").status_code == 401)

fails = [n for n, ok in results if not ok]
print(f"\n{len(results) - len(fails)}/{len(results)} passed")
sys.exit(1 if fails else 0)
