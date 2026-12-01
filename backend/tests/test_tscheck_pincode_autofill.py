"""Criterion: PIN autofill fills city and state. GET /api/pincode/{pin}."""
import os
import requests
from dotenv import load_dotenv

load_dotenv("/app/frontend/.env")
load_dotenv("/app/backend/.env")
BASE = os.environ["REACT_APP_BACKEND_URL"].rstrip("/") + "/api"


def test_valid_pin_resolves_delhi():
    r = requests.get(f"{BASE}/pincode/110001")
    assert r.status_code == 200, r.text
    d = r.json()
    assert d.get("found") is True and d.get("state") == "Delhi", d


def test_valid_pin_resolves_bhubaneswar_751002():
    r = requests.get(f"{BASE}/pincode/751002")
    assert r.status_code == 200, r.text
    d = r.json()
    assert d.get("found") is True and d.get("state") == "Odisha", d


def test_invalid_pin_rejected_400():
    r = requests.get(f"{BASE}/pincode/12ab")
    assert r.status_code == 400, r.text
