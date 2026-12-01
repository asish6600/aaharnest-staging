"""Test fixture helper: put festival campaigns into a known state (direct DB write, preview only).
  python tests/festival_state.py ending      # Diwali live, ends in 30h  -> countdown chip
  python tests/festival_state.py upcoming    # Diwali draft, Christmas scheduled in 10 days -> teaser
  python tests/festival_state.py both        # Diwali live (ends 30h) + Christmas scheduled
  python tests/festival_state.py restore     # Diwali live 14 days, Christmas draft (demo state)
"""
import asyncio
import sys
from datetime import datetime, timedelta, timezone

sys.path.insert(0, __file__.rsplit("/tests/", 1)[0])
from db import db  # noqa: E402

now = datetime.now(timezone.utc)
iso = lambda d: d.isoformat()


async def main(mode):
    live = {"status": "active", "start_at": iso(now - timedelta(hours=2))}
    if mode in ("ending", "both"):
        await db.campaigns.update_one({"campaign_slug": "festival-diwali"}, {"$set": {**live, "end_at": iso(now + timedelta(hours=30))}})
    if mode == "upcoming":
        await db.campaigns.update_one({"campaign_slug": "festival-diwali"}, {"$set": {"status": "inactive"}})
    if mode in ("upcoming", "both"):
        await db.campaigns.update_one({"campaign_slug": "festival-christmas"}, {"$set": {
            "status": "active", "start_at": iso(now + timedelta(days=10)), "end_at": iso(now + timedelta(days=13)), "priority": 30}})
    if mode == "restore":
        await db.campaigns.update_one({"campaign_slug": "festival-diwali"}, {"$set": {**live, "end_at": iso(now + timedelta(days=14))}})
        await db.campaigns.update_one({"campaign_slug": "festival-christmas"}, {"$set": {"status": "inactive", "start_at": None, "end_at": None, "priority": 10}})
    print(mode, "ok")

asyncio.run(main(sys.argv[1] if len(sys.argv) > 1 else "restore"))
