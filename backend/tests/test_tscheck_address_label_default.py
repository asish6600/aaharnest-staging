"""Criterion: Address nicknames and default can be set at checkout.
Placing a COD order with a new address labelled 'Parents' and default ticked ->
GET /api/me/addresses returns that address with label 'Parents', is_default true,
and all other addresses for that user are is_default false. Order create does not
validate label strictly (unlike POST /me/addresses), which is what lets 'Parents'
(a checkout-only chip option) through."""
import sys
sys.path.insert(0, "/app/backend/tests")
from iter8_helpers import BASE, make_user, cleanup_user, restock  # noqa: E402

PROD_SLUG = "organic-roasted-makhana"
ADDR1 = {"full_name": "TEST Parents House", "mobile": "9876500011", "address": "3 Tscheck Grandparents Lane",
         "city": "Bhubaneswar", "state": "Odisha", "pincode": "751002", "label": "Parents", "is_default": True}
ADDR2 = {"full_name": "TEST Second Addr", "mobile": "9876500012", "address": "9 Tscheck Second Lane",
         "city": "Cuttack", "state": "Odisha", "pincode": "753001", "label": "Work", "is_default": False}


def test_parents_label_and_default_persist_via_order():
    s, uid, _ = make_user("labeldefault")
    try:
        r = s.post(f"{BASE}/cart/items", json={"slug": PROD_SLUG, "qty": 1})
        assert r.status_code == 200, r.text
        r = s.post(f"{BASE}/orders", json={"address": ADDR1, "payment_method": "cod", "donation_amount": 0, "save_address": True})
        assert r.status_code == 200, r.text
        restock(PROD_SLUG, 1)

        r = s.get(f"{BASE}/me/addresses")
        assert r.status_code == 200, r.text
        addrs = r.json()["addresses"]
        a1 = next((a for a in addrs if a["mobile"] == ADDR1["mobile"]), None)
        assert a1, addrs
        assert a1["label"] == "Parents" and a1["is_default"] is True, a1

        # second order with a different default address -> first one must flip to non-default
        r = s.post(f"{BASE}/cart/items", json={"slug": PROD_SLUG, "qty": 1})
        assert r.status_code == 200, r.text
        addr2 = {**ADDR2, "is_default": True}
        r = s.post(f"{BASE}/orders", json={"address": addr2, "payment_method": "cod", "donation_amount": 0, "save_address": True})
        assert r.status_code == 200, r.text
        restock(PROD_SLUG, 1)

        r = s.get(f"{BASE}/me/addresses")
        addrs = r.json()["addresses"]
        a1b = next((a for a in addrs if a["mobile"] == ADDR1["mobile"]), None)
        a2b = next((a for a in addrs if a["mobile"] == ADDR2["mobile"]), None)
        assert a1b and a1b["is_default"] is False, a1b
        assert a2b and a2b["is_default"] is True and a2b["label"] == "Work", a2b
    finally:
        cleanup_user(uid)


def test_account_page_add_address_rejects_parents_label_bug():
    """BUG candidate: the Account 'Add address' form (and checkout's Edit-save path) both
    offer a 'Parents' chip (data-testid address-label-parents / checkout-label-parents),
    but POST /me/addresses validates label against only Home/Work/Other and 400s on 'Parents'.
    This is inconsistent with the checkout new-address flow (via /orders) which accepts it."""
    s, uid, _ = make_user("acctlabel")
    try:
        body = {"full_name": "TEST Account Parents", "mobile": "9876500013", "address": "7 Tscheck Acct Lane",
                "city": "Bhubaneswar", "state": "Odisha", "pincode": "751002", "label": "Parents", "is_default": False}
        r = s.post(f"{BASE}/me/addresses", json=body)
        assert r.status_code == 200, (
            f"Expected 200 (UI offers 'Parents' as a valid chip on the Account addresses page), "
            f"got {r.status_code}: {r.text}"
        )
    finally:
        cleanup_user(uid)
