# AaharNest — SPEC (living)

## Checkout addresses, back navigation, branded photos (Dec 2026)
- Checkout: returning customers see saved/previously used addresses as radio cards (default first, then most recently used), can Edit (PUT /api/me/addresses/{id}), "Add a new address", or "Manage addresses" (/account/addresses). No saved address → form. Draft (address, selection, mode) persists in sessionStorage `an_checkout_draft` and is cleared after an order.
- Orders save the delivery address via `_remember_address` (routes.py): an identical address is reused (last_used_at updated) — no duplicates; first address becomes default.
- Fixed: orders of deal products with `deal_stock: null` used to 500 after inserting the order ($inc on null).
- Back button: REMOVED site-wide at the customer's request (BackButton.jsx deleted; PDP and mobile-account back arrows removed too). Browser/phone back is the only back navigation.
- Address nicknames: Home / Work / Parents / Other (`ADDRESS_LABELS` in routes.py), set at checkout (chips + "Make this my default") and in Account → Addresses. Orders save label/default via `_remember_address`.
- PIN autofill: GET /api/pincode/{pin} (India Post public API api.postalpincode.in, in-memory cache, 60/min per IP) → city/district/state; `lib/usePinAutofill.jsx` fills only empty or previously autofilled fields; on checkout it is active only in form mode.
- Home: "Shop by Category" section removed (desktop Home.jsx and mobile MobileHome.jsx); desktop thin category strip kept. Mobile home now has a Today's Deals rail (`mobile-daily-deals`), which was missing before.
- PDP: click/tap zoom removed (user request); desktop hover magnifier kept.
- `backend/scripts/brand_product_photos.py` (Workers AI, 4 photos/product) is superseded. It was never applied because of the Cloudflare quota.
- **Branded product photography (Dec 2026, LIVE in preview).** There is one unique, photorealistic AaharNest photo per product/SKU (112), generated with Emergent image AI (Gemini image model) from the user's two reference images. Each photo carries the official mark (`aaharnest-mark.png` style), the wordmark, the tagline "Odisha's Food Heritage", the English product name and the correct net weight. Dry goods use a kraft zipper pouch, oils a PET bottle, combos a kraft gift box. Backgrounds match each ingredient's origin. Label badges are limited to "100% Natural / No Preservatives / Locally Sourced from Odisha" (all products' origin = Odisha). Every label was checked for name, weight and unsupported claims, and five were regenerated.
  - Source: `backend/assets/brand_photos/<slug>.webp` (+ `generated.tsv`, `mapping.json`, `pre_import_backup.json`).
  - Import: `backend/scripts/import_brand_photos.py import|rollback|fetch` → derivatives via `storage` (`/api/files/aaharnest/img/<rid>/v1/{160,400,800,1200}.webp`, `{400,800}.avif`, `1200.jpg`, `l1200.webp`), `product_images` records (source `brand-photo-2026`, slot 0, published v1), then `image_pipeline.rebuild_gallery` → `products.image` (800 webp), `images`, `image_set`; old images are kept in `products.legacy_images` and on disk. No watermark was added to these derivatives (branding is on the pack); the frontend overlay mark is unchanged. Category tiles (15) and the campaign banner (landscape crop) were repointed; the old value is kept in `legacy_image_refs`.
  - Report: `memory/product_image_mapping.md` (Product ID / Name / Old / New / Status, 112 Verified).
  - Recipe, article and farmer photos are unchanged (not product images). The checkout Order Summary is text-only by design (no thumbnails).

## Product detail page redesign (Dec 2026)
- `pages/Product.jsx` is one responsive page (replaces the separate DesktopProduct + `components/mobile/MobileProduct.jsx`, which is kept but unused, for rollback).
- Reusable parts in `components/pdp/`: `usePdp.js` (fetch, pack-size swap, cart, Buy Now, wishlist toggle), `ProductGallery.jsx` (thumbnails, hover zoom, zoom dialog, mobile swipe), `PurchaseControls.jsx` (VariantSelector, QuantityStepper, PurchaseButtons, DeliveryCheck, TrustRow), `ProductSections.jsx` (OriginStory, ProductInfoAccordion, WaysToUse, RelatedProducts).
- Palette tokens: Tailwind `nest-*` (forest #174B32, deep #064B32, sage #DCE8D9, warm #FAF9F5, sand #EDE2CF, charcoal #252923). Headings use font-display (Manrope). Note: legacy `font-700`-style classes are no-ops in Tailwind; pdp/* uses font-bold/extrabold.
- Breakpoints: <768 stacked + sticky bar; 768–1279 two columns, origin story below; ≥1280 gallery | purchase | "From Odisha to Your Kitchen". The sticky bar (<1024) shows only while the in-page buttons are off-screen.
- Content rules: only product-record data; sections without data are hidden; Ways to Use = linked recipes, else category tips without claims.

## Self-hosting migration (Dec 2026) — READ FIRST
The app is now Emergent-independent (see /app/MIGRATION_REPORT.md and /app/DEPLOYMENT.md).
- Text AI: Gemini REST via `backend/ai_provider.py` (`AI_PROVIDER`, `AI_API_KEY`, `AI_MODEL`, `SEO_AI_MODEL`, `SUPPORT_BOT_MODEL`).
- Image AI: Cloudflare Workers AI (`AI_IMAGE_PROVIDER`, `CLOUDFLARE_ACCOUNT_ID`, `CLOUDFLARE_API_TOKEN`, `AI_IMAGE_MODEL`).
- Email: Resend (`EMAIL_PROVIDER=resend`, `RESEND_API_KEY`, `EMAIL_FROM_ADDRESS`, `EMAIL_FROM_NAME`, `EMAIL_REPLY_TO`). Not configured → OTP returns 503 (never silent).
- Storage: `backend/storage.py` `STORAGE_BACKEND=local` (`STORAGE_LOCAL_ROOT`, preview uses /app/storage_data) or `s3`. Paths unchanged (`aaharnest/...`, served at `/api/files/...`).
- Vendored catalogue/recipe/farmer images: `backend/assets/media/` served at `/api/media/<hash>.jpeg`.
- `/api/health` = config/status booleans. `APP_ENV=production` disables docs + preview behaviours.
- Cron: `deploy/cron/` (system cron → `/api/cron/*` with Bearer `WEBHOOK_CRON_SECRET`).
- Preview has NO provider keys yet: AI/email/Razorpay are "awaiting credentials"; COD, accounts, studio, image pipeline (classic fallback) work.
- Smoke test: `cd backend && BASE=<url> python tests/selfhost_smoke.py`.
- Historical notes below mention EMERGENT_* keys — those are obsolete.

# AaharNest — living spec

Indian organic grocery storefront (restored from AaharNest-project.zip, Oct 2026).

## Stack (NOT the farm-ts template — the uploaded app replaced it)
- `backend/` FastAPI + motor, `APIRouter(prefix="/api")` in `routes.py`, plus
  `admin_routes.py` and `reviews.py`. Entry `server.py`; seeds catalogue on startup.
- `frontend/` CRA + craco (JS, not TS), Tailwind, radix/shadcn, axios via
  `src/lib/api.js`, routes language-prefixed (`/en/shop`, `/en/cart`).
- Mongo DB name `test_database`. Supervisor programs unchanged (`yarn dev` → craco).

## Auth / sessions
- OTP email send failures (Nov 2026 fix): undeliverable address (proxy 422) -> 400 "We couldn't deliver a code
  to this email address"; other failures -> 503 (never 502 — Cloudflare replaces origin 502s with its own
  "invalid or incomplete response" page). The stored OTP is deleted on failure so the 60s cooldown doesn't
  block an immediate retry. If OTP sends log `401 Unauthorized`, `EMERGENT_EMAIL_KEY` / `EMAIL_FROM_NAME`
  are missing from backend/.env (has happened twice) — re-add from the Resend playbook and restart backend.
- Opaque session cookie `an_session` (httpOnly) + non-httpOnly CSRF cookie `an_csrf`,
  double-submitted as the `X-CSRF-Token` header. Guest carts keyed by `an_cart` cookie.
- `GET /api/auth/me` returns 401 for guests — expected, not a bug.

## Cart flow
- `GET /api/cart` (prices server-side), `POST /api/cart/items`, `PUT/DELETE /api/cart/items/{slug}`.
- All mutations run `verify_csrf`, so a request without a valid `an_csrf` cookie is 403.

## Fixed bug: "not able to add to cart" (Oct 2026)
Root cause: add-to-cart hard-failed with **403 "Invalid request token"** whenever the
`an_csrf` cookie was absent at click time. Two real paths to that state — clicking Add
before the initial `GET /api/cart` had issued the cookie, and returning guests whose
csrf cookie (14-day max-age) had expired while the guest cart cookie (60 days) survived.
Fix:
1. `GET /api/csrf` — a cheap bootstrap endpoint that issues the cookie.
2. `src/lib/api.js` — request interceptor awaits a token (bootstrapping via `/api/csrf`,
   in-flight deduped) before any POST/PUT/PATCH/DELETE; response interceptor re-fetches
   the token and replays the request once on a 403.
3. `security.ensure_csrf_cookie` — guest csrf cookie lifetime raised to 60 days to match
   the guest cart cookie.
CSRF protection is unchanged: a mutation with no/mismatched token is still 403.

## Odisha-only sourcing + card/PDP layout changes (Oct 2026)
- Sourcing is Odisha-only for now. `catalog.py`: every `region=` is `"Odisha"`, product
  `origin` reads "Sourced from organic farms in Odisha and packed in India."; farmer-story
  regions in `seed.py` are "Odisha". `SEED_VERSION` bumped to `8` (wipes + reseeds products).
- Product cards no longer print any place name — brand line only ("AaharNest Farm Direct").
  The PDP Origin tab states Odisha sourcing.
- Checkout's delivery-state dropdown still lists all Indian states (sourcing is restricted,
  delivery is not).
- Footer carries a `100% Pure & Genuine` badge (`PureGenuineBadge` in `components/Marks.jsx`,
  `data-testid="pure-genuine-badge"`) beside Made in India.
- Card actions: Add to Cart + Buy stack vertically below `sm` and sit side by side from `sm`
  up, fixed `h-10`, so Add to Cart is never squeezed out of the 2-up mobile grid.
- PDP actions: qty + Add to Cart + Buy Now + wishlist share one `h-12` row on `lg+` and are
  hidden below `lg`. On mobile the pinned bottom bar (`mobile-sticky-bar`) is the only action
  set — always visible (no scroll gating), carries its own qty stepper
  (`sticky-qty-inc/dec/value`), and the page body has `pb-40` so nothing hides behind it.
- Known deviation: culinary/varietal references that are part of a product name or recipe
  style (e.g. "Organic Darjeeling Tea", "Punjabi chole masala", "Kerala cooking") are kept —
  they describe the dish or tea variety, not the sourcing region.

## Odisha sourcing story on the farmers page + header alignment (Oct 2026)
- `/en/farmers` (`Farmers` in `pages/Pages.jsx`) is now an Odisha sourcing story: hero with an
  `odisha-sourcing-pill`, a six-district belt strip (`odisha-belt-koraput`, `-kandhamal`,
  `-rayagada`, `-kalahandi`, `-mayurbhanj`, `-sundargarh`), three crop-by-region cards
  (`odisha-crop-millets|turmeric|pulses`) each linking to a real category page, and a four-step
  `odisha-journey` (`journey-step-1..4`).
- Farmer stories in `seed.py` are Odisha-specific (Koraput / Kandhamal / Kalahandi, with a new
  `district` field) and still carry `demo: True` + the "Illustrative" label — per the app's own
  policy, no real person or testimonial is fabricated.
- Three generated Odisha field images are referenced by URL from `ODISHA_IMAGES` in `Pages.jsx`
  and from the farmer-story seed records.
- Header: the loose home pill beside the logo is gone; Home is the first item of the desktop
  primary nav row (still `data-testid="home-icon"`). All right-side controls are `h-10` with
  `whitespace-nowrap`, so "Login / Sign Up" no longer wraps to two lines and the pills share one
  baseline. The desktop nav shows the short label "About" while the page title and the mobile
  drawer keep "About AaharNest".

## Home page "Grown in Odisha" band (Oct 2026)
- `pages/Home.jsx` renders `home-odisha-band` directly below the trust/USP strip: a clickable
  band (whole band is a `LangLink` to `/farmers`) with the Koraput field image, the six district
  pills and a "Meet the farms behind your food" CTA. Image URL lives in `ODISHA_BAND_IMAGE`,
  shared with the farmers page story. Static content — nothing is gated on a fetch.

## Language fix + Google growth stack (Oct 2026)
- BUG FIX: switching language changed the URL but almost nothing translated, because nearly all
  copy was hard-coded English literals. `lib/i18n.js` now carries the full static UI dictionary
  for all 7 locales (en/hi/or/bn/gu/ta/te) plus `cat.<slug>` category names, and exposes
  `t(key)` and `catName(slug, fallback)`. Header, Footer, cards, Home, Shop/Categories/Category
  and the filter panel read every label from it. Product names/descriptions stay English by
  design (catalogue data). A missed `t` in `FiltersPanel` crashed /<lang>/shop — fixed.
- `backend/growth.py` (mounted in server.py): GET /api/site-integrations (public tag IDs),
  PUT /api/admin/site-integrations (admin + CSRF), POST /api/track/pageview (first-party
  counter), GET /api/admin/traffic (admin dashboard data), and GET /api/robots.txt,
  /api/ads.txt, /api/sitemap.xml (1386 URLs, hreflang for all 7 langs, built from the catalogue).
- `components/SiteIntegrations.jsx` fetches the IDs at runtime and injects gtag.js / GTM /
  adsbygoogle plus the google-site-verification and msvalidate.01 meta tags; sends one GA4
  page_view per route change and one first-party beacon. Nothing is hardcoded or in the build;
  with empty IDs no script loads and nothing errors. `AdSlot` renders null without a publisher ID.
- Admin Studio → "Growth & SEO" tab (`pages/AdminGrowth.jsx`, `data-testid="admin-growth"`):
  ID fields with Live/Not set badges, links to the SEO files, and the traffic dashboard
  (views today / range, per-day bars, top pages, referrers, devices, languages).
- Hosting note: on another host, rewrite /sitemap.xml, /robots.txt and /ads.txt to the /api
  equivalents and set APP_URL to the real domain.

## Ticket replies + multilingual chat (Oct 2026)

### Admin ticket replies
- `POST /api/admin/tickets/{number}/reply` (admin + CSRF), body `{message, status}`.
  Emails the customer, then appends to `support_tickets.replies[]` and sets the status in
  one action (`IN_PROGRESS` is the UI default). **Email first, persist second** — a send
  failure leaves no phantom reply on the ticket.
- `emailer.ticket_reply_email_html(ticket, message)` — the admin's text is escaped and
  blank-line-split into `<p>` server-side; the admin never supplies markup. Reply-To is
  already `EMAIL_REPLY_TO` (the support desk) via `send_email`, so the customer's answer
  reaches the team inbox, not the bot.
- A rejected send returns **400 with a readable detail**, not 502 — the ingress replaces a
  502 body with its own HTML error page, so the admin would never have seen the reason.
  Two real causes: an undeliverable mailbox (e.g. `@example.com` test data) and the
  `emailer` guardrail (`G2` blocks "reply with your password", shorteners, etc.).
- `AdminTickets.jsx` — reply composer (textarea + status select + send), outbound replies
  rendered in the ticket timeline beside the chat transcript, plus `N replies sent` and
  language badges on the card header. The old status-only row is kept, relabelled
  "Status only (no email)".

### Multilingual chat (all 7 locales)
- `backend/support_i18n.py` — `LANGS`, `LANG_NAMES`, `LANG_SCRIPTS`, and every string the
  bot says *without* the model, in all 7 languages: `GREETING_NEW`, `GREETING_WITH_ORDER`,
  `FALLBACK` (10 intents × 7), `TICKET_RAISED`, `CATEGORY`, `SUGGESTIONS`, `STATUS_WORD`.
  `norm()` coerces an unknown code to `en` (an invalid `lang` must never 500).
- `build_system_prompt(customer, order_context, lang)` now opens with a
  LANGUAGE-OVERRIDES-EVERYTHING block naming the target script, so the model answers in
  Odia/Tamil/etc. even when the customer types English, and never transliterates to Latin.
  `intent` and `summary` stay **English** for the internal team; order/ticket numbers,
  emails and "AaharNest" are left untouched.
- `chat_sessions.lang` and `support_tickets.lang` persist the choice; the ticket card shows
  the language badge so the team knows which language to reply in.
- `POST /support/chat/start` takes `lang`; `POST /support/chat/{id}/message` takes an
  optional `lang` that overrides it, which is how mid-conversation switching works.
- `SupportChat.jsx` — chat language starts from the site locale and is **decoupled** from
  it: a `langPinned` flag stops the site locale from clobbering a choice the customer made
  in the chat's own globe switcher. 27 new keys (`chat.*`, `footer.*`, `nav.faq`) added to
  all 6 non-English dicts in `i18n.js`.

### Verified
curl: Odia + Tamil replies land in the correct script (334 / 335 native chars), invalid
`lang` → `en`, reply emails + status change + timeline, and negatives (400 bad status, 404
unknown ticket, 401 unauthenticated, 400 guardrail). Browser: Odia site auto-selects Odia,
full chat UI + suggestion chips in Odia, switching to Tamil mid-chat works, admin reply
sends and renders in the timeline, 0 console errors.

### Fixed during this build
`AdminTickets.jsx` used `<Globe>` without importing it — the tab crashed with "Globe is
not defined". Caught by the browser pass, not by any lint (there is no eslint config).

## AI support chatbot + automated ticketing + FAQ/legal build (Oct 2026)

Preview URL is now `https://ai-support-hub-98.preview.emergentagent.com` (both
`backend/.env` APP_URL and `frontend/.env` REACT_APP_BACKEND_URL updated). The project was
re-restored from `AaharNest-project(2).zip` into a bare farm-ts skeleton, so **both**
`frontend/node_modules` (yarn) and the backend venv deps (`pip install -r requirements.txt`)
had to be reinstalled.

### Backend
- `backend/support_kb.py` — the bot's grounded knowledge: `INTENTS` (10), `TICKET_INTENTS`
  = {REFUND, TRANSACTION, PRODUCT_FAULT}, `INTENT_LABELS`, `ORDER_STATUS_COPY`, the policy
  `KB` text, 12 `FAQS`, and `build_system_prompt(customer, order_context)`.
- `backend/support_bot.py` (mounted in server.py) — all on the `/api` router:
  - `POST /api/support/chat/start` — **gate**: name + email + 10-digit Indian mobile are
    required before any chat exists. Creates `chat_sessions`, greets with the customer's real
    latest order status when their email matches an account.
  - `POST /api/support/chat/{chat_id}/message` — one grounded non-streaming Claude call
    (`claude-sonnet-5-5` via `emergentintegrations` + `EMERGENT_LLM_KEY`) returning JSON
    `{intent, reply, summary}`. Non-streaming on purpose: the reply drives a server-side side
    effect (raising + emailing a ticket), so the whole object must be in hand first.
  - `GET /api/support/chat/{chat_id}` — transcript, used to resume from localStorage.
  - `GET /api/support/tickets/{number}?chat_id=` — status lookup authorised by the chat email.
  - `GET /api/admin/tickets`, `PUT /api/admin/tickets/{number}/status` (admin + CSRF).
- **Ticketing is a server-side business rule, not a model decision.** `_fallback_intent()`
  keyword-classifies every message; if that says REFUND / TRANSACTION / PRODUCT_FAULT a
  ticket is raised even when the model classified the turn as something softer. Ticket
  numbers are `ANT<yymmdd><seq4>`.
- Tickets email the desk (`SUPPORT_TICKET_EMAIL=customercare@aaharnest.com`) plus an
  acknowledgement to the customer, via two new server-side templates in `emailer.py`
  (`ticket_admin_email_html`, `ticket_ack_email_html`). An email failure is logged and does
  NOT break the chat — the ticket is already persisted and visible in Admin Studio
  (`emailed_admin` flag shows which way it went).
- **Graceful degradation**: with no `EMERGENT_LLM_KEY` or on any LLM error the bot falls back
  to `_FALLBACK_REPLY[intent]` and still raises the ticket. The chat never hard-fails.
- Real order data: `_order_context(email)` resolves the account by email (orders are keyed by
  `user_id`), returns the last 5 orders, and an explicit "no account / no orders" marker
  otherwise. The system prompt forbids inventing an order, date, amount or courier.
- New indexes in `db.py`: `chat_sessions.id`, `chat_sessions.customer.email`,
  `chat_messages.(chat_id, at)`, `support_tickets.ticket_number` (unique),
  `support_tickets.(status, created_at)`, `support_tickets.email`.
- New `.env` keys: `EMERGENT_LLM_KEY`, `EMERGENT_EMAIL_KEY`, `EMAIL_FROM_NAME`,
  `EMAIL_REPLY_TO`, `SUPPORT_TICKET_EMAIL`, `GRIEVANCE_EMAIL`, `SUPPORT_BOT_MODEL`.
  `EMERGENT_EMAIL_KEY` was previously missing, so `emailer.py` could not have sent anything.

### Frontend
- `components/SupportChat.jsx` — floating launcher + panel, mounted once in `Layout.jsx` so
  it is on every page. Gate form → thread with typing indicator, suggestion chips, inline
  ticket badge, 2000-char cap, Enter-to-send. Resumes via `localStorage` key
  `an_support_chat_id`, and a failed resume silently clears it (never blocks the widget).
- `constants/legal.js` — the **static** customer-facing twin of the backend KB: 6 `FAQ_GROUPS`
  (41 Q&As), `POLICIES` for returns/cancellation/shipping/privacy/terms/disclaimer, and
  `GRIEVANCE` (4-step ladder, officer block, checklist). Static on purpose — a paused
  preview serves the frontend alone, so no policy page may be gated on a fetch.
- `pages/Faq.jsx` (`/<lang>/faq`) — search + category filter + accordion + FAQPage JSON-LD.
- `pages/Grievance.jsx` (`/<lang>/grievance`) — escalation ladder with published SLAs,
  Grievance Officer card, "please include" checklist. **Officer name, phone and postal
  address are deliberate TODO placeholders** — the user has not supplied real ones.
- `pages/Pages.jsx` — `Legal()` rewritten to render the full `POLICIES` map by slug
  (`privacy`, `terms`, `shipping`, `returns`/`refund-policy`, `cancellation`, `disclaimer`)
  with a related-links row; the `Support` page gained a "ask Nesti" callout + policy links.
- `pages/AdminTickets.jsx` — Admin Studio → **Support Tickets** tab: status filters with
  counts, per-ticket customer/order details, collapsible chat transcript, email-sent badge,
  status update + internal note.
- `Footer.jsx` — now 6 columns; the Help column links Support/FAQ/Shipping/Returns/
  Cancellation and a new Legal column links Privacy/Terms/Disclaimer/Grievance. **Bug fixed**:
  the old Help column used `t("common.remove")` and `t("account.security")` as the labels for
  /returns and /terms, so the footer read "Remove" and "Security".
- `lib/i18n.js` — added `nav.faq`, 9 `footer.*` and 16 `chat.*` keys to the `en` dict. `t()`
  falls back to `en`, so the other 6 locales inherit English for the new strings rather than
  rendering raw keys.

### Known deviations
- **Ticket email delivery**: the integration proxy rejects `@aaharnest.com` recipients with
  `422 undeliverable_recipient` (that domain has no live mailbox yet), so `_create_ticket`
  tries `SUPPORT_TICKET_EMAIL` first and falls back to `SUPPORT_TICKET_FALLBACK_EMAIL`
  (`asishs@2pirad.com`, verified deliverable). `customercare@aaharnest.com` is still the
  address published on every customer-facing page, and the Admin Studio banner states where
  tickets are actually being delivered. Remove the fallback once the real mailbox is live.
- The chat reply is non-streaming (see above) — the user sees a typing indicator, not tokens.
- Grievance Officer name / phone / postal address are placeholders pending real details.
- New chat + legal copy is English-only across all 7 locales (inherited via the `en` fallback).
- The `EMERGENT_LLM_KEY` budget was initially 0 (every call fell back to the keyword replies);
  it was topped up mid-build and Claude replies are now live.


## PDF invoices + Inventory/SKU admin + Odisha-forward home redesign (Oct 2026)

Preview URL is now `https://aahar-studio.preview.emergentagent.com` (both `backend/.env`
APP_URL and `frontend/.env` REACT_APP_BACKEND_URL updated). Project was re-restored from
`AaharNest-project(1).zip` into a bare farm-ts skeleton, so `frontend/node_modules` (yarn)
and the backend venv deps had to be reinstalled. **New backend dep: `reportlab==4.2.5`**
(added to requirements.txt).

### PDF invoice on checkout
- `backend/invoice.py` — `build_invoice_pdf(order, customer) -> bytes` and
  `invoice_number(order_number)` (`INV-<order_number>`). Pure reportlab rendering: tricolour
  rule, brand header, invoice/order metadata, bill-to, line items **with SKU**, totals,
  compliance block and notes. No DB and no network in this module.
- Amounts print as `Rs. N` — Helvetica has no Rupee glyph, so `₹` would render as a blank box.
- `INVOICE_LEGAL` (FSSAI / GSTIN / Packed by) deliberately reads **"To be updated"**. The
  design brief asked for a GSTIN; inventing one would break the app's own
  organic-transparency policy, so it stays a placeholder until the business supplies it.
- `_price_cart` now stamps `sku` on every cart line, so order documents (and therefore
  invoices) carry the SKU that was sold.
- `POST /api/orders` fires `asyncio.create_task(_dispatch_invoice(order, user))` — the PDF is
  built and emailed **out of band**, so a slow or refused mail provider can never fail a
  placed order. The task writes an `invoice` block back onto the order:
  `{invoice_no, emailed_customer, emailed_admin[], failed[], attempted_at}`.
- Recipients: the customer, plus every address in `INVOICE_ADMIN_EMAILS`
  (`customercare@aaharnest.com,asishs@2pirad.com` in `.env`).
- `emailer.send_email` gained `attachments=[{filename, content: bytes, content_type}]`
  (base64 in the JSON payload). `_attachment_fault(resp)` decides whether a 4xx was really
  about the attachment; an undeliverable recipient or a billing refusal is NOT retried
  without the PDF, because that would burn a second send on the same failure.
- `emailer.invoice_customer_email_html` / `invoice_admin_email_html` — fixed server-side
  templates, every value escaped, links only to APP_URL (G3/G4).
- Download routes (the PDF is always available even when email is not):
  `GET /api/orders/{order_number}/invoice` (customer, ownership enforced by the `user_id`
  filter) and `GET /api/admin/orders/{order_number}/invoice` (admin).
- Frontend: `lib/api.js` gained `downloadFile(path, filename)` — fetches the blob through
  `api` because the backend is a different origin and the route is cookie-authenticated, so a
  plain `<a href>` would omit credentials and 401. Used by `OrderConfirmation.jsx`
  (`checkout-invoice-download-btn` + the email-status line, which re-reads the order once
  after 4 s to pick up the out-of-band dispatch result), `Account.jsx` → My Orders
  (`order-invoice-<n>`) and Admin Studio → Orders (`admin-invoice-<n>`, plus a per-order
  line showing exactly where the invoice email landed).

### Inventory & SKU admin (Admin Studio → "Inventory & SKU")
- `out_of_stock` is the admin's **manual override**; stock reaching 0 is the **automatic**
  path. Both render as out of stock.
- `catalog_logic.available_stock` returns 0 when `out_of_stock` is set, so the override
  blocks add-to-cart (409) and checkout, not just the badge.
- `catalog_logic.present_product(p, now, admin=False)` adds `out_of_stock`,
  `manual_out_of_stock` and `stock_on_hand`, and **clamps the reported `stock` to 0** for
  storefront payloads — that is why every pre-existing `stock <= 0` check in the UI keeps
  working untouched. `admin=True` keeps the real count for the inventory screen.
- `low_stock(p)` + `DEFAULT_LOW_STOCK_THRESHOLD = 10`; per-product `low_stock_threshold`.
- `GET /api/admin/inventory?q=&filter=all|in|low|out` — one row per variant (extra pack
  sizes included, each its own SKU). `PATCH /api/admin/inventory/{slug}` is partial by
  design (the toggle sends only `out_of_stock`); **SKU uniqueness is enforced with a 409**.
- Shop's `in_stock=1` filter now also excludes `out_of_stock: true`.
- `pages/AdminInventory.jsx` — filter chips with an out-of-stock count, search by name/SKU,
  in-place SKU + stock + threshold editing saved per row (`inv-save-<slug>`), an immediate
  availability `Switch` (`admin-stock-toggle-<slug>`, ON = on sale), a one-click Restock
  shortcut, and status badges. The product modal also gained an out-of-stock checkbox
  (`pf-out-of-stock`) and a low-stock threshold field.

### Festival calendar + Odisha map + home redesign
- `lib/festivals.js` — static Odia + national calendar. Fixed-date festivals use
  `fixed: [month, day, span]`; lunar ones carry explicit per-year windows
  (`years: {2026: ["07-16", 4], …}`) for 2026-2028, so **no date is ever guessed** — a
  festival with no window for the current year simply never activates. Covers Makar
  Sankranti/Pongal, Republic Day, Pana Sankranti (Odia new year), Raja, Rath Yatra, Nuakhai,
  Independence Day, Durga Puja, Diwali, Christmas, New Year. Each carries an English *and*
  an Odia greeting. `activeFestival()` dresses the site from **one day before** the main
  date; `DEFAULT_SEASON` is the off-festival fallback; `upcomingFestival()` powers the
  "coming up" teaser. `useFestivalTheme()` always returns a usable object.
- `components/FestivalBackdrop.jsx` — `FestivalBackdrop` is mounted once in `Layout.jsx`, so
  the seasonal layer reaches every page. It is a `fixed … -z-10 pointer-events-none` wash at
  ~7% image opacity under a `bg-cream/80` scrim plus two blurred colour glows, so it can
  never intercept a click or drop text contrast. `FestivalRibbon` is the slim top-of-home
  greeting bar (English + Odia).
- `components/OdishaMap.jsx` — `OdishaSourcingMap`, an inline hand-built SVG silhouette of
  Odisha (no tile server, no map dependency, nothing fetched) with the six sourcing
  districts as keyboard-focusable pins. Hover/tap/focus updates a spotlight card with the
  belt, crops, a note and a real category link. Deliberately an **illustrative** silhouette,
  not a survey-accurate boundary.
- `lib/categoryIcons.js` — per-category lucide icon + tint keyed on the **catalogue slug**
  (slugs are not translated, so a category keeps its icon in all 7 locales). Used by the
  home category strip and `CategoryCard`.
- `pages/Home.jsx` redesigned: festival ribbon → sticky category strip with icon chips →
  taller editorial hero (festival slide leads when one is active, pause-on-hover, standing
  proof chips) → USP strip → upcoming-festival teaser → **Odisha sourcing map band** (which
  replaced the old flat "Grown in Odisha" band) → categories → deals → top sellers → new
  **"For Odia families, everywhere"** diaspora block → recipes → why → transparency →
  Made in India → farmers → community → articles.
- `tailwind.config.js` gained `pin-pulse`, `ticker` and `sheen` keyframes/animations.
- Product card / PDP / combo card now read `p.out_of_stock || p.stock <= 0`.

### Verified
curl: inventory list + PATCH (SKU, stock, override), storefront clamp to 0, add-to-cart
blocked 409 on an overridden product, duplicate SKU 409, negative stock 400, unknown slug
404, missing CSRF 403, unauth 401. Full order placed end to end with SKUs on the lines;
invoice PDF downloads for customer (200, `application/pdf`, correct Content-Disposition),
for admin, and 404/401 on the negatives. PDF content verified by extraction — all blocks
present, no overlap, no garbled glyphs.

### Known deviations
- **Email delivery is blocked by account state, not by code.** Two separate external causes,
  both visible in `backend.err.log` and on the order's `invoice.failed[]`:
  `customercare@aaharnest.com` is rejected `422 undeliverable_recipient` (that domain still
  has no live mailbox — already documented above for tickets), and the real
  `asishs@2pirad.com` send is refused `402 insufficient_credits` (the Emergent email credit
  balance is 0). The order still completes and the PDF is always downloadable in-app.
  **Nothing in the invoice code needs to change once credits are topped up.**
- **Attachment support on the managed email proxy is unverified.** It could not be exercised
  with 0 credits, so the send carries the PDF as a base64 `attachments[]` entry and falls
  back to a link-only email if the proxy ever rejects the field specifically.
- Invoice FSSAI / GSTIN / packer fields are placeholders (see above).
- New home/map/diaspora/festival copy is English-only across all 7 locales (inherited via
  the existing `en` fallback in `i18n.js`), except the festival greetings which ship an Odia
  line too. Consistent with the catalogue-copy policy already in this spec.
- The Odisha map is an illustrative silhouette, not a cartographically accurate boundary.

### Note on `.emergent/recordings/crash-17915352830*.md`
Two crash digests dated Oct 9 08:41 report `Can't find variable: categoryIcon` in
`CategoryCard`. These are **stale mid-edit HMR artifacts**, already resolved: the
`import { categoryIcon } from "@/lib/categoryIcons"` line landed in a later hot-update than
the `CategoryCard` body that used it. The import is present (`components/cards.jsx:12`) and
subsequent full-page loads render all 16 category icons with zero console errors.

### Home: "Our Farmers" split section removed (Oct 2026, on request)
The `Our Farmers` block (image + `home.farmersTitle` + "Meet Our Farmers" button,
`data-testid="home-farmers-btn"`) was deleted from `pages/Home.jsx`. The home page now runs
Made in India → Community → Articles. `/<lang>/farmers` itself is untouched and still
reachable from the Odisha sourcing map band (`odisha-map-farmers-link`), the header nav and
the footer. This also cleared a latent bug the section exposed: `home.farmersTitle` had no
entry in any `i18n.js` dictionary, so it rendered as the raw key string on screen.
`GreenBtn` and `Eyebrow` imports in Home.jsx are still used by other sections.

## Real Odisha map, +2 districts, honey/ghee dropped, raw-product heroes (Oct 2026)

### Real Odisha map (replaced the hand-drawn silhouette)
- `frontend/src/lib/odishaGeo.js` is a **GENERATED** file — do not hand-edit the path
  strings. Built from open 2011-census district GeoJSON
  (`github.com/udit-001/india-maps-data`, state Odisha, 30 districts) via:
  equirectangular projection with a `cos(latitude)` width correction (so the state is
  not horizontally stretched), then Douglas-Peucker simplification at eps 1.5 px on a
  560 px width, dropping sub-10px slivers. ~20 KB of inline path data, viewBox 560x469.
  Exports `ODISHA_VIEWBOX`, `ODISHA_DISTRICT_PATHS`, `ODISHA_CENTROIDS` (true
  area-weighted centroids of each district's largest ring) and `SOURCING_DISTRICTS`.
- `components/OdishaMap.jsx` now draws all 30 districts: the 22 non-sourcing ones as
  quiet context so the state still reads as Odisha, and the 8 sourcing districts as
  highlighted, **clickable/focusable `<path>` elements** (the shape is the hit target —
  `odisha-shape-<key>`), with a marker + outlined label for the active one only.
  The earlier hand-drawn blob and its percentage-positioned pins are gone.
- **Districts are now 8** (was 6): added **Ganjam** (southern coastal plain; groundnut,
  sesame, coconut, coastal rice — Berhampur named as the trading hub, since Berhampur is
  a city *inside* Ganjam, not a district) and **Kendujhar** (iron-hill plateau; niger
  seed, pulses, upland rice, millets). Heading copy is "Eight districts."
  NOTE: `DISTRICTS[].name` must match the GeoJSON district spelling exactly — that string
  is the key into both the path map and the centroid map.
- Fixed pre-existing dead links: district `to:` slugs had pointed at non-existent
  categories (`organic-spices-masalas`, `organic-dals-pulses`, `organic-honey-sweeteners`,
  `organic-oils-ghee`); they now use the real slugs.
- `pages/Pages.jsx` (farmers page) district list also gained Ganjam + Kendujhar.

### Honey and ghee are no longer sold
Both products and the whole category are **deleted**, not hidden.
- `backend/catalog.py`: removed the `organic-honey` category, all three honey products,
  the `HNY` SKU prefix, the `forest-honey` deal and the honey pack-size variants. The
  `HN` product-type constant was removed **together with its `"Honey"` value** — that
  tuple is positional unpacking, so dropping only one side would have silently shifted
  every later constant (`TE`, `NU`, `FL`, …). Verified post-change: `TE == "Tea"`,
  `WP == "Wellness Powder"`. Tulsi-tea copy no longer suggests adding honey.
- Live DB purge removed 6 docs (3 products + 3 pack-size variants:
  `raw-honey`, `forest-honey`, `multifloral-honey`, `raw-honey-250g`, `raw-honey-1kg`,
  `forest-honey-250g`), the category doc, and cleaned 1 dangling cart line. Catalogue is
  now **112 products / 15 categories**.
- Copy stripped of honey *and* ghee as things we sell: `lib/festivals.js` festive picks
  and blurbs, `lib/categoryIcons.js` (honey entry + the now-unused `Droplet` import),
  `pages/Home.jsx` (diaspora copy + SEO description), `pages/Shop.jsx` SEO,
  `lib/i18n.js` (`cat.organic-honey` removed from all 7 locales, search placeholder).
- Ghee still appears as a **home-kitchen ingredient inside recipe steps** (millet
  khichdi, pongal, etc.). That is deliberate — we are not selling ghee, and rewriting
  authentic recipes to omit it would make them wrong.
- Retired-category URLs: `pages/Shop.jsx` → `Category()` now tracks an `exists` state and
  renders "This category is no longer available." with links to All Categories / Shop.
  Previously an unknown slug rendered a bare "Category" heading plus "No products in this
  category yet", which reads as a bug — and `/categories/organic-honey` is now exactly
  that case for anyone with an old link or a stale search result.
  `components/common.jsx` → `EmptyState` gained an optional `sub` prop for this.

### Hero banner: raw product only, no cooked dishes
- Deleted `hero-spread.webp` (roti / pulao / salad / raita flat-lay) and
  `hero-idli.jpg|.webp` — both were the cooked-dish banners called out, and both carried
  a visible third-party "Grok" watermark.
- New landscape 1600x900 webp hero art in `public/images/`, all raw product:
  `hero-pulses.webp` (dark flat-lay of dals/lentils in bowls — the shared
  `HERO_FALLBACK`, also used behind campaign and festival slides),
  `hero-millets.webp` (millets, wholegrains and stone-milled flour) and
  `hero-oils.webp` (cold-pressed oil bottle with whole spices). The millets and oils
  images were generated to brief with the left third kept as dark negative space for the
  headline; the pulses image is licensed stock. Also downloaded but unused:
  `hero-pantry.webp`, `hero-spices.webp`, `hero-dals.webp`.
  A market-sack photo was rejected — it carried other brands' pack text.
- Hero now has 3 standing slides (brand / millets / spices+oils) instead of 2.

### Verified
Real map renders with 8 selectable district shapes; Ganjam and Kendujhar both click
through to the correct detail card. Hero cycles hero-pulses → hero-millets → hero-oils
with no cooked-dish art. Home and /categories contain no "honey" text; 15 category cards;
no honey category card; `GET /api/categories/organic-honey` → 404 and
`?category=organic-honey` → 0 products. Zero HTTP >= 400 and zero page errors beyond the
expected guest `/api/auth/me` 401s.

### Note: clicking district shapes in tests
`DISTRICTS` are concave real polygons, so a district's **bounding-box centre is not
necessarily inside its own fill** — Sundargarh's bbox centre lands in a notch belonging
to a neighbour. A Playwright `click()` (which aims at the bbox centre) can therefore
silently miss the shape and leave the previous selection in place. This is a test-harness
artifact, not an app bug: verified that clicking a point genuinely inside the fill
(`SVGGeometryElement.isPointInFill`) selects Sundargarh, and the `odisha-district-<key>`
pill always works. **Prefer the pills when automating this component.**

---
# Admin Studio (Nov 2026) — separate, secure admin app
- Entry: `frontend/src/studio/StudioApp.jsx`, selected in `src/index.js` when host starts with `admin.` (served at `/`) or path starts with `/studio` (preview). Lazily loaded; storefront untouched. `/:lang/admin` redirects to the Studio.
- Backend: `studio_security.py` (roles, perms, sessions, CSRF, TOTP, audit), `studio_auth.py` (/api/studio/auth/*, staff, audit), `studio_ops.py` (dashboard, orders, refunds, tickets, chats, grievances, documents, categories, content, legal; public `/api/content/faqs`, `/api/content/legal/{slug}`).
- Staff live in `db.staff` (separate from customer `db.users`). Sessions: `db.staff_sessions`, cookie `an_studio` (httpOnly, Secure, SameSite=Strict, path /api), idle 30 min / max 12 h, synchronizer CSRF header `X-Studio-CSRF` (+ legacy `X-CSRF-Token`).
- Sign-in stages: password → (password_change if policy fails) → (mfa_setup with QR + 10 recovery codes) → mfa → full. Lockout 5 fails / 15 min, rate limits per IP+email.
- ALL legacy `/api/admin/*` endpoints now go through `security.get_admin_user` → `studio_security.legacy_admin_gate` (studio session + MFA + permission mapped by path). Customer sessions grant nothing. Writes are audit-logged with before/after by `AdminHardening` middleware in server.py.
- Roles: super_admin, product_manager, order_manager, customer_support, refund_manager, content_manager, compliance_manager (see ROLES in studio_security.py). No self role change; only Super Admin grants Super Admin; last Super Admin protected.
- Refunds (`db.refunds`): REQUESTED → VERIFIED → APPROVED (different person + TOTP step-up) → PROCESSING (Razorpay API, or MANUAL_PAYOUT for COD) → COMPLETED only via Razorpay reconcile/webhook or a second person recording the UTR (+TOTP). REJECTED/FAILED.
- Audit (`db.audit_logs`): append-only, hash-chained (`/api/studio/audit/verify`), sensitive keys redacted.
- Seed respects `admin_managed` on categories/recipes/articles so Studio edits survive restarts. Legacy owner migrated to staff by `seed.migrate_admin_to_staff()`.
- FAQ page appends published Studio FAQs; legal pages show a published Studio override, else the built-in text.
- QA accounts/credentials: memory/test_credentials.md. API security suite: `python backend/tests/studio_api_check.py`.
- Deployment/DNS/Nginx/env: /app/ADMIN_STUDIO_DEPLOYMENT.md

## Mobile storefront (Nov 2026)
- Mobile menu (Header.jsx `mobile-nav-scroll`): glass drawer, scrollable list with momentum scrolling, hidden scrollbar, edge fade.
- `components/MobileShowcase.jsx` on Home (below hero), rendered only < 768px: live stats, swipe deck (right = add to bag, left = next), category marquee ribbons, "Walk the aisles" tabs + snap row. Real API data only. Tablet/desktop unchanged.

## FSSAI & ISO trust marks (Nov 2026)
- Stored in `db.app_config` key `trust_marks` (fssai, iso22000, iso9001: number, logo_url, valid_until, enabled).
- Studio page "FSSAI & ISO Marks" (perm documents.manage or legal.manage → Compliance Manager, Super Admin): edit numbers (FSSAI = 14 digits), upload official logo (PNG/JPG/WEBP ≤2 MB, magic-byte checked, stored in object storage, served via /api/files), show/hide; audit-logged.
- Public `GET /api/content/trust-marks` → footer `CertificationStrip` + product page `ProductTrustBadges` (components/CertMarks.jsx). Placeholder SVG marks + placeholder licence `10026XXXXXXXXX` until real values are saved.
- Footer redesigned (Footer.jsx): glow + wordmark watermark, animated link underline, "Certified & licensed" glass panel.
- EMERGENT_LLM_KEY restored in backend/.env (required for object-storage uploads: product images, documents, logos).

## Mobile redesign + deterministic search + product aliases (Nov 2026)

### Mobile (< 768px) — desktop untouched
- `hooks/useIsMobile.js` (matchMedia, sync first paint). `pages/Home.jsx` and `pages/Product.jsx` now branch:
  mobile renders `components/mobile/MobileHome.jsx` / `MobileProduct.jsx`; md+ renders the original trees (`DesktopHome`, `DesktopProduct`) unchanged.
  Root cause of the "old landing page on mobile": Home rendered MobileHero **plus** every desktop section on phones.
- `components/mobile/MobileHeader.jsx`: hamburger (Sheet) · logo · wishlist (live count) · cart (live count) + rounded search bar. Original `<Header />` is `hidden md:block`.
  Menu has Shop links + "Information & Support" accordion (About AaharNest / Customer Support / Legal Information / Explore) — exactly the Footer.jsx routes (`components/mobile/links.js`).
- Footer wrapped `hidden md:block` in Layout.jsx. MobileBottomNav (Home/Categories/Search/Wishlist/Account) unchanged; hidden on PDP/cart/checkout (PDP has its own sticky purchase bar).
- Home section order: hero → 4 trust items → categories (millets, dals, spices, oils, flours + Rice→/shop?q=rice) → popular (bestseller API) → Odisha heritage → Why AaharNest → combo packs (combo API) → recipes & stories.
- Generated editorial imagery (dry staples only, no fruit/veg) in `frontend/public/images/m/*.webp` (480/960 + 320 category). Product cards/PDP use only real catalogue images.
- PDP: swipe gallery + dots, share/wishlist, rating or "Be the first to review this product.", pack-size chips, qty, highlights from real fields only, accordions (sections with no data are omitted), related products, verified reviews, sticky Add to Cart / Buy Now.

### Search (backend/search_engine.py)
- Tiers: 1 exact name · 2 normalized name (case/space/punctuation, "Organic"/"Cold-Pressed" fillers, bracketed alt name) · 3 approved alias · 4 all query words in name · 5 all query words in category/sub-category name. Plural folding (oats→oat). No description / search_keywords matching, no fuzzy results — misspellings only return `did_you_mean`.
  Old root cause: `_text_query` OR-matched each word against description/category/search_keywords, unranked, including non-primary variants.
- `GET /api/search?q=` → `{products[match_type, pack_sizes], recipes, articles, counts, did_you_mean}`; `GET /api/search/suggest?q=`; `/api/products?q=` uses same ranking (explicit sort overrides).
- Analytics: `search_logs` (q, norm, results, zero, alias_hit). `GET /api/studio/search-insights` (products.manage).
- Aliases: optional `aliases[]` (+ derived `aliases_norm`, `alias_tokens`) on products, applied to all pack-size siblings. `GET/PUT /api/studio/products/{slug}/aliases` (products.manage, audit `product.aliases_updated`, 409 on conflict with another product's name/alias). Admin UI: Studio → Catalog → edit product → "Search aliases".
- Seeded once (app_config `aliases_seed_v1`) only the owner-approved: Ragi → Finger Millet, Mandia, Nachni; Mustard Oil → Sarson Oil; Turmeric Powder → Haldi Powder. No Almond Oil product exists, so no Badam alias.

## Categories redesign, local names, recently viewed, heritage page (Nov 2026)
- Mobile tagline: "Know your food. Choose with Confidence." (MobileHome hero + mobile SEO title).
- **Mobile Categories** (`components/mobile/MobileCategories.jsx`, branched from `Shop.jsx > Categories` via useIsMobile; desktop grid unchanged):
  dark green→ivory backdrop, Konark line-art SVG, filter chips (fixed slug groups: Grains / Oils / Spices / Traditional — chip hidden if none live),
  rotating featured banner (admin-picked ≤3), 15 category cards with unique generated photos (`/images/m/cc_*.webp`) + live `product_count`,
  trust strip, "A Taste of Odisha" banner → `/odisha-heritage`.
- MobileHeader has a dark variant on `/categories` (glass buttons, "Odisha's Authentic Food Store"), voice-search mic only when the browser supports SpeechRecognition (fills SearchDialog `initialQuery`).
- MobileBottomNav restyled: ivory glass, rounded top, dark-green active pill.
- `GET /api/categories` now also returns `product_count` per category (primary published variants) and `featured` slugs (app_config `featured_categories`, default millets).
  Studio: `GET/PUT /api/studio/featured-categories` (products.manage, audited); panel on Studio → Categories.
- Local names: `odia_name` (existing data kept) + new `hindi_name`, `bengali_name`. Searchable at tier 3.5 ("local"), any script (Indic marks preserved by normalize).
  Studio: `GET/PUT /api/studio/products/{slug}/local-names` (audited, applies to all pack sizes); editor in product dialog. Product dialog save no longer sends alias/local-name fields.
- Recently viewed: `lib/recent.js` (localStorage, 10 slugs) recorded on every PDP view; `GET /api/products?slugs=a,b` returns them in order; row on mobile home.
- `/odisha-heritage` page (`pages/Heritage.jsx`): 5 short chapters, general food-culture facts only, linked from mobile home heritage section and the categories banner.

## Image pipeline, Combo Builder, chip banners, Hindi/Odia voice search (Nov 2026)
### Product image pipeline (central service: backend/image_pipeline.py, routes backend/studio_images.py → /api/studio/images, perm products.manage)
- Flow: upload (single/bulk ≤20, or Catalog product-dialog upload, or "Process existing catalogue images" backfill) → validate (magic bytes, ≥300px, ≤15MB)
  → duplicate check (sha256 exact + dHash ≤5 → 409-style "duplicate" result, admin can force) → original stored PRIVATELY (`aaharnest/private/originals/…`, never overwritten;
  `/api/files/*private*` → 404; admins view via `/api/studio/images/{id}/file/original|enhanced`) → enhancement → quality checks → derivatives → status `review`.
- Enhancement: Gemini `gemini-3.1-flash-image-preview` (Emergent LLM key) with a strict "retouch only" prompt, then a structural check (edge correlation ≥0.72, colour shift ≤28, aspect ±3%);
  failures/unavailable AI → deterministic classic correction (limited white balance, gentle brightness/contrast, light unsharp). Enhanced base cached per version (no repeat AI cost);
  "Regenerate enhancement" forces AI again; "Restore original" renders the original with watermark (no enhancement).
- Derivatives per version: square 1200/800/400/160 (+ landscape 1200×675), WebP all, AVIF 800/400, JPEG 1200; contain on edge-colour canvas (≤1.5× Lanczos upscale), EXIF dropped.
  Watermark composited into every derivative: real logo mark (backend/assets/aaharnest-mark.png) + "AaharNest", bottom-right, 3.5% margin, 65–80% opacity, green on light / white on dark, backing pill when busy.
  Central config app_config `watermark` {position, scale, opacity, version}; "Regenerate published" re-renders all published images from stored bases (new versions await approval).
- Records: `product_images` {id, product_slugs, slot, source, source_url, original_path, sha256, dhash, enhancement, versions[{n, kind, enhancement_version, watermark_version, derivatives, quality.flags, status}],
  current_version, published_version, status queued|processing|review|failed|published|rejected|superseded, history[]}. Audit events `images.*`.
- Publishing (approve version n) rebuilds the product gallery: per slot the published pipeline image, else the legacy image (snapshot in `products.legacy_images`).
  Sets product `image` (800 webp), `images` (1200 webp) and `image_set` (all derivative URLs). Storefront `components/ProductImg.jsx` renders AVIF/WebP srcset from `image_set`.
- Worker: 2 in-process asyncio workers (start on app startup; resume stuck jobs). Studio page: Catalogue → Product Images.
### Combo Builder
- `/build-your-combo` (pages/ComboBuilder.jsx); `GET /api/combo-builder` (millets, dals, spices in stock), `POST /api/cart/combo` adds ONE cart line `my-combo-<id>` with `custom_combo.items`.
  Server prices it: sum of members, 5% off at 3+ items, 10% at 5+ (COMBO_TIERS in routes.py). Checkout re-validates and decrements each member's stock.
### Other
- Mobile Categories: Grains/Oils/Spices chips swap the featured banner to that category's photo.
- Voice search language picker (English / Hindi / Odia → en-IN / hi-IN / or-IN, remembered). Backend transliterates Devanagari/Odia queries (indic-transliteration) + small generic glossary
  (tel→oil, dali→dal, chaula→rice, sorisa→mustard…), snapped to real catalogue words; native-script local names still match directly.

## Global mobile design system + Account redesign (Nov 2026)
- Phones (<768px) use ONE header everywhere: `components/mobile/MobileHeader.jsx` (always the dark Categories variant: glass menu/wishlist/cart buttons, glass search pill, voice mic + language).
  Desktop/tablet ≥768px keep the original header (user choice: phones/tablets only — tablets ≥768 currently still get the desktop header).
- Design tokens + shared classes in `src/index.css`: CSS vars `--an-*`, `.an-btn-primary|gold|secondary|secondary-dark`, `.an-chip` (lime when aria-pressed/is-active), `.an-icon-btn`, `.an-input`.
  Shared blocks in `components/mobile/MobileAccount.jsx`: `AnCard`, `AccountProfileCard`, `AccountMenuCard`. Shared data: `lib/india.js` (`STATES` 28+8, `ORDER_STATUS`/`statusMeta`).
- Account (mobile): `/account` = dashboard (profile card, real stats from /orders, /me/wishlist, /me/addresses, menu cards, support card); sub-pages show a back bar.
  New routes: `/account/profile` (Personal Information) and `/account/payments` (honest info page). Notifications page is now honest info (no fake toggle). Desktop account layout unchanged.
- Orders: coloured status pills (Order Placed / Processing / Shipped / Out for Delivery / Delivered / Cancelled).
- Addresses: Home/Work/Other label, district, state dropdown, default flag, edit + set-default. Backend: `PUT /api/me/addresses/{id}`, `POST /api/me/addresses/{id}/default`;
  POST/PUT validate 6-digit PIN, Indian mobile, state in the 36-name list ("&" accepted for "and"). First address becomes default. Checkout unchanged.
- NOT yet built (deferred): Google Maps autocomplete (needs a Google Maps API key), verified-unique mobile numbers (no SMS OTP provider in the app yet), AaharNest Coins loyalty.

## AaharNest Coins, mobile verification, Maps address search, order timeline (Nov 2026)
- **Coins** (`backend/loyalty.py`): append-only `coin_ledger` (unique `idem`), `coin_wallets.balance` projection (atomic $inc; redemption = conditional update → no overspend).
  Rules in app_config `coins` (defaults: 2% earn, ₹0.10/coin, 10% max redeem of product subtotal, min 10, no expiry). earn = floor(item line total − pro-rata coin discount) × 0.2.
  Checkout: `GET /api/me/coins/quote`, `OrderIn.use_coins` (server computes amount). Order stores `coins_redeemed`, `coins_discount`; per-item EARN_PENDING.
  Status hook in `PUT /api/admin/orders/{n}/status`: DELIVERED → EARN_CREDIT once; CANCELLED → pending VOID + REDEEM_REFUND; REFUNDED → EARN_REVERSAL (may go negative) + REDEEM_REFUND. Failures → `coin_failures`.
  Customer: `GET /api/me/coins`, `/account/coins`; "Earn N AaharNest Coins" on cards/PDP (`lib/coins.jsx`). Admin (settings.manage): Studio → Customer care → AaharNest Coins
  (`/api/studio/coins/config|customer|adjust|reconcile`, adjustments need a reason, audited). Partial item returns via the refunds module do not yet adjust coins.
- **Mobile verification** (`backend/mobile_verify.py`): `POST /api/me/mobile/request|verify`; unique `mobile_claims.mobile`; hashed codes, 10-min expiry, 60s cooldown, 5/hour, 5 attempts.
  Provider: `SMS_PROVIDER=msg91` + `MSG91_AUTH_KEY` + `MSG91_TEMPLATE_ID`; otherwise simulator (code shown in UI ONLY on preview/localhost hosts, never logged). Verified number is locked;
  admin reset `POST /api/studio/customers/mobile-reset` (reason required, audited). Card on Account → Personal Information.
- **Google Maps**: `GET /api/config/maps` returns `GOOGLE_MAPS_BROWSER_KEY` (empty → search hidden, manual entry). `components/account/AddressSearch.jsx` uses Places (new) AutocompleteSuggestion, India only,
  fills address/locality/city/district/state/PIN/place_id/lat/lng (blank when Google lacks them); all fields stay editable.
- Orders on mobile always show the step timeline with dates.

### Coins — partial returns & header balance (Nov 2026)
- Studio refund request accepts optional `items: [{index, qty}]` (validated against the order). When a refund COMPLETES:
  full refund → `loyalty.on_status(REFUNDED)` (takes only the remainder); partial → `loyalty.on_partial_refund`:
  credited items → EARN_REVERSAL (idem `reverse:{refund_id}:{i}`); still-pending items → EARN_PENDING_REDUCTION
  (status ACTIVE, `parent` = pending idem; shrinks the credit on DELIVERED); redeemed coins returned by refund-amount
  share (REDEEM_REFUND idem `redeem-refund:{refund_id}`). No items picked → refund amount ÷ order total applied to every item.
  CANCELLATION-type refunds don't touch coins (order CANCELLED status handles that).
- Mobile header shows a coin-balance chip (`mobile-header-coins`) beside the cart for signed-in shoppers → /account/coins.

## Compact animated festival banner (Nov 2026)

### Root cause of "festival banner not showing on mobile"
`pages/Home.jsx` renders `<MobileHome />` *instead of* the desktop tree below 768px, and
MobileHome had no festival/campaign banner at all — the only festival surfaces (date-driven
`FestivalRibbon`, hero carousel `hidden md:block`) lived in `DesktopHome`. The campaign fields
the API already stored (`festival`, `animation_preset`, `animation_intensity`, `heading`,
`subtitle`, `priority`, `target_category`) were consumed by no component, and the ribbon's
festival activation came from hardcoded dates in `lib/festivals.js`.

### What exists now
- `GET /api/campaign/festival` (routes.py) — the single live campaign that has `festival` set:
  status `active`, inside start/end (Studio enters Asia/Kolkata, stored UTC), highest `priority`
  wins on overlap, then latest start. Adds `campaign_year` (IST; a December New Year campaign
  -> next year) and `has_products`. `GET /api/products?campaign=<slug>` lists one campaign's products.
- `seed.py` FESTIVAL_TEMPLATES — 7 starter campaigns `festival-<key>` (durga-puja, diwali,
  christmas, new-year, rath-yatra, holi, makar-sankranti), inserted once with `$setOnInsert`,
  INACTIVE, undated, discount 0. Studio owns them afterwards.
- Preview demo state: `festival-diwali` published live (15% off, 4 oil products, 14-day window,
  priority 20) via `backend/tests/festival_smoke.py <https base>` (Studio login + TOTP).
- Frontend: `components/festival/FestivalBanner.jsx` (`FestivalBanner`, `HomeFestivalBanner`,
  `useFestivalCampaign` — react-query `["festival-campaign"]`, localStorage-cached),
  `FestivalFx.jsx` (per-preset layers), `festival.css` (keyframes + container queries),
  `lib/festivalMeta.js` (art, scrim colours, framing, discount label, CTA path, IST helpers).
  Mounted at the top of `MobileHome` (`mobile-festival-banner`) and below the category strip on
  desktop (`desktop-festival-banner`). The old `FestivalRibbon` was removed.
- `lib/festivals.js` `useFestivalTheme()` is now driven by the live festival campaign (backdrop
  + desktop hero festival slide follow Studio); `upcomingFestival()` teaser still uses its table.
- Banner: 96px, full width, 14px radius, full-background art (`object-cover`, per-festival
  object-position), L->R scrim, FX under the scrim (behind copy), right-zone foreground (diyas,
  sleigh + lights, kites) never under the copy/CTA column, whole banner is the tap target.
  Layout uses CSS container queries on `.fb-root`, so the Studio preview frame matches phones.
  Sacred artwork (Durga, Rath Yatra) is never moved/scaled; only light/particles animate around it.
- Performance: transform/opacity keyframes only, no JS animation loop; IntersectionObserver +
  visibilitychange set `data-play="off"` -> animation-play-state paused; `prefers-reduced-motion`
  (or Studio "Show static fallback") -> `data-motion` static: no animations, transient FX hidden.
  Custom image failing to load falls back to the starter art.
- Studio -> Homepage & Banners (`studio/pages/FestivalBannerEditor.jsx`): festival, priority,
  animation preset (auto/none/any festival) + intensity (subtle/standard/lively), background
  upload (`POST /api/admin/upload-image`) or starter art, heading/subtitle (`{year}` token),
  discount type/value/label, CTA text, CTA target category, product picker, IST schedule,
  status; live preview at 320/360/375/390/430 + scaled desktop, animated/static toggle, replay;
  Save / Save & publish (`admin-publish-btn`). Table shows Festival, Priority, Live/Scheduled/Draft.
- Needs `content.manage` (Content Manager / Super Admin). Product Manager cannot open Banners (RBAC).

### Verified
festival_smoke.py 11/11 over the public URL (publish, priority overlap, future schedule hidden,
400 unknown festival, 400 end<start, 401 anonymous). Browser: 320/360/375/390/430 -> 96px,
radius 14px, 0 horizontal overflow, CTA never overlaps the FX zone; desktop 1200x96; all 7 presets
in the Studio preview; 28 animations run in view, all paused off-screen, 0 under reduced motion.

## Festival countdown chip + Studio-driven "coming up" teaser (Nov 2026)
- `GET /api/campaign/festival` now also returns `seconds_left` (server clock). The frontend sets
  `_endMs = fetch time + seconds_left`, so phones with a wrong clock still count down correctly.
- Banner chip `festival-banner-ends-in` sits on the eyebrow line ONLY in the last 48h
  (`endsInLabel` in lib/festivalMeta.js): >24h "Ends in 2 days", <=24h "Ends in N hrs",
  <1h "Ends in N min". Re-renders every minute; the storefront banner hides itself the moment the
  campaign ends. Studio preview shows the chip from the form's IST end time.
- `GET /api/campaign/festival/upcoming?days=45` (1–180, invalid -> 422): next campaign with a
  festival, status active, start in the future and within N IST calendar days; soonest start wins,
  then higher priority. Returns `in_days` (IST), `campaign_year`, subtitle, target_category.
- Desktop `UpcomingFestivalStrip` (`upcoming-festival-strip`) reads that endpoint: "🎄 Christmas
  in 10 days · <subtitle>", CTA -> target category or /shop. Hidden while a festival is live, when
  nothing is scheduled, and on fetch error. Drafts (inactive) are never teased.
- `lib/festivals.js` no longer holds ANY festival dates (fixed/years tables, windowFor and
  upcomingFestival removed) — copy/mood only.
- Fixture helper: `python tests/festival_state.py ending|upcoming|both|restore` (direct DB, preview only).

## Global product card redesign — Nature-Tech (Nov 2026)
- ONE tile: `components/product/ProductCard.jsx` (+ `product-card.css`). `cards.jsx` re-exports it as
  `ProductCard`; `mobile/MobileProductCard.jsx` is a thin alias. Exports `PC` (brand tokens) and
  `PRODUCT_GRID` = 2 cols phone / 3 tablet (md) / 4 desktop (lg) — used by Shop, Category, Lists
  (deals, best sellers, new arrivals, top picks), Home top sellers + today's deals, Wishlist,
  Recipes, PDP related products. Combo Boxes keep `ComboCard` (bundle contents/savings).
- Card: image 6:5 (<400px), 4:3 (400–639px), square (sm+) -> ~138px at 375, 145px at 430; discount
  badge top-left (+ live deal / deal ended), glass wishlist top-right, PackBrandTag watermark,
  seller line (`seller_name`/`brand`), 2-line title, Odia name, pack-size chip, price + struck MRP
  only when discounted, gold "Earn N Coins" chip (real `/coins/config` rules), deal clock.
- Action: one emerald-gradient Add to Cart (loading "Adding…" -> "Added" check) that becomes an
  in-cart quantity stepper (`qty-dec/inc/value-{slug}`, capped at stock, 0 removes the line).
  Card adds do NOT open the cart drawer (toast + header count confirm). Buy button removed from
  cards — Buy Now stays on the PDP only. Quick-view modal removed with the old card.
- Wishlist state shared by all cards via react-query `["wishlist-slugs"]` (`/me/wishlist`,
  only when signed in; optimistic toggle with rollback). Guests get the sign-in toast.
- testids: `product-card-`, `product-link-`, `discount-badge-`, `wishlist-`, `price-`, `mrp-`,
  `coins-`, `pack-size-`, `add-to-cart-`, `added-`, `qty-stepper-` (+slug). The old `m-*` mobile
  testids are gone (same card everywhere). Reduced motion disables zoom/pop/sheen.
- Verified: 320/375/430 2-up equal rows with aligned buttons, tablet 3, desktop 4, 0 overflow,
  0 console errors; add/stepper/remove, wishlist add/remove signed-in (state synced on the
  Wishlist page); PDP unchanged apart from its related-products grid.

## Voice search — REMOVED (Nov 2026, at the owner's request)
- No microphone or voice-language controls in the mobile header or the search dialog; search is
  typed only. lib/voiceSearch.js, components/voice-search.css and POST /api/search/voice-resolve
  were deleted. SearchDialog is back to its typed-search version.
- Kept: search_engine.clean_spoken/COMPOUNDS — typed did-you-mean rejoins split compounds
  ("ground nut oil" -> "groundnut oil").

## Google Growth & SEO Studio (Nov 2026)
- Studio nav: Growth -> "Google Growth & SEO Studio" (/studio/growth-seo), perm `seo.manage` (new; Super Admin
  + Content Manager). 14 tabs: Overview (launch readiness), Search Console, Technical SEO, Merchant Center,
  Product SEO, Content & Blog SEO, GA4, GTM, Google Ads, AdSense, Sitemap & Indexing, SEO Audit,
  Integrations & Settings, Activity Logs. File: studio/pages/GrowthSeo.jsx. Backend: backend/seo_studio.py.
- Honest states: configuration_required | configured | connected (ONLY after a real Google API call
  succeeded for the saved identifier) | waiting_review (AdSense until owner confirms) | error (last test failed).
- Credentials: GOOGLE_SERVICE_ACCOUNT_JSON backend secret (service account; never returned — only its
  e-mail). Scopes: webmasters (GSC search analytics, URL inspection, sitemap submit), analytics.readonly
  (GA4 Data API), content (Merchant API). Retries 429/5xx with backoff. Google Ads API (dev token + OAuth)
  NOT implemented — conversion ID/label only; nothing creates campaigns or spends money.
- Non-secret config in app_config key `seo_studio` (gsc_property, ga4_property_id, merchant_id,
  ads_conversion_id/label, adsense_approved, status.<svc>, last_audit, feed_last_served). Site tags (GA4
  G-ID, GTM, AdSense pub, GSC verification) stay in `site_integrations`; Studio edits them via
  PUT /api/studio/seo/site-tags (same validators; no free-form scripts).
- DB change: products.seo {seo_title, meta_description, image_alt, noindex, approved_at, approved_by}
  (Product SEO tab, duplicate titles rejected). Public GET /api/seo/product/{slug} feeds the PDP head.
- Merchant: GET /api/merchant/feed.xml (RSS 2.0 g: namespace, live from catalogue: id=sku|slug, price/
  sale_price INR, availability, condition new, brand, item_group_id, size, product_type,
  identifier_exists=no unless a real gtin). Register as scheduled fetch in Merchant Center.
- robots.txt: frontend/scripts/gen-robots.js writes public/robots.txt on prestart/prebuild from
  REACT_APP_BACKEND_URL (root robots was previously the SPA HTML). Sitemap at /api/sitemap.xml excludes
  noindex products; article lastmod added.
- useSEO (components/common.jsx): title, description, canonical (/{lang}/path, no query), robots, html
  lang, hreflang en/hi/or/x-default, OG/Twitter, JSON-LD + BreadcrumbList. PDP: Product+Offer JSON-LD.
- Consent: SiteIntegrations loads GA4/GTM/AdSense only after the consent banner (an_consent_v1=granted).
  GTM set -> GA4 not loaded directly (dataLayer events). AdSense only when approved + consent + not on
  cart/checkout/payment/account. lib/analytics.js: view_item, add_to_cart, remove_from_cart, search,
  begin_checkout, purchase (once per order_number, grand_total, INR).
- Audit (POST /api/studio/seo/audit): catalogue/content checks; live crawl, speed and rendering are
  listed as NOT checked. Activity = audit_logs seo.* / product / campaign / article / recipe.
- Smoke: python backend/tests/seo_smoke.py <https base> (18 checks).
- Live website URL (editable, Nov 2026): `LiveDomain` panel on Overview, Sitemap & Indexing and
  Integrations tabs (data-testid seo-live-domain-input / -save / -clear / -current / -source).
  PUT /api/studio/seo/site-url {live_site_url} (seo.manage; normalised to scheme://host, "" clears, paths/
  queries rejected 400) -> app_config `seo_studio.live_site_url`. GET /studio/seo/integrations returns
  `site_url` {configured, effective, source studio|env|request, sitemap_url, feed_url, robots_url}.
  Backend origin resolver `growth.site_url()`: Studio value > APP_URL env > request host — used by
  /api/sitemap.xml, /api/robots.txt, /api/merchant/feed.xml, GSC sitemap submit, AdSense ads.txt test,
  readiness checks. Public GET /api/site-integrations exposes `site_url` (Studio value only, else null);
  frontend lib/siteOrigin.js (set by SiteIntegrations, `useSiteOrigin` hook) drives canonical, hreflang,
  og:url/og:image, BreadcrumbList and Product/Article/Recipe/Organization JSON-LD; falls back to
  window.location.origin. Static public/robots.txt still comes from gen-robots.js at build.
  Smoke: python backend/tests/site_url_smoke.py <https base> (13 checks; clears the value at the end).
- Check my domain: POST /api/studio/seo/site-url/check (seo.manage) fetches {base}/ (HTML 200),
  {base}/api/sitemap.xml (valid XML, locs on base) and {base}/robots.txt (root file with
  "Sitemap: {base}/api/sitemap.xml"); non-https adds a failing HTTPS row. Saved to seo_studio.domain_check,
  returned as site_url.last_check when its base matches. UI testids seo-live-domain-check,
  seo-domain-check-result, seo-domain-check-<label>.
- Download robots.txt (seo-robots-download): blob of public GET /api/robots.txt, built by
  growth.robots_body(base) with the same rules as gen-robots.js + Disallow /*/admin.
- Emails: invoice_customer_email_html(..., base=) and order_status_email_html(..., base=) add a
  "View order" button to {base}/en/account/orders; routes.py passes await growth.site_url()
  (Studio live URL > APP_URL). Button omitted if base is not https.
