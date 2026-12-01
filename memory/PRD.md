# AaharNest — PRD

## Original Problem Statement
Improve AaharNest messaging and UX without redesigning the website. Preserve the existing forest-green/cream palette, typography, layouts, cards, navigation and responsive behaviour. Make targeted content/UX changes to clarify the brand's purpose, product information and recipe-to-product navigation. Never fabricate certifications, suppliers, origins or health claims.

## User personas
- First-time visitor who wants to understand quickly what AaharNest offers.
- Diaspora/home cook looking for authentic Indian pantry staples with trustworthy labels.
- Buyer researching a specific product (pack size, origin, certification, storage).

## Core requirements (static)
- Preserve the existing design system (colours, type, cards, nav, spacing, animations).
- Clear hero headline "Know your food. Choose with confidence." explaining AaharNest's purpose.
- About/sourcing content covering mission, product selection and verified sourcing practices.
- Product detail pages that surface pack size, SKU, shelf life, country/belt of origin, manufacturer, FSSAI, certification and suggested use.
- Recipe pages linked to real catalogue products via explicit `recipe_slugs` or keyword fallback — never fabricated.
- Organic / certification claims shown only when the data is actually recorded.
- Preserve all backend contracts, Mongo schema, SMTP+JWT auth, cart, checkout, orders, refunds and admin flows.

## What's been implemented — 2026-02 iteration
- Home.jsx: `brand` hero slide copy + SEO rewritten to the new headline/description.
- Pages.jsx About(): expanded to brand mission, product selection, verified sourcing, recipes-to-use blocks (same card layout and typography).
- Product.jsx: added **Details** tab (data-testid `pdp-tab-details` / `pdp-details-content`) showing pack size, net quantity, SKU, shelf life, country of origin, sourcing belt, marketed/packed by, FSSAI, certification and suggested use. Fields with missing values are hidden. Shows transparency message when `organic_status=false`. Empty-state fallbacks added for ingredients/nutrition.
- Product.jsx: dropped the hard-coded "For now we source only from organic farms in Odisha" sentence from every product's origin tab; now shows the product's actual `origin` + optional sourcing belt only.
- Recipes.jsx: improved empty state and "Shop ingredients" subcopy.
- routes.py `/api/products/{slug}`: keyword fallback for `related_recipes` when the explicit `recipe_slugs` do not resolve against the DB (uses product name tokens against recipe `ingredients`).
- routes.py `/api/recipes/{slug}`: keyword fallback for `products` when no product explicitly links the recipe (uses recipe ingredient tokens against product name/keywords).
- Backend `.env` ADMIN_EMAIL / ADMIN_PASSWORD confirmed present so the seed admin user is created on startup.
- Preview URL in `/app/memory/test_credentials.md` updated to current preview URL.

## Backlog
- P1: Seed EXTRA_RECIPES from catalog.py (ragi-dosa, millet-khichdi, foxtail-millet-upma…) so product→recipe links resolve exactly as authored, instead of relying only on keyword fallback.
- P1: Replace FSSAI/manufacturer placeholders with real supplier details once licence documents arrive.
- P2: Add explicit curated recipe→product mappings in a static table (today it is keyword matching + per-product `recipe_slugs`).
- P2: `pdp.details` localised string in all i18n locales (current code falls back to English "Details").
- P2: Capture real farmer stories to replace the "Illustrative" cards on /farmers.

## Verification
- Backend tests: 7/7 pass (product-detail fields, origin cleanup, product→recipe fallback, recipe→product fallback, auth-gated recipes, serviceability PIN, guest cart with CSRF).
- Frontend tests: hero brand slide, About page content, PDP Details tab (all 10 fields + transparency message), mobile 390px PDP, cart/serviceability — all verified.

## 2026-02 iteration B — Odia recipe coverage
- Added 15 authentic Odia recipes to backend/odia_recipes.py: mandia-manda, mandia-ambili, chatua-pana, til-nadia-ladoo, mudhi-mishrana, kadali-manja-bara, podo-pitha, kodo-khechedi, palli-chatani, chenchudi, tulasi-chaha, nadia-ladoo, moringa-rasa, amla-chatani, ashwa-pana.
- Each recipe is a real Odia dish (Raja/Pana Sankranti/Lakshmi Puja festival pithas, tribal Koraput ambili, Puri temple khechedi style, Cuttack mudhi mishrana) with ingredients, step-by-step method, nutrition, notes and festival/healthy tags.
- Every one of the 79 published products in catalog.py now has `recipes=[...]` referencing real Odia slugs. Combos too.
- SEED_VERSION bumped to 10 to force product reseed.
- Backend `/api/recipes/{slug}` product cap raised from 6 → 10 so richer recipes (kodo-khechedi links 6 millets + dal + spices + nuts) can show their full product set.
- organic-amla-powder now linked to 3 recipes (amla-chatani + chatua-pana + tomato-khata) — amla is traditionally used in all three.

### Verified
- 47/47 backend tests pass (/app/backend/tests/test_product_recipe_links.py + previous).
- /api/products/{slug} related_recipes non-empty for every one of 79 products.
- Every new recipe has 5+ ingredients, 4+ steps, nutrition, and a populated products list.
- Frontend PDPs show real Odia recipe cards for moong-dal, mustard-oil, amla-powder, urad-dal etc.

## 2026-02 iteration C — Odia names, festival collections, recipe search
- **Odia names on every product.** Added `ODIA_NAMES` dict in catalog.py mapping each of 79 product slugs to a romanised Odia name (Mandia, Sorisha Tela, Chatua, Chuda, Muga Dali, Haladi Guda, Anla Churna, etc.). Merged into every product dict + search_keywords. Displayed under the product name on ShopCard, PDP h1 and anywhere ProductCard renders, in forest-green italic serif. SEED_VERSION bumped to 11.
- **Festival Collections** on /recipes page. New `FESTIVAL_COLLECTIONS` strip above the meal filter — Raja Parba (podo-pitha), Pana Sankranti (chatua-pana), Makar Sankranti (til-nadia-ladoo), Lakshmi Puja (nadia-ladoo), Prathamastami (enduri-pitha). Only festivals with at least one real recipe appear. Clicking a chip filters the list; a Clear button + active-pill confirm the state. Match functions check real `festive`/`tags` fields only — never guess.
- **Recipe search by ingredient.** New `recipe-search-panel` with input `recipe-ingredient-input` and 13 ingredient chips (ragi, moong dal, mustard oil, jaggery, coconut, sesame, urad dal, turmeric, amla, millet, sattu, poha, panch phutana). Filter matches against recipe title, summary, tags and ingredient array. Composes with meal filter + healthy toggle + festival filter.
- **Search also matches Odia names on Shop** — `/api/products?q=mandia` returns ragi, `?q=sorisha` returns mustard oil.

### Verified
- Backend: 100% (14 new tests + 47 regression) — odia_name on every product, search by Odia term works.
- Frontend: 100% — 79 shop cards render Odia label, PDP shows pdp-odia-name, festival chips filter correctly, ingredient search + chips + Clear + empty-state copy all behave.
- Existing design, auth, cart, checkout, serviceability, PDP Details tab, About page content unchanged.

## 2026-06 — Search & AI Growth Studio (SEO + AEO + GEO + Google) — implementation report
Project restored from user zip into /app (storefront design untouched). Existing Growth & SEO Studio extended, not rewritten.

### Files
- NEW backend/seo_growth.py — Google OAuth web flow (encrypted refresh token, Super Admin only, state-bound callback), AI suggestions (Claude Sonnet 5.5, PENDING→human approve/edit/reject, server-side claim guardrail blocks organic/FSSAI/ISO/health/rating/nutrition/purity claims not in recorded data + restricted categories), GEO prompts/observations (manual | perplexity_api | third_party), Perplexity runner, catalogue→SEO sync (hash diff, product health, optional Merchant API productInputs push), monitoring + alerts (+ email), GSC daily history, GA4 organic report, Merchant diagnostics, reviewed translations, cron endpoints.
- EDIT seo_studio.py (_token prefers OAuth; config merchant_data_source_id/merchant_push_enabled; public /api/seo/product returns faqs/langs/translation), growth.py (sitemap hreflang only for reviewed langs; recipes/articles en-only; x-default), server.py (router, startup index+sync, middleware auto-trigger on catalogue writes).
- NEW frontend/src/studio/pages/GrowthAI.jsx; EDIT GrowthSeo.jsx (tabs: Alerts & Monitoring, Performance History, AI Assistant, AI Visibility, Languages & hreflang, Catalogue Sync; OAuth panel), StudioApp label.
- NEW frontend/src/hooks/useProductSEO.js used by desktop Product.jsx and MobileProduct.jsx (mobile now has Product/Offer, FAQPage, Breadcrumb JSON-LD + approved meta). common.jsx useSEO supports 7 locales + `langs` (unreviewed lang → canonical /en).
- NEW .emergent/crons.yml: seo-monitor daily 06:30 IST, seo-sync every 30 min, geo-perplexity weekly Mon 05:00 IST.
- Collections: seo_suggestions, seo_history, seo_index, seo_product_health, seo_sync_log, seo_alerts, seo_monitor_runs, geo_prompts, geo_observations, geo_runs, gsc_daily, oauth_states, cron_runs (indexes created at startup; no migration needed).

### Env / credentials
- Set: WEBHOOK_CRON_SECRET, SEO_AI_MODEL, EMERGENT_LLM_KEY.
- Needed from owner: GOOGLE_OAUTH_CLIENT_ID + GOOGLE_OAUTH_CLIENT_SECRET (Web app OAuth client; redirect URI {origin}/api/studio/seo/google/oauth/callback; enable Search Console API, Analytics Data API, Merchant API). Optional: PERPLEXITY_API_KEY (paid), SEO_ALERT_EMAILS.

### Tests
- backend/tests/growth_ai_smoke.py 30/30 (incl. live AI). Testing agent iteration_1: backend 42/42, frontend all flows pass. Note: RUN_AI smoke approves on organic-ragi-whole — clean up afterwards.

### Backlog
- P1 Article SEO AI for existing articles; GSC top queries/pages snapshots; Core Web Vitals via PageSpeed API (free key).
- P2 Split seo_growth.py; reviewed translations for recipes/articles; Google Ads/AdSense reporting APIs.
- Known: pre-existing PDP badges show FSSAI 'Lic. 10026XXXXXXXXX' placeholder + ISO badges — conflicts with no-invented-claims policy; owner to confirm real numbers.

## 2026-06 — Mustard oil & millet guides + Odia translations
- AI Assistant → Batch drafts: article topics (6 preset mustard-oil/millet topics) and translations for top-20 products (Best Seller rank → units sold; one per product name). Endpoints: GET /studio/seo/ai/presets, POST /studio/seo/ai/batch, GET /studio/seo/ai/batch/{id}; new kind `translation` (with English back-translation checked by guardrail).
- Articles: AI links only real published products (topic-ranked catalogue context); approved → DRAFT article with body, image (lead product), date, read time. Public GET /api/articles/{slug} now PUBLISHED-only and returns `products` (present_product); storefront shows "Products in this guide" (article-products).
- Studio Recipes & Articles: article Body uses `##`/`-` text and is converted to sections on save; existing sections prefilled into Body.
- Approving a translation publishes it on all pack sizes with identical English name+description.
- Generated: 6 article drafts (1 approved as DRAFT: how-to-store-millets-flours-and-cold-pressed-oils-at-home; 5 PENDING flagged for "sourced from organic farms" from the product origin field) and 20 Odia translation drafts PENDING (1 approved by QA then removed — needs a fluent reviewer).
- Data note: product `origin` says "Sourced from organic farms in Odisha" while organic_status=false → guardrail flags it everywhere.
- Tests: tests/test_growth_ai_batch.py 15/15, growth_ai_smoke.py pass; testing agent iteration_2 all flows pass.

## 2026-06 — Final production-readiness pass
See memory/HANDOVER.md (full report) and memory/GOOGLE_SETUP.md. Fixed: placeholder trust marks hidden on production, SEO h1/JSON-LD/sitemap (no login-only recipe URLs), draft recipe/article 404, Google Ads conversion firing, article sync, XFF rate-limit spoofing + per-account login cap, non-destructive seed, checkout address prefill, pack size on order lines, mobile chat overlap, content partial update. Testing agent iterations 3–4 pass. Outstanding: Razorpay online checkout not built; voice search absent; .env tracked in git; in-memory rate limits.

## 2026-06 — Razorpay Standard Checkout (TEST MODE)
- Online Payment – Razorpay alongside COD. Server-side order creation, signature verification, webhook (deduped), 30-min hold with retry and then auto-cancel (checks the gateway first), late-payment refund flag, refund compatibility, live keys refused unless RAZORPAY_ALLOW_LIVE=true.
- Voice search: the user declined it, so it was NOT built.
- Tested: stubbed lifecycle 29/29; testing agent iterations 5–6 pass (keys absent in preview).
- Pending: the user must save RAZORPAY_KEY_ID / KEY_SECRET / WEBHOOK_SECRET (test) and configure the dashboard webhook; then run a real test payment. Deleting QA staff needs approval.
