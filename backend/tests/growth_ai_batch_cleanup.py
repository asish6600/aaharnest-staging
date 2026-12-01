# Cleanup after Growth AI batch e2e: unpublish the test-approved AI article and remove the AI-approved Odia translation.
import sys
import httpx
sys.path.insert(0, "/app/backend/tests")
from test_growth_ai_batch import login, BASE  # noqa: E402

ART = "how-to-store-millets-flours-and-cold-pressed-oils-at-home"
sa = login("super-admin")
cur = next((a for a in sa.get("/studio/content/articles", params={"q": ART}).json()["items"] if a["slug"] == ART), None)
if cur:
    r = sa.put(f"/studio/content/articles/{ART}", json={"title": cur["title"], "summary": None, "image": None, "body": None, "tags": cur.get("tags") or [], "status": "DRAFT"})
    print("unpublish", r.status_code, r.json().get("item", {}).get("status"))
r = sa.delete("/studio/seo/translations/cold-pressed-mustard-oil/or")
print("delete translation", r.status_code, r.text[:80])
print("public article", httpx.get(f"{BASE}/articles/{ART}", timeout=30).status_code)
sm = httpx.get(f"{BASE}/sitemap.xml", timeout=60).text
print("sitemap /or/product/cold-pressed-mustard-oil present:", "/or/product/cold-pressed-mustard-oil" in sm, "| article present:", ART in sm)
tr = sa.get("/studio/seo/translations").json()
row = next(p for p in tr["products"] if p["slug"] == "cold-pressed-mustard-oil")
print("translations or:", row["langs"].get("or"))
pre = sa.get("/studio/seo/ai/presets", params={"lang": "or", "limit": 20}).json()
mo = next(p for p in pre["top_products"] if p["slug"] == "cold-pressed-mustard-oil")
print("preset mustard:", mo["translated"], mo["draft_pending"])
