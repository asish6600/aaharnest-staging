import httpx

BASE = "http://localhost:8001/api"


def test_search_multiword_returns_matching_product():
    """GET /api/search?q=foxtail millet (multi-word) should return the foxtail millet product."""
    r = httpx.get(f"{BASE}/search", params={"q": "foxtail millet"})
    assert r.status_code == 200, f"GET /search -> {r.status_code}: {r.text[:200]}"
    data = r.json()
    products = data.get("products", [])
    assert len(products) > 0, f"expected at least one product for 'foxtail millet', got {data}"
    slugs = [p.get("slug") for p in products]
    assert any("foxtail" in (s or "") for s in slugs), f"expected foxtail millet product in results, got {slugs}"


def test_search_nonsense_query_returns_empty():
    """GET /api/search with a nonsense query returns no products (empty state)."""
    r = httpx.get(f"{BASE}/search", params={"q": "zzzqqqxyznonsenseterm123"})
    assert r.status_code == 200, f"GET /search -> {r.status_code}: {r.text[:200]}"
    data = r.json()
    assert data.get("products", []) == [], f"expected empty products list, got {data.get('products')}"
