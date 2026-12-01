# Measure latency of auto-sync after a catalogue change
import sys, time
sys.path.insert(0, "/app/backend/tests")
from test_growth_ai_studio import login, SLUG

sa = login("super-admin")
orig = next(i for i in sa.get("/admin/inventory", params={"q": SLUG}).json()["items"] if i["slug"] == SLUG)["stock"]
for val in (orig + 1, orig):
    n0 = len(sa.get("/studio/seo/sync/log").json()["log"])
    t0 = time.time()
    sa.patch(f"/admin/inventory/{SLUG}", json={"stock": val})
    lat = None
    while time.time() - t0 < 25:
        time.sleep(1)
        if len(sa.get("/studio/seo/sync/log").json()["log"]) > n0:
            lat = round(time.time() - t0, 1); break
    print("stock", val, "latency", lat)
