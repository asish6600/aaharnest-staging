"""Self-hosted static brand/catalogue media (replaces static.prod-images.emergentagent.com).

The seed catalogue, recipe photos, farmer cards and the welcome-email banner used to be
hot-linked from Emergent's image CDN. Those files are now vendored into
backend/assets/media/ (same file names = the original content hashes) and served from
GET /api/media/<file>. scripts/migrate_legacy_cdn_urls.py rewrites existing MongoDB
references from the old CDN URLs to /api/media/<file>.
"""
import re
from pathlib import Path

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse

MEDIA_DIR = Path(__file__).parent / "assets" / "media"
MEDIA_PREFIX = "/api/media/"
LEGACY_CDN = re.compile(r"https://static\.prod-images\.emergentagent\.com/jobs/[0-9a-f-]+/images/([0-9a-f]{64}\.(?:jpe?g|png|webp))")
_NAME = re.compile(r"^[0-9a-f]{64}\.(?:jpe?g|png|webp)$")
_TYPES = {"jpg": "image/jpeg", "jpeg": "image/jpeg", "png": "image/png", "webp": "image/webp"}

router = APIRouter(prefix="/api")


def _file(name: str) -> Path:
    if not _NAME.match(name or ""):
        raise FileNotFoundError(name)
    f = MEDIA_DIR / name
    if not f.is_file():
        raise FileNotFoundError(name)
    return f


def read(name: str) -> bytes:
    return _file(name).read_bytes()


@router.get("/media/{name}")
async def serve_media(name: str):
    try:
        f = _file(name)
    except FileNotFoundError:
        raise HTTPException(status_code=404, detail="File not found")
    return FileResponse(f, media_type=_TYPES[name.rsplit(".", 1)[1]],
                        headers={"Cache-Control": "public, max-age=31536000, immutable"})
