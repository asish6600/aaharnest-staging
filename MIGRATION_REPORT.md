# AaharNest: Emergent Independence Migration Report

**Result:** the application no longer imports, calls or requires any Emergent package, proxy, managed email, managed storage, image CDN, analytics or cron service. It installs from standard PyPI and npm on a clean Python 3.12 virtual environment and starts with only `backend/.env`.

Every external service that remains is the owner's own account with its own credentials:
- Gemini
- Cloudflare Workers AI
- Resend
- Razorpay
- optional: AWS S3, MSG91, Perplexity and Google

---

## 1. Emergent dependency inventory

| # | Found in | What it was | Used for | Migration (status) |
|---|---|---|---|---|
| 1 | `backend/requirements.txt` | `emergentintegrations==0.2.2` (private index) | LLM and image client | **Removed**. No import remains anywhere. |
| 2 | `backend/image_pipeline.py` | `LlmChat` → Gemini `gemini-3.1-flash-image-preview` via `EMERGENT_LLM_KEY` | conservative product-photo retouch | **Replaced** by Cloudflare Workers AI (`ai_provider.edit_image`). Prompt, structural check, fallback, queue and workers unchanged. |
| 3 | `backend/seo_growth.py` | `LlmChat` → Claude via `EMERGENT_LLM_KEY` (`SEO_AI_MODEL`) | SEO meta, FAQ, descriptions, keywords, articles, translations | **Replaced** by Gemini REST (`ai_provider.generate_text`, JSON mode). Approval workflow (PENDING → approve/reject), rate limit and claim rules unchanged. |
| 4 | `backend/support_bot.py` | `LlmChat` → Claude via `EMERGENT_LLM_KEY` | multilingual support chatbot | **Replaced** by Gemini. Knowledge base, 7 languages, intents, ticket escalation, history and rule-based fallback unchanged. |
| 5 | `backend/emailer.py` | `https://integrations.emergentagent.com/api/v1/email/send` + `EMERGENT_EMAIL_KEY` | OTP, welcome, order status, invoices (PDF), payment reminders, tickets, refunds | **Replaced** by the Resend API (own key and domain). Templates and guardrail unchanged. Retries, idempotency and masked logging added. |
| 6 | `backend/storage.py` | Emergent object storage via `INTEGRATION_PROXY_URL` + `EMERGENT_LLM_KEY` | product uploads, pipeline originals and derivatives, compliance docs, trust logos | **Replaced** by local VPS disk (default) or S3/S3-compatible storage. Same interface and same object paths. Migration script added. |
| 7 | `backend/emailer.py`, `seed.py`, `catalog_images.json`, `odia_recipes.py`, `frontend/src/pages/Home.jsx`, `Pages.jsx` | 121 images hot-linked from `static.prod-images.emergentagent.com` | catalogue, recipe and farmer photos, email banner | **Vendored** into `backend/assets/media/` (served at `/api/media/`) and `frontend/public/images/media/`. DB rewrite script added. |
| 8 | `frontend/public/index.html` | `assets.emergent.sh/scripts/emergent-main.js` | Emergent preview runtime script | **Removed** |
| 9 | `frontend/public/index.html` | PostHog snippet with Emergent's project key, `api_host: ap.emergent.sh` | Emergent analytics and session recording | **Removed**. The store's own GA4/GTM/AdSense integration (Admin Studio) is unaffected. |
| 10 | `frontend/package.json`, `yarn.lock`, `craco.config.js` | `@emergentbase/overlay`, `@emergentbase/visual-edits` (tarballs from assets.emergent.sh) | dev-only error overlay and visual editor | **Removed** from the manifest, lockfile and craco config. |
| 11 | `frontend/.env`, `public/robots.txt`, `backend/.env` | hard-coded `*.preview.emergentagent.com` URLs (backend URL, CORS, APP_URL, sitemap) | environment config | **Replaced** by env templates for `aaharnest.com`. robots.txt is generated at build time from `REACT_APP_SITE_URL`. |
| 12 | `.emergent/crons.yml`, `.emergent/cron/*` | Emergent webhook-cron (`ea.int.apis.emergentagent.com`) | seo-monitor, seo-sync, geo-perplexity, payments-expire | **Replaced** by `/etc/cron.d/aaharnest` + `deploy/cron/aaharnest-cron.sh`. Same endpoints, Bearer secret and idempotency. |
| 13 | `backend/mobile_verify.py`, `studio_ops.py` (`is_preview_host`), `seo_studio.py` | preview-host checks (`*.preview.emergentagent.com`) | show the dev SMS code and placeholder trust marks on preview | **Kept as inert compatibility code**, now hard-disabled when `APP_ENV=production`, so header spoofing cannot trigger it. |
| 14 | `backend/tests/*.py` | default base URLs pointing at old preview hosts | test targets | **Replaced** with `http://localhost:8001` defaults (env-overridable). |
| 15 | `/etc/supervisor` `INTEGRATION_PROXY_URL`, overlay env | platform process manager | preview only | **Not needed** on the VPS (systemd unit provided). The app no longer reads `INTEGRATION_PROXY_URL`. |
| 16 | `memory/*.md`, `test_reports/*.json` | historical notes mentioning Emergent keys | documentation | Informational only (no runtime effect). Superseded by this report and DEPLOYMENT.md. |

Not Emergent-dependent (kept as is):
- India Post public PIN directory (`api.postalpincode.in`): free, no key, used only to pre-fill city and state. If it is down, checkout still works.
- Google APIs (Search Console, Analytics, Merchant)
- Razorpay
- MSG91
- Perplexity
- Unsplash images in some seeded articles (third-party hot links; replace them in the Studio if you prefer self-hosting)

**Authentication was never Emergent-managed.** Customer email OTP and password login use argon2 sessions plus CSRF double-submit cookies. Admin Studio uses separate staff accounts with TOTP MFA, Fernet-encrypted secrets and an audit chain. Both remain unchanged.

## 2. Files changed

**New**
- `backend/ai_provider.py`: Gemini text and Cloudflare Workers AI image adapters. Env-configurable, with retries and timeouts, typed errors and no fabricated output.
- `backend/media.py`: `/api/media/<file>` for the vendored images.
- `backend/assets/media/*.jpeg`: 121 vendored images.
- `frontend/public/images/media/*.jpeg`: 3 images.
- `backend/scripts/migrate_legacy_storage.py`, `backend/scripts/migrate_legacy_urls.py`
- `backend/tests/selfhost_smoke.py`
- `backend/.env.example`, `frontend/.env.production.example`, `backend/requirements-dev.txt`
- `deploy/systemd/aaharnest-api.service`, `deploy/nginx/cloudpanel-vhost-snippets.conf`, `deploy/cron/aaharnest.crontab`, `deploy/cron/aaharnest-cron.sh`, `deploy/backup/backup.sh`, `deploy/backup/restore.sh`
- `DEPLOYMENT.md`, `MIGRATION_REPORT.md`

**Modified (backend)**
- `storage.py`: rewritten. Local or S3 backends, path-traversal guard, atomic `0640` writes, `presigned_url()`, `check()`.
- `emailer.py`: Resend transport. Templates unchanged.
- `image_pipeline.py`: Workers AI adapter, `/api/media` sources, legacy cached enhancement versions honoured, `stop_workers()`.
- `support_bot.py`, `seo_growth.py`: Gemini via `ai_provider`.
- `server.py`: media router, `/api/health`, `APP_ENV` (docs off in production), `SEED_ON_STARTUP`, clean shutdown of workers, the SEO task and Mongo.
- `db.py`: server-selection timeout and `close()`.
- `routes.py`, `studio_ops.py`: storage calls moved off the event loop. Preview checks are production-guarded.
- `mobile_verify.py`: removed the constant OTP-hash fallback key. The dev code is never shown in production.
- `create_staff.py`: QA seed refuses `APP_ENV=production`.
- `seed.py`, `catalog_images.json`, `odia_recipes.py`: self-hosted image URLs.
- `requirements.txt`: cleaned (see §4).
- `tests/*.py`: no hard-coded preview hosts. **The real Super Admin password was hard-coded in 9 test files.** It now comes from the `ADMIN_PASSWORD` environment variable. Treat the old password as exposed and change it.

**Modified (frontend)**
- `public/index.html`: Emergent script and analytics removed.
- `package.json`, `yarn.lock`, `craco.config.js`: `@emergentbase/*` removed.
- `src/lib/api.js`, `src/studio/api.js`, `src/pages/Admin.jsx`, `src/studio/pages/Content.jsx`, `src/studio/pages/Catalog.jsx`: an empty `REACT_APP_BACKEND_URL` means same-origin `/api`.
- `src/pages/Home.jsx`, `src/pages/Pages.jsx`: local images.

**Modified (repository)**
- `.gitignore`: `.env*` ignored except `*.example`; runtime data, build output and `.emergent/` ignored.

No UI design, copy, routes, translations or business logic were changed.

## 3. Environment variables

The complete list is in `backend/.env.example` and `frontend/.env.production.example`.

**No longer read:**
- `EMERGENT_LLM_KEY`
- `EMERGENT_EMAIL_KEY`
- `INTEGRATION_PROXY_URL`

`SEO_AI_MODEL` and `SUPPORT_BOT_MODEL` now take Gemini model ids. Old `claude-*` values are ignored and fall back to `AI_MODEL`.

## 4. Dependencies

**Removed from production requirements:**
- `emergentintegrations` (private, Emergent-only)
- `requests-oauthlib`, `passlib`, `bcrypt`, `pyjwt`, `python-jose`, `pandas`, `jq`, `typer`: not imported anywhere
- `pytest`, `pytest-xdist`, `black`, `isort`, `flake8`, `mypy`: moved to `requirements-dev.txt`

**Added explicitly** (these were imported but previously only installed transitively):
- `google-auth`: Search Console service-account flow
- `Pillow`: image pipeline
- `uvicorn[standard]`: production event loop and HTTP parser

The existing pins are preserved: `fastapi==0.110.1`, `uvicorn==0.25.0`, `motor==3.3.1`, `pymongo==4.6.3`, `reportlab==4.2.5`, `pyotp==2.9.0`, `qrcode==7.4.2`, `indic-transliteration==2.3.69`. The frontend had only the two `@emergentbase` packages removed. No other package was upgraded.

## 5. Test results

Run on 1 Dec 2026 against the migrated code in this environment and its public HTTPS preview URL.

Legend:
- **PASS**: executed for real.
- **CODE-VALIDATED**: the real provider endpoint was called and answered; authentication is awaiting the owner's key.
- **AWAITING-CREDENTIALS**: cannot run without the owner's key.

Nothing below was mocked.

| # | Check | Status | Evidence |
|---|---|---|---|
| 1 | Python import of every backend module (33 incl. scripts) | PASS | clean Python **3.12.16** venv, empty environment, no `INTEGRATION_PROXY_URL` |
| 2 | Clean venv install of `requirements.txt` | PASS | standard PyPI only; `import emergentintegrations` → ModuleNotFoundError |
| 3 | FastAPI startup and clean shutdown | PASS | Python 3.12 uvicorn: startup, `/api/health`, SIGTERM, "shutdown complete" |
| 4 | MongoDB connectivity, indexes and idempotent seed | PASS | health `mongo:true`; 112 products; restart re-seed inserts nothing |
| 5 | Frontend production build | PASS | `yarn build` (CRACO) succeeded; **0** occurrences of `emergent` in `build/`; API base `/api` |
| 6 | Frontend ↔ API connectivity (public HTTPS) | PASS | storefront, cart and Studio load; only expected 401s on `/auth/me` for guests |
| 7 | Customer password login, cart, **COD order** | PASS | order `AN2612013…` created (TEST data, removed) |
| 7b | Customer OTP email | **PASS (real Resend)** | OTP delivered to Resend's test inbox `delivered@resend.dev`; without a key the API returns 503 (never silent) |
| 8 | Admin Studio login (password + TOTP) and RBAC | PASS | product manager → 403 on refunds |
| 9 | Product listing and self-hosted images | PASS | all `/api/media` and `/images/media` return 200 |
| 10 | Cart and checkout UI (desktop + mobile) | PASS | Playwright: add to cart → "Added to cart", cart totals, mobile product page |
| 11 | COD orders | PASS | see 7; the invoice email failure is logged but does not block the order |
| 12 | Razorpay Test Mode payment | AWAITING-CREDENTIALS | the saved Key ID/Secret are placeholders (not `rzp_test_…`), so online payment is refused cleanly and COD is offered |
| 13 | Payment signature verification | AWAITING-CREDENTIALS | needs test keys (verify fetches the payment from Razorpay) |
| 14 | Webhook signature and duplicate events | **PASS (your webhook secret)** | valid → `ok`, replay → `duplicate`, bad signature → 400 |
| 15 | Refunds via Razorpay | AWAITING-CREDENTIALS | needs test keys |
| 16 | Email delivery (Resend) | **PASS (real Resend)** | messages accepted with Resend ids from `support@aaharnest.com`; OTP, COD invoice and ticket emails sent to the test inbox; recipient masked in logs |
| 17 | File upload and download | PASS | Studio upload → local storage → public derivative (webp) 200; private original 404 publicly, 200 via staff route; path traversal rejected |
| 17b | S3 backend | CODE-VALIDATED | real AWS `ap-south-1` call → InvalidAccessKeyId; regional SigV4 pre-signed URL generated |
| 18 | AI product-image processing | **PASS (real Workers AI)** | FLUX.2 edit ~9 s; structural check passed (corr 0.81–0.95); result goes to `review`, not published. Without a key, classic correction is used and flagged |
| 19 | AI SEO generation | **PASS (real Gemini)** | meta draft stored as `PENDING` (not published); the model that answered is recorded |
| 20 | Support chatbot | **PASS (real Gemini)** | Hindi reply in Devanagari, `ai=true`; "money deducted" message escalated to a human ticket |
| 21 | Sitemap, robots.txt, merchant feed | PASS | 200 with content |
| 22 | Mobile and desktop routing | PASS | `/en`, `/en/shop`, `/en/cart`, `/en/product/…` (390 px), `/studio` |

Totals (second run, with your keys): 24 automated smoke checks pass, 0 fail. Still awaiting credentials: real Razorpay Test-Mode keys (payment, signature verification, refund), and S3 only if you switch to it.

**Gemini model note:** `gemini-2.5-flash` is retired for new keys (404). The default is now `AI_MODEL=gemini-3.8-flash`. During testing the main flash models answered 503 "high demand" and then 429 "quota exceeded" (free-tier quota). The new `AI_FALLBACK_MODELS` chain (default `gemini-3.5-flash-lite,gemini-flash-lite-latest`) answered within 1–4 s, and each SEO draft records which model wrote it. **Enable billing on the Gemini key's Google Cloud project** for reliable production quota.

## 6. Migration checklist

- [x] `emergentintegrations` removed after all 3 call sites were replaced
- [x] Emergent email → Resend
- [x] Emergent storage → local VPS disk / S3 (same paths), with a copy script
- [x] Emergent image CDN → vendored media, with a DB rewrite script (backup, no delete)
- [x] Emergent analytics, runtime script and dev packages removed from the frontend
- [x] Emergent cron → system cron
- [x] Preview URLs → env templates for aaharnest.com
- [x] Production hardening: docs off, preview behaviours off, proxy-hop setting, firewall and nginx deny rules, backups
- [ ] **Owner:** add the keys to `.env` (Gemini, Cloudflare, Resend, Razorpay test)
- [ ] **Owner:** run `migrate_legacy_storage.py --from-emergent --apply` **before** the Emergent project is shut down
- [ ] **Owner:** run `migrate_legacy_urls.py --apply` on the restored production DB
- [ ] **Owner:** rotate every secret from the old `.env` / Git history (DEPLOYMENT.md §11)
- [ ] **Owner:** Razorpay Test-Mode end-to-end payment and refund once test keys are set (`tests/selfhost_smoke.py`)
