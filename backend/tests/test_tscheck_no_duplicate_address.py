"""Criterion: No duplicate addresses when reusing a saved address.
Create a tscheck- address via a first COD order (save_address=True), then place a
second COD order reusing the identical address unchanged -> /api/me/addresses count
must stay the same (the existing row is matched/updated, not duplicated)."""
import sys
sys.path.insert(0, "/app/backend/tests")
from iter8_helpers import BASE, make_user, cleanup_user, restock  # noqa: E402

PROD_SLUG = "organic-multigrain-flour"
ADDR = {"full_name": "TEST Reuse Addr", "mobile": "9876500055", "address": "21 Tscheck Reuse Street",
        "apartment": "", "city": "Puri", "state": "Odisha", "pincode": "752001", "label": "", "is_default": False}


def test_reusing_unchanged_address_does_not_duplicate():
    s, uid, _ = make_user("noduplicate")
    try:
        r = s.post(f"{BASE}/cart/items", json={"slug": PROD_SLUG, "qty": 1})
        assert r.status_code == 200, r.text
        r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "cod", "donation_amount": 0, "save_address": True})
        assert r.status_code == 200, r.text
        restock(PROD_SLUG, 1)

        before = s.get(f"{BASE}/me/addresses").json()["addresses"]
        assert len(before) == 1, before
        matched = next(a for a in before if a["mobile"] == ADDR["mobile"])

        r = s.post(f"{BASE}/cart/items", json={"slug": PROD_SLUG, "qty": 1})
        assert r.status_code == 200, r.text
        r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "cod", "donation_amount": 0, "save_address": True})
        assert r.status_code == 200, r.text
        restock(PROD_SLUG, 1)

        after = s.get(f"{BASE}/me/addresses").json()["addresses"]
        assert len(after) == 1, after
        assert after[0]["id"] == matched["id"], (matched, after)
    finally:
        cleanup_user(uid)
