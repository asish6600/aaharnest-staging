# Catalogue change -> auto SEO sync log row (debounced middleware trigger)
import sys, time
sys.path.insert(0, "/app/backend/tests")
from test_growth_ai_studio import login, SLUG

sa = login("super-admin")
inv = sa.get("/admin/inventory", params={"q": SLUG})
print("inventory", inv.status_code)
items = inv.json().get("items", []) if inv.status_code == 200 else []
row = next((i for i in items if i.get("slug") == SLUG), None)
print("row", {k: row.get(k) for k in ("slug", "stock", "out_of_stock")} if row else None)
before = sa.get("/studio/seo/sync/log").json()["log"]
print("log before", len(before), before[0]["reason"] if before else None)
orig = row["stock"] if row else 0
r = sa.patch(f"/admin/inventory/{SLUG}", json={"stock": orig + 1})
print("patch", r.status_code, r.text[:200])
time.sleep(8)
after = sa.get("/studio/seo/sync/log").json()["log"]
print("log after", len(after), after[0]["reason"], after[0]["change_count"], after[0]["changes"][:2], after[0]["merchant"])
ok1 = len(after) == len(before) + 1
r = sa.patch(f"/admin/inventory/{SLUG}", json={"stock": orig})
print("revert", r.status_code)
time.sleep(8)
after2 = sa.get("/studio/seo/sync/log").json()["log"]
print("log after revert", len(after2), after2[0]["reason"])
# rapid double change while sync may be running (lost-update check)
sa.patch(f"/admin/inventory/{SLUG}", json={"stock": orig + 2})
time.sleep(2.3)
sa.patch(f"/admin/inventory/{SLUG}", json={"stock": orig})
time.sleep(10)
final = sa.get("/studio/seo/sync/log").json()["log"]
print("rapid: rows added", len(final) - len(after2), [x["reason"] for x in final[:3]])
idx_note = "final stock matches index?"
print("RESULT auto-trigger:", "PASS" if ok1 and len(after2) == len(after) + 1 else "FAIL")
