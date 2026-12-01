# AaharNest — Final production handover (June 2026)

Companion documents: `GOOGLE_SETUP.md` (step-by-step Google configuration), `PRD.md` (feature history), `test_credentials.md`.

## 0. Razorpay online checkout — TEST MODE (added June 2026)
**Status:** built and tested against a simulated gateway (29/29 lifecycle checks) and the public preview with keys missing (testing agent iterations 5 & 6, 100%). **No real Razorpay test payment has run yet because the test keys have not been saved.** Voice search was not built, as you asked.

**Customer flow:** at checkout the customer picks *Online Payment – Razorpay* (UPI, cards, net banking, wallets) or *Cash on Delivery*. COD has not changed. When the customer pays online:
1. The server prices the cart and creates the Razorpay order (amount in paise, receipt = order number). The AaharNest order starts as `PENDING_PAYMENT` and its stock is held.
2. The Razorpay modal opens. When the payment succeeds, the server checks the HMAC-SHA256 signature of `order_id|payment_id` and confirms the amount with Razorpay, capturing it if it is only authorised. Then the order becomes `PLACED` / `PAID`. Coins and the invoice email follow only after this step.
3. If the signature does not match, the server returns 400 and the order stays unpaid. If the modal is closed or the payment fails, the attempt is logged and the order page offers **Retry Payment** (same Razorpay order) or **Cancel Order**.
4. After a 30-minute hold, an unpaid order is cancelled automatically, and its stock and coins are returned. Before cancelling, the server asks Razorpay whether the payment actually went through, so a late success is never lost. If money arrives after a cancel, the order is flagged *needs refund* in Studio.
5. Duplicate protection: the browser callback and the webhook can both arrive. The paid transition is atomic and happens once. Webhook events are de-duplicated by `X-Razorpay-Event-Id`.
6. Guards: an unpaid order cannot be shipped or set to any status except Cancelled. It has no tax invoice, and no refund can be raised against it. The existing Studio refund flow (approve → initiate → webhook/reconcile) works for paid online orders unchanged.
7. **Live keys are refused.** If an `rzp_live_` key is set, checkout and refunds turn off until `RAZORPAY_ALLOW_LIVE=true` is also set, and that should happen only after your approval.

**Environment variables (backend, server-side only; nothing is sent to the browser except the public Key ID):**
| Key | Purpose | State |
|---|---|---|
| `RAZORPAY_KEY_ID` | Test key ID (`rzp_test_…`) | **Not set yet** |
| `RAZORPAY_KEY_SECRET` | Signs/verifies payments | **Not set yet** |
| `RAZORPAY_WEBHOOK_SECRET` | Verifies webhooks | **Not set yet** |
| `RAZORPAY_ALLOW_LIVE` | Must be `true` before live keys work | Leave unset |

**Webhook setup (Razorpay Dashboard → Test Mode → Settings → Webhooks):** URL `https://<your-domain>/api/studio/webhooks/razorpay`, with the same secret as `RAZORPAY_WEBHOOK_SECRET`. Events: `payment.captured`, `payment.failed`, `order.paid`, `refund.processed`, `refund.failed`.
**Scheduled job:** `payments-expire` runs every 10 minutes (`.emergent/crons.yml`). Expiry also runs whenever a customer opens their orders.

**Endpoints:** `POST /api/orders` (with `payment_method: "razorpay"`, this creates the Razorpay order), `POST /api/payments/razorpay/verify`, `/order` (retry), `/failed`, `/cancel`, `GET /api/payments/config`, `POST /api/cron/payments-expire`.
**Files:** `backend/payments.py` (new), `backend/routes.py`, `backend/studio_ops.py`, `backend/server.py`, `frontend/src/lib/razorpay.js` (new), `pages/Checkout.jsx`, `pages/OrderConfirmation.jsx`, `pages/Account.jsx`, `studio/pages/Orders.jsx`, `studio/ui.jsx`, `lib/india.js`, `.emergent/crons.yml`, `.gitignore`. Tests: `backend/tests/razorpay_flow_check.py`, `backend/tests/test_razorpay_public.py`.
**How to test once the keys are saved:** add an item to the cart → Checkout → Online Payment → pay with a Razorpay test card or the test UPI ID `success@razorpay` (use `failure@razorpay` to see a failure) → the order page shows "Paid online via Razorpay". Also try closing the modal, then Retry. Refunds go through Studio → Orders → Refund as before.

**Security / data housekeeping in this pass**
- The Git history scan found no committed `.env` files and no key-like strings. `.env` files are now in `.gitignore`. Nothing needed rotating. If your audit found secrets on a GitHub copy, rotate those keys in their provider dashboards.
- Test order `AN261104249464` was cancelled (recipient name "TEST_ Asish QA", created by a QA run). Its 2 × Ragi were returned to stock.
- There are 8 QA staff accounts (`@qa.aaharnest.com`). **They were not deleted and are waiting for your approval.**
- Please check your customer profile name, city and saved addresses. Earlier tests changed them.


## 1. Completed in this pass
- **FSSAI / ISO badges.** The badge design is unchanged. Studio → *FSSAI & ISO Marks* edits the number, validity date, official logo and Show/Hide switch for each badge (this existed already). New behaviour:
  - A badge counts as a **placeholder** until a real number is entered (an empty number, or the demo `10026XXXXXXXXX`). The Studio card shows "Placeholder — hidden on the live site".
  - **Production domain:** placeholder or expired badges are never sent. `/api/content/trust-marks` returns only enabled badges that have a real, unexpired number.
  - **Preview hosts:** placeholders are shown but labelled *"Sample · not verified"* / *"Sample badges · preview only"*.
  - Badges no longer appear briefly with default values before the server responds.
- **SEO fixes.**
  - One `<h1>` on Shop, Categories and category pages. They look the same as before.
  - Category pages have CollectionPage and BreadcrumbList structured data.
  - Article structured data now includes datePublished, dateModified, publisher, mainEntityOfPage and a breadcrumb.
  - Members-only recipe detail pages were removed from the sitemap. Before, Google was sent to the sign-in redirect. The public `/recipes` listing stays.
  - The static `robots.txt` now matches the API version (`Disallow: /*/admin`).
- **Drafts are not public.** Draft recipes and articles can no longer be opened through public URLs.
- **Google Ads.** Purchase conversion tracking was configurable but never fired. It now fires once per order after cookie consent (direct GA4 mode; with GTM, set the tag up inside GTM).
- **Automatic article sync.** Publishing, unpublishing or editing an article is logged in *Catalogue Sync*. A published article with no body raises an alert.
- **Security.**
  - Rate limits could be bypassed with a forged `X-Forwarded-For` header. The client IP is now read from the trusted proxy hop (`TRUSTED_PROXY_HOPS`, default 2).
  - New per-account customer login cap: 20 attempts per 15 minutes from any IP.
  - The Studio per-IP+email limit (4) is now below the account lockout (5), so a single IP cannot lock a staff account.
  - Rate-limit memory is now bounded.
- **Data safety on deploy.** `seed.py` no longer deletes or overwrites products, categories or recipes at startup. A seed-version bump now only inserts missing seed products.
- **Customer UX.**
  - Checkout pre-fills the default or latest saved address. It stays editable.
  - Order lines show the pack size on checkout, confirmation, account orders and the Studio order sheet (with SKU).
  - On phones, the chat button no longer covers cart and checkout totals.
- **Content editor.**
  - Studio article Body uses `##` for headings and `-` for bullets, and is turned into storefront sections.
  - Partial updates no longer wipe tags or body.
- **Data repairs.**
  - The owner's customer profile (name and city) had been overwritten by an old test. The name is now set to **"Asish"**, which is a guess — please correct it in your profile. The city was cleared.
  - That test is now skipped.

## 2. Test results (actual)
| Run | Result |
|---|---|
| Testing agent iteration 3 (full customer + Studio regression, desktop 1920 + mobile 390) | Backend 70/70; frontend: all requested flows work. Defects found were then fixed. |
| Testing agent iteration 4 (re-test of fixes) | 9/9 fixes pass; backend 100%, frontend 100% |
| `tests/growth_ai_smoke.py` | 25/25 without AI, 30/30 with AI |
| `tests/test_growth_ai_batch.py`, `test_growth_ai_studio.py`, `test_prod_readiness_iter3.py` | All pass |
| Older test files (`test_aaharnest.py`, `test_admin.py`, `test_shop_redesign.py`, `test_new_features.py`, `test_tscheck_voice_resolve.py`, `test_tscheck_seo_files.py`, `test_tscheck_traffic_tracking.py`) | Out of date: they expect old catalogue counts, the old storefront-session admin, and a `voice-resolve` endpoint that this codebase does not have. They were not treated as app defects. |

The customer flows below were checked by actually using them:
- search, including the Odia term "mandia"
- filters and sort
- product page pack-size switch and quantity buttons
- wishlist
- cart add, change and remove
- COD checkout, the confirmation page and the invoice
- account orders
- profile edit
- logout
- registration up to the OTP step

Studio was checked for product edits, order status changes and that every page renders.

## 3. Outstanding issues and gaps (not fixed — need a decision or external input)
1. **Razorpay online payment is not built.** Checkout is Cash on Delivery only; the UI says online payment is "coming soon". Razorpay is wired only for refunds and needs `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` and `RAZORPAY_WEBHOOK_SECRET`. I can build it as a next step.
2. **Voice search does not exist in this codebase.** There is no microphone button and no voice endpoint, although an old test refers to one. I can build it if you want it.
3. **`.env` files are tracked in git.** Pushing to a public GitHub repository would expose secrets. Use a private repo, or ask Emergent support before excluding `.env`, because deployment may rely on it.
4. Rate-limit counters are per process and reset when the server restarts. This is acceptable for a single instance; use a shared store if you scale out.
5. Desktop: the "Need help?" chat button overlaps the footer language selector at the bottom right.
6. Footer "Made in India" pill has low contrast.
7. The search dialog's "Also known as" subtitle doesn't show the matched local name.
8. The wishlist button has no pressed state or "removed" toast.
9. The Studio "Valid until" field uses the browser's own date picker.
10. Every product's `origin` text says "Sourced from organic farms in Odisha", but `organic_status` is false. Correct the data, or the AI drafts will keep being flagged.
11. Recipe detail pages need sign-in, so search engines cannot index them. That is a business choice; making them public would let them rank.

## 4. Google accounts and credentials you need to configure
See `GOOGLE_SETUP.md`. Summary:
- **Google Cloud project with an OAuth Web client.** Add `GOOGLE_OAUTH_CLIENT_ID` and `GOOGLE_OAUTH_CLIENT_SECRET`. Redirect URI: `https://YOUR-DOMAIN/api/studio/seo/google/oauth/callback`.
- **Enable three APIs:** Search Console API, Analytics Data API and Merchant API.
- **Search Console:** Owner of the property.
- **GA4:** Admin or Editor on the property.
- **Merchant Center:** Admin.
- **GTM:** Publish rights on the container.
- **Google Ads** (when advertising): conversion ID and label.
- **AdSense** (after approval): publisher ID.

## 5. Environment variables
| Variable | Status |
|---|---|
| `MONGO_URL`, `DB_NAME` | platform |
| `CORS_ORIGINS` | **Update at launch:** add `https://<app>.emergent.host`, `https://aaharnest.com`, `https://www.aaharnest.com` and `https://admin.aaharnest.com` (also used to validate OAuth redirect origins) |
| `APP_URL`, `ADMIN_APP_URL` | Set to the production site and Studio URLs |
| `STUDIO_SECRET_KEY` | Set. It also encrypts OAuth tokens — **never change it** after connecting Google |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Set |
| `EMERGENT_LLM_KEY`, `SEO_AI_MODEL` | Set (AI drafts) |
| `EMERGENT_EMAIL_KEY`, `EMAIL_FROM_NAME` | Set (OTP and order email) |
| `WEBHOOK_CRON_SECRET` | Set (scheduled jobs) |
| `TRUSTED_PROXY_HOPS` | Optional, default 2 (CDN + load balancer) |
| `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` | **You add** |
| `GOOGLE_SERVICE_ACCOUNT_JSON` | Optional alternative to OAuth |
| `PERPLEXITY_API_KEY`, `PERPLEXITY_MODEL` | Optional, paid |
| `SEO_ALERT_EMAILS` | Optional |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | When online payments are built |
| `REFUND_DUAL_APPROVAL_THRESHOLD`, `STUDIO_IDLE_MINUTES`, `STUDIO_ABSOLUTE_HOURS` | Set |

## 6. Deployment instructions
1. In Emergent, click **Deploy**. The first deploy has a one-time charge. Add secrets through the deployment environment, not in chat.
2. After it is live: link the custom domain (`aaharnest.com`, `www`) in Emergent and add the DNS records your registrar shows. SSL is issued automatically.
3. Update `CORS_ORIGINS`, `APP_URL` and `ADMIN_APP_URL`, then redeploy.
4. Studio → Search & AI Growth Studio → Integrations & Settings → set **Live website URL** to `https://www.aaharnest.com` (or your chosen canonical host). This drives the sitemap, robots.txt, canonical tags and feed links.
5. Scheduled jobs in `.emergent/crons.yml` start with the deployment:
   - daily SEO monitor at 06:30 IST
   - catalogue sync every 30 minutes
   - weekly Perplexity check, which is skipped when no key is set

## 7. Production launch checklist
- [ ] Delete the QA staff accounts: `db.staff.deleteMany({email: /@qa\.aaharnest\.com$/})`. The owner enrols an authenticator app on first Studio sign-in.
- [ ] Cancel test order **AN261104249464** (COD, ₹193) in Studio Orders.
- [ ] Enter the real FSSAI licence (14 digits) and ISO certificate numbers, upload the official logos, and set validity dates.
- [ ] Replace the product `fssai_number` / manufacturer "to be updated" text with the real packer details.
- [ ] Decide on the organic wording in product names and the `origin` text.
- [ ] Review and approve the Odia translation drafts (20), the guide drafts (5 flagged plus 1 approved draft), and publish what you approve.
- [ ] Set the Live website URL, connect Google (GOOGLE_SETUP.md), submit the sitemap, and add the Merchant feed.
- [ ] Mark GA4 `purchase` as a key event and check the consent banner.
- [ ] Verify the sender domain for transactional email (Emergent managed email).
- [ ] Put the real business details, GSTIN and grievance officer into the legal pages and invoices.
- [ ] Place one real COD order end to end on the production domain.

## 8. Database backup and recovery
- **Production (Emergent managed MongoDB):** ask Emergent support about automated snapshot frequency and point-in-time restore for your plan.
- **Manual backup** from any machine with access to `MONGO_URL`:
  `mongodump --uri "$MONGO_URL" --db "$DB_NAME" --gzip --archive=aaharnest-$(date +%F).gz`
- **Restore:**
  `mongorestore --uri "$MONGO_URL" --gzip --archive=aaharnest-YYYY-MM-DD.gz --nsInclude "$DB_NAME.*" --drop`
  `--drop` replaces the existing collections, so restore into a staging database first to check.
- **Most important collections:** products, categories, orders, users, addresses, refunds, staff, app_config (encrypted OAuth token, trust marks, SEO configuration), articles, recipes and audit logs.
- **Uploaded files** (logos and product images) are in Emergent Object Storage, not in MongoDB.
- Keep `STUDIO_SECRET_KEY` with the backups. Without it, the encrypted Google token and staff MFA secrets cannot be decrypted.

## 9. Paid services and usage-based APIs
| Service | Cost |
|---|---|
| Emergent Universal Key (AI drafts with Claude Sonnet 5.5) | Usage-based; top up in Profile → Universal Key |
| Perplexity API (optional AI-visibility checks) | Usage-based, your own key |
| Google Ads | Ad spend |
| Razorpay | Per-transaction fees, when built |
| Emergent hosting and deployment | Plan-based |
| Search Console, GA4, GTM, Merchant Center (free listings) | Free |

## 10. Waiting on external approval
- Google Search Console domain verification
- Merchant Center website claim and product review
- AdSense site approval
- Razorpay KYC and account activation
- FSSAI and ISO certificates from your suppliers or certifiers
- OAuth consent-screen publishing (move it to *In production*; otherwise refresh tokens expire after 7 days)

## 11. Remaining manual work
Everything in sections 3, 7 and 10. No ranking or AI-recommendation outcome is guaranteed. The Studio measures real search and AI-visibility data once it is connected.
