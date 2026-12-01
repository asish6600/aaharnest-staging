# Cleanup: remove the hi translation for organic-ragi-whole created during UI testing; verify removal
import sys, httpx
sys.path.insert(0, "/app/backend/tests")
from test_growth_ai_studio import login, SLUG, BASE

sa = login("super-admin")
print("delete", sa.delete(f"/studio/seo/translations/{SLUG}/hi").status_code)
print("langs", httpx.get(f"{BASE}/seo/product/{SLUG}", timeout=30).json()["langs"])
print("sitemap has hi product:", f"/hi/product/{SLUG}" in httpx.get(f"{BASE}/sitemap.xml", timeout=30).text)
left = [p for p in sa.get("/studio/seo/geo/prompts").json()["prompts"] if p["prompt"].startswith("TEST_")]
print("leftover TEST_ prompts", len(left))
