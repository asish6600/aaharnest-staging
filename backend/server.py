import logging
import os
from contextlib import asynccontextmanager

from fastapi import FastAPI
from starlette.middleware.cors import CORSMiddleware

from db import ensure_indexes
from seed import seed_all
from routes import router
from search_engine import ensure_search_setup
from studio_images import router as studio_images_router
from image_pipeline import start_workers as start_image_workers, stop_workers as stop_image_workers
from media import router as media_router
from admin_routes import router as admin_router
from reviews import router as reviews_router
from growth import router as growth_router
from seo_studio import router as seo_studio_router
from seo_growth import router as seo_growth_router, maybe_trigger as seo_maybe_trigger, schedule_sync as seo_schedule_sync, ensure_indexes as seo_ensure_indexes
from support_bot import router as support_bot_router
from studio_auth import router as studio_auth_router
from studio_ops import router as studio_ops_router, public_router as content_public_router
from studio_security import finish_legacy_audit
from payments import router as payments_router, ensure_indexes as payments_ensure_indexes
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.requests import Request

logging.basicConfig(level=logging.INFO, format="%(asctime)s - %(name)s - %(levelname)s - %(message)s")
logging.getLogger("httpx").setLevel(logging.WARNING)  # request URLs (account ids) stay out of logs
logger = logging.getLogger("aaharnest")


APP_ENV = (os.environ.get("APP_ENV") or "development").strip().lower()
IS_PROD = APP_ENV == "production"


@asynccontextmanager
async def lifespan(app: FastAPI):
    try:
        await ensure_indexes()
        # Seeding is insert-only/idempotent (never drops or overwrites admin-managed data).
        # Set SEED_ON_STARTUP=false to skip it entirely on production.
        if (os.environ.get("SEED_ON_STARTUP") or "true").strip().lower() != "false":
            await seed_all()
        await ensure_search_setup()
        import loyalty, mobile_verify
        await loyalty.ensure_indexes()
        await mobile_verify.ensure_indexes()
        await start_image_workers(2)
        await seo_ensure_indexes()
        await payments_ensure_indexes()
        seo_schedule_sync("startup", delay=10)
        logger.info("AaharNest startup: indexes + seed complete (env=%s)", APP_ENV)
    except Exception as e:
        logger.error(f"Startup error: {e}")
    yield
    # ---- clean shutdown: stop queue workers + pending SEO sync, then close Mongo
    await stop_image_workers()
    try:
        import seo_growth
        t = seo_growth._sync_pending.get("task")
        if t and not t.done():
            t.cancel()
    except Exception:
        pass
    from db import close as close_db
    close_db()
    logger.info("AaharNest shutdown complete")


# No interactive API docs on production (APP_ENV=production).
app = FastAPI(title="AaharNest API", lifespan=lifespan,
              docs_url=None if IS_PROD else "/api/docs", redoc_url=None,
              openapi_url=None if IS_PROD else "/api/openapi.json")
app.include_router(router)
app.include_router(admin_router)
app.include_router(reviews_router)
app.include_router(growth_router)
app.include_router(seo_studio_router)
app.include_router(seo_growth_router)
app.include_router(support_bot_router)
app.include_router(studio_auth_router)
app.include_router(studio_images_router)
app.include_router(studio_ops_router)
app.include_router(content_public_router)
app.include_router(payments_router)
app.include_router(media_router)


@app.get("/api/health")
async def health():
    """Liveness + dependency summary. Never returns secrets."""
    import ai_provider, emailer, storage
    from db import db as _db
    try:
        await _db.command("ping")
        mongo = True
    except Exception:
        mongo = False
    return {"status": "ok" if mongo else "degraded", "env": APP_ENV, "mongo": mongo,
            "storage": storage.check(), "email": emailer.email_status(), "ai": ai_provider.status(),
            "payments": {"razorpay_configured": bool(os.environ.get("RAZORPAY_KEY_ID") and os.environ.get("RAZORPAY_KEY_SECRET")),
                         "live_allowed": os.environ.get("RAZORPAY_ALLOW_LIVE") == "true"}}


class AdminHardening(BaseHTTPMiddleware):
    """Audit legacy /api/admin writes (before/after captured by the auth gate) and
    stop caches or frames from holding admin responses."""
    async def dispatch(self, request: Request, call_next):
        response = await call_next(request)
        path = request.url.path
        if path.startswith("/api/admin") or path.startswith("/api/studio"):
            response.headers["Cache-Control"] = "no-store"
            response.headers["X-Frame-Options"] = "DENY"
            response.headers["X-Content-Type-Options"] = "nosniff"
            response.headers["Referrer-Policy"] = "same-origin"
            if path.startswith("/api/admin"):
                await finish_legacy_audit(request, response.status_code)
            seo_maybe_trigger(request.method, path, response.status_code)
        return response


app.add_middleware(AdminHardening)

# Explicit origins only — CORS is not authorisation, but credentialed requests must
# never be reflected for arbitrary origins. Configure CORS_ORIGINS (comma-separated).
_origins = [o.strip() for o in os.environ.get("CORS_ORIGINS", "").split(",") if o.strip() and o.strip() != "*"]
app.add_middleware(
    CORSMiddleware,
    allow_origins=_origins,
    allow_credentials=True,
    allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"],
    allow_headers=["Content-Type", "X-CSRF-Token", "X-Studio-CSRF", "Authorization"],
)
