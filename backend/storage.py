"""Independent object storage for AaharNest (replaces the Emergent integration proxy).

Backward-compatible interface used across the app (unchanged call sites):

    APP_NAME, MIME_TYPES
    put_object(path, data, content_type) -> {"path", "size", "content_type", "etag"?}
    get_object(path) -> (bytes, content_type)

plus:
    exists(path) -> bool
    presigned_url(path, expires=900) -> str | None   (S3 backend only)
    backend_name() -> "local" | "s3"

Object paths keep the exact keys already stored in MongoDB (e.g.
"aaharnest/products/<uuid>.jpg", "aaharnest/img/<rec>/v1/800.webp",
"aaharnest/private/originals/<rec>.jpg"), so every existing "/api/files/<path>" URL
keeps working once the objects are copied (scripts/migrate_legacy_storage.py).

Backends (STORAGE_BACKEND):
  local (default) — files under STORAGE_LOCAL_ROOT on the VPS persistent disk
                    (default /var/lib/aaharnest/storage — never inside the code/build dir).
  s3              — any S3 API: AWS S3 (default), or S3-compatible via S3_ENDPOINT_URL.
                    Bucket stays private; the API streams files or issues pre-signed URLs.
"""
from __future__ import annotations

import logging
import mimetypes
import os
import re
from pathlib import Path

logger = logging.getLogger("aaharnest.storage")

APP_NAME = "aaharnest"

MIME_TYPES = {
    "jpg": "image/jpeg", "jpeg": "image/jpeg", "png": "image/png",
    "gif": "image/gif", "webp": "image/webp",
}
_EXTRA_MIME = {"avif": "image/avif", "webp": "image/webp", "pdf": "application/pdf", "svg": "image/svg+xml"}

_SAFE = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._\-/]{0,400}$")


class StorageNotFound(FileNotFoundError):
    pass


def backend_name() -> str:
    return (os.environ.get("STORAGE_BACKEND") or "local").strip().lower()


def _clean(path: str) -> str:
    p = (path or "").strip().lstrip("/")
    if not _SAFE.match(p) or ".." in p.split("/") or "//" in p:
        raise ValueError("invalid storage path")
    return p


def guess_type(path: str) -> str:
    ext = path.rsplit(".", 1)[-1].lower() if "." in path else ""
    return MIME_TYPES.get(ext) or _EXTRA_MIME.get(ext) or mimetypes.guess_type(path)[0] or "application/octet-stream"


# ------------------------------------------------------------------ local disk
def _root() -> Path:
    return Path(os.environ.get("STORAGE_LOCAL_ROOT") or "/var/lib/aaharnest/storage").resolve()


def _local_file(path: str) -> Path:
    root = _root()
    f = (root / _clean(path)).resolve()
    if root not in f.parents:
        raise ValueError("invalid storage path")
    return f


def _local_put(path: str, data: bytes, content_type: str) -> dict:
    f = _local_file(path)
    f.parent.mkdir(parents=True, exist_ok=True, mode=0o750)
    tmp = f.with_name(f".{f.name}.tmp")
    with open(tmp, "wb") as fh:
        fh.write(data)
    os.chmod(tmp, 0o640)
    os.replace(tmp, f)  # atomic — readers never see a half-written file
    if content_type and content_type != guess_type(path):
        f.with_name(f.name + ".ctype").write_text(content_type)
    return {"path": _clean(path), "size": len(data), "content_type": content_type}


def _local_get(path: str) -> tuple[bytes, str]:
    f = _local_file(path)
    if not f.is_file():
        raise StorageNotFound(path)
    side = f.with_name(f.name + ".ctype")
    ctype = side.read_text().strip() if side.exists() else guess_type(path)
    return f.read_bytes(), ctype


# ------------------------------------------------------------------ S3 / S3-compatible
_s3 = None


def _bucket() -> str:
    b = (os.environ.get("S3_BUCKET") or "").strip()
    if not b:
        raise RuntimeError("S3_BUCKET is not configured")
    return b


def _key(path: str) -> str:
    prefix = (os.environ.get("S3_KEY_PREFIX") or "").strip().strip("/")
    return f"{prefix}/{_clean(path)}" if prefix else _clean(path)


def _client():
    global _s3
    if _s3 is None:
        import boto3
        from botocore.config import Config
        region = os.environ.get("AWS_REGION") or os.environ.get("AWS_DEFAULT_REGION") or "ap-south-1"
        _s3 = boto3.client(
            "s3",
            region_name=region,
            # regional endpoint so pre-signed SigV4 URLs work outside us-east-1 (e.g. ap-south-1)
            endpoint_url=(os.environ.get("S3_ENDPOINT_URL") or f"https://s3.{region}.amazonaws.com"),
            config=Config(signature_version="s3v4", s3={"addressing_style": "virtual"},
                          retries={"max_attempts": 4, "mode": "standard"},
                          connect_timeout=10, read_timeout=60),
        )  # credentials: AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY env, or an instance role
    return _s3


def _s3_put(path: str, data: bytes, content_type: str) -> dict:
    extra = {}
    if (os.environ.get("S3_SSE") or "AES256").strip().lower() != "none":
        extra["ServerSideEncryption"] = os.environ.get("S3_SSE") or "AES256"
    r = _client().put_object(Bucket=_bucket(), Key=_key(path), Body=data, ContentType=content_type, **extra)
    return {"path": _clean(path), "size": len(data), "content_type": content_type, "etag": (r.get("ETag") or "").strip('"')}


def _s3_get(path: str) -> tuple[bytes, str]:
    from botocore.exceptions import ClientError
    try:
        r = _client().get_object(Bucket=_bucket(), Key=_key(path))
    except ClientError as e:
        if e.response.get("Error", {}).get("Code") in ("NoSuchKey", "404", "NotFound"):
            raise StorageNotFound(path) from e
        raise
    return r["Body"].read(), r.get("ContentType") or guess_type(path)


# ------------------------------------------------------------------ public interface
def put_object(path: str, data: bytes, content_type: str) -> dict:
    content_type = content_type or guess_type(path)
    if backend_name() == "s3":
        return _s3_put(path, data, content_type)
    return _local_put(path, data, content_type)


def get_object(path: str) -> tuple[bytes, str]:
    if backend_name() == "s3":
        return _s3_get(path)
    return _local_get(path)


def exists(path: str) -> bool:
    try:
        if backend_name() == "s3":
            from botocore.exceptions import ClientError
            try:
                _client().head_object(Bucket=_bucket(), Key=_key(path))
                return True
            except ClientError:
                return False
        return _local_file(path).is_file()
    except ValueError:
        return False


def presigned_url(path: str, expires: int = 900, download_name: str | None = None) -> str | None:
    """Short-lived direct link for private documents (S3 only; local returns None → stream via API)."""
    if backend_name() != "s3":
        return None
    params = {"Bucket": _bucket(), "Key": _key(path)}
    if download_name:
        params["ResponseContentDisposition"] = f'attachment; filename="{download_name}"'
    return _client().generate_presigned_url("get_object", Params=params, ExpiresIn=max(60, min(expires, 3600)))


def check() -> dict:
    """Health probe (no secrets)."""
    try:
        if backend_name() == "s3":
            _client().head_bucket(Bucket=_bucket())
        else:
            root = _root()
            root.mkdir(parents=True, exist_ok=True, mode=0o750)
            if not os.access(root, os.W_OK):
                raise PermissionError(f"{root} is not writable")
        return {"backend": backend_name(), "ok": True}
    except Exception as e:
        logger.error("storage check failed: %s", type(e).__name__)
        return {"backend": backend_name(), "ok": False, "error": type(e).__name__}
