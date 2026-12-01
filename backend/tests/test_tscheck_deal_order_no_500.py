"""Criterion: Ordering a 'Today Only' deal product works (previous 500 bug).
cold-pressed-sesame-oil is a live deal with deal_stock=null. POST /api/orders with it
in cart must succeed, not 500. Uses a temp TEST_ user; stock/sales_count restored after."""
import sys
sys.path.insert(0, "/app/backend/tests")
from iter8_helpers import BASE, mdb, make_user, cleanup_user, restock  # noqa: E402

SLUG = "cold-pressed-sesame-oil"
ADDR = {"full_name": "TEST Deal Buyer", "mobile": "9876543299", "address": "12 Tscheck Lane",
        "city": "Bhubaneswar", "state": "Odisha", "pincode": "751002"}


def test_deal_product_order_succeeds_no_500():
    p = mdb.products.find_one({"slug": SLUG}, {"_id": 0})
    assert p and p.get("is_todays_deal") and p.get("deal_stock") is None, p
    s, uid, _ = make_user("dealorder")
    try:
        r = s.post(f"{BASE}/cart/items", json={"slug": SLUG, "qty": 1})
        assert r.status_code == 200, r.text
        r = s.post(f"{BASE}/orders", json={"address": ADDR, "payment_method": "cod", "donation_amount": 0, "save_address": True})
        assert r.status_code == 200, r.text
        data = r.json()
        order_number = data["order"]["order_number"]
        assert order_number
        db_order = mdb.orders.find_one({"order_number": order_number})
        assert db_order and db_order["status"] == "PLACED"
        restock(SLUG, 1)
    finally:
        cleanup_user(uid)
