#!/usr/bin/env python3
"""Copy stored files out of the legacy Emergent object storage into the new storage backend.

* Collects every object path referenced in MongoDB (any string containing
  "aaharnest/..." with a file extension — product uploads, pipeline originals,
  enhanced bases, derivatives, compliance documents, trust-mark logos).
* Copies each object to the CURRENT backend (STORAGE_BACKEND=local|s3) under the SAME
  path, so every "/api/files/<path>" reference in the database keeps working unchanged.
* Never deletes anything — not in MongoDB, not in the legacy store, not in the target.
  Objects that already exist in the target are skipped (safe to re-run).

Sources (pick one):
  --from-emergent   read from the legacy Emergent storage API. Needs the OLD key in the
                    environment for this run only:  LEGACY_EMERGENT_STORAGE_KEY=sk-emergent-...
                    (run it before the Emergent project is shut down).
  --from-dir DIR    read from a directory export laid out as DIR/<path>.

Default is a dry run. Add --apply to copy.

  cd backend && python scripts/migrate_legacy_storage.py --from-emergent            # dry run
  cd backend && python scripts/migrate_legacy_storage.py --from-emergent --apply
"""
import argparse
import json
import os
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(HERE))

from dotenv import load_dotenv  # noqa: E402

load_dotenv(HERE / ".env")

import requests  # noqa: E402
from pymongo import MongoClient  # noqa: E402

import storage  # noqa: E402

PATH_RE = re.compile(r"(aaharnest/[A-Za-z0-9._\-/]+\.(?:jpe?g|png|gif|webp|avif|pdf))")
LEGACY_URL = (os.environ.get("LEGACY_EMERGENT_STORAGE_URL") or "https://integrations.emergentagent.com").rstrip("/") + "/objstore/api/v1/storage"


def walk(v, out: set):
    if isinstance(v, str):
        out.update(PATH_RE.findall(v))
    elif isinstance(v, dict):
        for x in v.values():
            walk(x, out)
    elif isinstance(v, list):
        for x in v:
            walk(x, out)


def collect(db) -> set:
    paths: set = set()
    for name in db.list_collection_names():
        if name.startswith("system."):
            continue
        for doc in db[name].find({}, {"_id": 0}):
            walk(doc, paths)
    return paths


class Emergent:
    def __init__(self):
        key = os.environ.get("LEGACY_EMERGENT_STORAGE_KEY") or ""
        if not key:
            sys.exit("Set LEGACY_EMERGENT_STORAGE_KEY (the old EMERGENT_LLM_KEY) for this run.")
        r = requests.post(f"{LEGACY_URL}/init", json={"emergent_key": key}, timeout=30)
        r.raise_for_status()
        self.sk = r.json()["storage_key"]

    def get(self, path):
        r = requests.get(f"{LEGACY_URL}/objects/{path}", headers={"X-Storage-Key": self.sk}, timeout=120)
        if r.status_code == 404:
            return None
        r.raise_for_status()
        return r.content, r.headers.get("Content-Type") or storage.guess_type(path)


class Dir:
    def __init__(self, root):
        self.root = Path(root).resolve()

    def get(self, path):
        f = (self.root / path).resolve()
        if self.root not in f.parents or not f.is_file():
            return None
        return f.read_bytes(), storage.guess_type(path)


def main():
    ap = argparse.ArgumentParser()
    src = ap.add_mutually_exclusive_group(required=True)
    src.add_argument("--from-emergent", action="store_true")
    src.add_argument("--from-dir")
    ap.add_argument("--apply", action="store_true")
    a = ap.parse_args()

    db = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
    paths = sorted(collect(db))
    print(f"{len(paths)} object paths referenced in MongoDB; target backend = {storage.backend_name()}")
    todo = [p for p in paths if not storage.exists(p)]
    print(f"{len(paths) - len(todo)} already present in target, {len(todo)} to copy")
    if not a.apply:
        for p in todo[:50]:
            print("  would copy", p)
        print("Dry run only — re-run with --apply to copy.")
        return
    source = Emergent() if a.from_emergent else Dir(a.from_dir)
    report = {"copied": [], "missing_in_source": [], "failed": []}
    for i, p in enumerate(todo, 1):
        try:
            got = source.get(p)
            if got is None:
                report["missing_in_source"].append(p)
                continue
            storage.put_object(p, got[0], got[1])
            report["copied"].append(p)
        except Exception as e:
            report["failed"].append({"path": p, "error": type(e).__name__})
        if i % 25 == 0:
            print(f"  {i}/{len(todo)}")
    out = HERE / "storage_migration_report.json"
    out.write_text(json.dumps(report, indent=2))
    print(f"copied={len(report['copied'])} missing={len(report['missing_in_source'])} failed={len(report['failed'])} -> {out}")


if __name__ == "__main__":
    main()
