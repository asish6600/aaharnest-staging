"""Criterion: Account page accepts the 'Parents' address label (iteration 9).
POST /api/me/addresses and PUT /api/me/addresses/{id} with label 'Parents' -> 200
and the label is stored; an invalid label like 'Friend' still -> 400.
"""
import sys
sys.path.insert(0, "/app/backend/tests")
from iter8_helpers import BASE, make_user, cleanup_user  # noqa: E402


def test_put_address_accepts_parents_label_rejects_invalid():
    s, uid, _ = make_user("putlabel")
    try:
        body = {"full_name": "TEST Put Addr", "mobile": "9876500021", "address": "11 Tscheck Put Lane",
                "city": "Bhubaneswar", "state": "Odisha", "pincode": "751002", "label": "Home", "is_default": False}
        r = s.post(f"{BASE}/me/addresses", json=body)
        assert r.status_code == 200, r.text
        addr_id = r.json().get("id") or r.json().get("address", {}).get("id")
        if not addr_id:
            # fall back: fetch list and find by mobile
            r2 = s.get(f"{BASE}/me/addresses")
            addrs = r2.json()["addresses"]
            addr_id = next(a["id"] for a in addrs if a["mobile"] == body["mobile"])

        # PUT with 'Parents' label -> 200 and stored
        update = {**body, "label": "Parents"}
        r = s.put(f"{BASE}/me/addresses/{addr_id}", json=update)
        assert r.status_code == 200, r.text

        r = s.get(f"{BASE}/me/addresses")
        addrs = r.json()["addresses"]
        a = next((x for x in addrs if x["id"] == addr_id), None)
        assert a, addrs
        assert a["label"] == "Parents", a

        # PUT with invalid label 'Friend' -> 400
        bad = {**body, "label": "Friend"}
        r = s.put(f"{BASE}/me/addresses/{addr_id}", json=bad)
        assert r.status_code == 400, r.text

        # POST with invalid label 'Friend' -> 400 too
        bad_post = {**body, "mobile": "9876500022", "label": "Friend"}
        r = s.post(f"{BASE}/me/addresses", json=bad_post)
        assert r.status_code == 400, r.text
    finally:
        cleanup_user(uid)
