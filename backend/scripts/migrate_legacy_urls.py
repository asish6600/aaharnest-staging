#!/usr/bin/env python3
"""Rewrite Emergent-hosted URLs stored in MongoDB to self-hosted equivalents.

1. https://static.prod-images.emergentagent.com/jobs/<job>/images/<hash>.jpeg
       -> /api/media/<hash>.jpeg        (file vendored in backend/assets/media/;
                                         missing files are downloaded first with --download)
2. https://<anything>.preview.emergentagent.com/api/files/<path>
       -> /api/files/<path>             (relative — served by the same-origin /api proxy)

Safety:
* Dry run by default; --apply writes.
* Before a document is changed, its ORIGINAL version is copied into the
  `migration_backups` collection ({collection, doc_id, original, at}). Nothing is deleted.
* Only string values are touched; ids, prices, orders, balances are never modified
  (a URL pattern cannot match them). Re-running is a no-op.

  cd backend && python scripts/migrate_legacy_urls.py                 # dry run
  cd backend && python scripts/migrate_legacy_urls.py --download --apply
"""
import argparse
import re
import sys
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(HERE))

from dotenv import load_dotenv  # noqa: E402

load_dotenv(HERE / ".env")

import os  # noqa: E402

import requests  # noqa: E402
from pymongo import MongoClient  # noqa: E402

from media import LEGACY_CDN, MEDIA_DIR  # noqa: E402

PREVIEW_FILES = re.compile(r"https?://[a-z0-9.-]+\.preview\.emergentagent\.com(/api/files/)")
SKIP = {"migration_backups", "audit_logs", "cron_runs", "sessions", "staff_sessions"}


def fix(s: str, missing: set) -> str:
    def cdn(m):
        name = m.group(1)
        if not (MEDIA_DIR / name).exists():
            missing.add(m.group(0))
        return f"/api/media/{name}"
    s2 = LEGACY_CDN.sub(cdn, s)
    return PREVIEW_FILES.sub(r"\1", s2)


def rewrite(v, missing):
    if isinstance(v, str):
        return fix(v, missing)
    if isinstance(v, dict):
        return {k: rewrite(x, missing) for k, x in v.items()}
    if isinstance(v, list):
        return [rewrite(x, missing) for x in v]
    return v


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--download", action="store_true", help="fetch CDN files not yet in assets/media")
    a = ap.parse_args()
    db = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
    changed, missing = 0, set()
    for name in sorted(db.list_collection_names()):
        if name.startswith("system.") or name in SKIP:
            continue
        n = 0
        for doc in db[name].find({}):
            _id = doc.pop("_id")
            new = rewrite(doc, missing)
            if new == doc:
                continue
            n += 1
            if a.apply:
                db.migration_backups.insert_one({"collection": name, "doc_id": _id, "original": doc,
                                                 "reason": "emergent-url-rewrite", "at": datetime.now(timezone.utc)})
                db[name].replace_one({"_id": _id}, new)
        if n:
            print(f"{name}: {n} document(s) {'updated' if a.apply else 'would change'}")
            changed += n
    if missing:
        print(f"{len(missing)} referenced CDN file(s) are not in backend/assets/media/")
        if a.download:
            MEDIA_DIR.mkdir(parents=True, exist_ok=True)
            for url in sorted(missing):
                try:
                    r = requests.get(url, timeout=60)
                    r.raise_for_status()
                    (MEDIA_DIR / url.rsplit("/", 1)[1]).write_bytes(r.content)
                    print("  downloaded", url.rsplit("/", 1)[1])
                except Exception as e:
                    print("  FAILED", url, type(e).__name__)
        else:
            for url in sorted(missing):
                print("  missing", url)
    print(f"total documents {'updated' if a.apply else 'to change'}: {changed}" + ("" if a.apply else "  (dry run — add --apply)"))


if __name__ == "__main__":
    main()
