import httpx

BASE = "http://localhost:8001/api"


def resolve(alts, lang="en-IN"):
    payload = {"alternatives": [{"transcript": t, "confidence": c} for t, c in alts], "lang": lang}
    return httpx.post(f"{BASE}/search/voice-resolve", json=payload)


def test_ten_spoken_terms_resolve_to_search():
    terms = [
        "Oats", "Rolled oats", "Mustard oil", "Sunflower oil", "Groundnut oil",
        "Coconut oil", "Ragi", "Millets", "Rice", "Dal",
    ]
    for term in terms:
        r = resolve([(term, 0.9)])
        assert r.status_code == 200, f"{term} -> {r.status_code}: {r.text[:200]}"
        data = r.json()
        assert data["action"] == "search", f"{term} -> expected action=search, got {data}"
        assert data["query"] == term.lower(), f"{term} -> expected query={term.lower()}, got {data['query']}"
        assert data["matches"] >= 1, f"{term} -> expected matches>=1, got {data}"


def test_search_for_oats_please_strips_filler_words():
    r = resolve([("search for oats please", 0.9)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "search"
    assert data["query"] == "oats", f"expected query 'oats', got {data}"
    assert data["matches"] >= 1


def test_ground_nut_oil_normalizes_to_groundnut_oil():
    r = resolve([("ground nut oil", 0.9)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "search"
    assert data["query"] == "groundnut oil", f"expected 'groundnut oil', got {data}"
    assert data["matches"] >= 1


def test_hindi_and_odia_terms_resolve_to_search_with_matches():
    r = resolve([("दाल", 0.9)], lang="hi-IN")
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "search", data
    assert data["matches"] > 0, data

    r2 = resolve([("ରାଗି", 0.9)], lang="or-IN")
    assert r2.status_code == 200
    data2 = r2.json()
    assert data2["action"] == "search", data2
    assert data2["matches"] > 0, data2


def test_low_confidence_alternative_with_better_second_alt_corrects_not_silently():
    r = resolve([("votes", 0.55), ("oats", 0.3)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "search", data
    assert data["query"] == "oats", data
    assert data["corrected_from"] == "votes", f"expected corrected_from='votes', got {data}"


def test_single_unmatched_alternative_asks_for_confirmation_never_silent():
    r = resolve([("votes", 0.7)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "confirm", data
    assert data["suggestion"] == "oats", data
    assert data["matches"] == 0, data


def test_misspelled_mustard_oil_suggests_correction():
    r = resolve([("mustered oil", 0.9)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "confirm", data
    assert data["suggestion"] == "mustard oil", data


def test_nonexistent_steel_cut_oats_suggests_oats_not_silent():
    r = resolve([("steel cut oats", 0.9)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "confirm", data
    assert data["suggestion"] == "oats", data


def test_unrelated_phrase_confirms_with_no_suggestion():
    r = resolve([("what is the weather", 0.9)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "confirm", data
    assert data["suggestion"] is None, data


def test_low_confidence_single_match_still_confirms():
    r = resolve([("oats", 0.2)])
    assert r.status_code == 200
    data = r.json()
    assert data["action"] == "confirm", data
    assert data["reason"] == "low-confidence", data


def test_six_alternatives_rejected_422():
    alts = [(c, 0.9 - i * 0.1) for i, c in enumerate(["a", "b", "c", "d", "e", "f"])]
    r = resolve(alts)
    assert r.status_code == 422, f"expected 422 for 6 alternatives, got {r.status_code}: {r.text[:200]}"
