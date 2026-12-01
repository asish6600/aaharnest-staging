# AaharNest — Google account setup guide

Do every step yourself in your own Google accounts. Do **not** paste passwords or secret keys into chat. Server secrets are added through the
Emergent secrets card / deployment environment. Studio fields (property IDs, container IDs) are typed into
**Admin Studio → Search & AI Growth Studio → Integrations & Settings**.

Replace `https://YOUR-DOMAIN` below with the production domain, e.g. `https://aaharnest.com`.
First set **Live website URL** in *Integrations & Settings → Live domain* to the same value — the sitemap, robots.txt Sitemap line,
canonical tags and Merchant feed links use it.

---

## 0. One-time: Google Cloud OAuth client (powers Search Console, GA4 reporting and Merchant Center)

| Item | Value |
|---|---|
| Google account | A company Google account that will own/administer Search Console, GA4 and Merchant Center (avoid a personal account) |
| Console | https://console.cloud.google.com → create project "AaharNest Studio" |
| APIs to enable (APIs & Services → Library) | **Google Search Console API**, **Google Analytics Data API**, **Merchant API** |
| OAuth consent screen | User type *External* (or *Internal* if Google Workspace). App name "AaharNest Studio", support email, your domain under Authorised domains. Scopes: `openid`, `email`, `.../auth/webmasters`, `.../auth/analytics.readonly`, `.../auth/content`. While in *Testing* mode, add the connecting account as a Test user (refresh tokens of apps in Testing expire after 7 days → publish the app to *In production* once working). |
| Credentials | Create **OAuth client ID → Web application** |
| Authorised redirect URIs | `https://YOUR-DOMAIN/api/studio/seo/google/oauth/callback` (plus the admin domain if the Studio runs on a separate host, e.g. `https://admin.aaharnest.com/api/studio/seo/google/oauth/callback`). The exact list the server accepts is shown in the Studio *Company Google account (OAuth)* panel. The origin must also be listed in `CORS_ORIGINS`. |
| Server secrets | `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` |
| Studio steps | Log in as **Super Admin** → Integrations & Settings → *Connect Google account* → choose the company account → allow all requested permissions. Panel turns *Connected* and shows the Google e-mail. |
| Test | Panel shows Connected; then use each service's *Test* button below. Tokens are stored encrypted on the server (Fernet, `STUDIO_SECRET_KEY`); *Disconnect & revoke* removes them. |

Alternative (advanced): a service account JSON in `GOOGLE_SERVICE_ACCOUNT_JSON`, added as a user in each Google product. OAuth is simpler and preferred.

---

## 1. Google Search Console

| Item | Value |
|---|---|
| Account permission | **Owner** of the property (needed to verify) — the OAuth-connected account needs at least *Full* user |
| Create property | https://search.google.com/search-console → *Domain* property `aaharnest.com` (DNS TXT record at your registrar) **or** *URL-prefix* `https://aaharnest.com/` |
| HTML-tag verification (URL-prefix only) | Copy the `content` value of the meta tag → Studio *Search Console → verification code* → Save. The tag is then served on every page. Click *Verify* in Search Console. |
| API | Google Search Console API (step 0) |
| Studio | Integrations & Settings → **Search Console property**: `sc-domain:aaharnest.com` or `https://aaharnest.com/` → Save → *Test connection* |
| Sitemap | In Search Console → Sitemaps → submit `https://YOUR-DOMAIN/api/sitemap.xml` (Studio *Sitemap & Indexing* has a *Submit via API* button once connected) |
| Test | Search Console tab shows real queries/clicks (data appears 2–3 days after verification). Performance History fills daily from the 06:30 IST monitor. |

## 2. Google Analytics 4

| Item | Value |
|---|---|
| Account permission | **Editor** on the GA4 property to create streams; OAuth account needs **Viewer** for reports |
| Create | https://analytics.google.com → Admin → Create property "AaharNest" (India, INR, Asia/Kolkata) → Web data stream for `https://YOUR-DOMAIN` |
| Values | **Measurement ID** `G-XXXXXXXXXX` (stream details) and **Property ID** (numeric, Admin → Property details) |
| API | Google Analytics Data API (step 0) |
| Studio | Google Analytics 4 tab → Measurement ID → Save (site tag). Integrations & Settings → **GA4 Property ID** → Save → *Test connection* |
| Key events | In GA4 → Admin → Events, mark `purchase` (and optionally `begin_checkout`, `sign_up`) as key events. The storefront already sends GA4 e-commerce events: view_item, add_to_cart, begin_checkout, purchase. |
| Consent | Tags load only after the visitor accepts analytics cookies (consent banner). |
| Test | GA4 → Reports → Realtime shows your visit; Studio *Performance History → Load last 28 days* returns channel rows. |

## 3. Google Tag Manager (optional — use GTM **or** direct GA4, not both)

| Item | Value |
|---|---|
| Account permission | **Publish** on the container |
| Create | https://tagmanager.google.com → container "AaharNest" (Web) → container ID `GTM-XXXXXXX` |
| Studio | Tag Manager tab → Container ID → Save. When GTM is set, the site pushes page views and e-commerce events to `dataLayer` and does not load gtag directly. |
| In GTM | Add *Google tag* (G-ID) + *GA4 Event* tags triggered by custom events `virtual_page_view`, `view_item`, `add_to_cart`, `begin_checkout`, `purchase` (Ecommerce data from dataLayer). Publish. |
| API / OAuth | None required |
| Test | GTM *Preview* mode connects to the site and shows the events. |

## 4. Google Merchant Center

| Item | Value |
|---|---|
| Account permission | **Admin** on the Merchant Center account; OAuth account needs at least *Standard* access |
| Create | https://merchants.google.com → business info, shipping (India), returns policy (link `/returns`), tax; verify & claim the website (works automatically once Search Console verifies the same domain) |
| Product feed | Products → Feeds/Data sources → *Add product source* → **Scheduled fetch** URL `https://YOUR-DOMAIN/api/merchant/feed.xml`, daily, country India, language English |
| Optional real-time push | Create an **API** data source (Merchant Center → Data sources → Add → *Merchant API*), note its numeric **data source ID** |
| API | Merchant API (step 0) |
| Studio | Integrations & Settings → **Merchant Center ID** (numeric, top-right of Merchant Center) → Save → *Test*. Optional: **Merchant API data source ID** + tick *Push product changes in real time*. |
| Test | Studio *Performance History → Merchant Center diagnostics → Load* shows product counts and item issues; *Catalogue Sync* log shows `pushed` after a product edit (if push is enabled). |
| Note | Product badges claiming FSSAI/ISO must be real before listing; Google can disapprove items with misleading claims. |

## 5. Google Ads (when you start advertising)

| Item | Value |
|---|---|
| Account | https://ads.google.com — billing required (paid) |
| Values | Ads → Goals → Conversions → *Purchase* conversion action → tag setup *Use Google tag* → **Conversion ID** `AW-XXXXXXXXX` and **Conversion label** |
| Studio | Integrations & Settings → Ads conversion ID + label → Save. With direct GA4 (no GTM) the storefront loads the Ads tag and fires the purchase conversion once per order on the confirmation page (only after cookie consent). With GTM, add a *Google Ads Conversion Tracking* tag in GTM on the `purchase` event instead. |
| Linking | Link Ads ↔ GA4 (GA4 Admin → Product links) and Ads ↔ Merchant Center (for Shopping/Performance Max). |
| API / OAuth | Not required for conversion tracking. Ads reporting API (needs a developer token) is **not** implemented. |

## 6. Google AdSense (only after approval)

| Item | Value |
|---|---|
| Account | https://adsense.google.com → add site → Google reviews it (days–weeks). Food e-commerce sites are often rejected for "low value content"; ads on a shop can also hurt conversion — decide deliberately. |
| Values | Publisher ID `pub-XXXXXXXXXXXXXXXX` |
| Studio | AdSense tab → Publisher ID → Save (serves `/ads.txt` and the review snippet). Tick *Google has approved this site* only after approval — ad code is not loaded before that. |
| Test | `https://YOUR-DOMAIN/ads.txt` shows `google.com, pub-…, DIRECT, f08c47fec0942fa0`. |

---

## Environment variables (server)

| Name | Purpose | Status |
|---|---|---|
| `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` | Google OAuth web client | **You add** |
| `GOOGLE_SERVICE_ACCOUNT_JSON` | Alternative to OAuth | Optional |
| `PERPLEXITY_API_KEY`, `PERPLEXITY_MODEL` (default `sonar`) | Weekly AI-visibility checks (paid, usage-billed) | Optional |
| `SEO_ALERT_EMAILS` | Comma-separated recipients of critical SEO alerts (default `ADMIN_EMAIL`) | Optional |
| `WEBHOOK_CRON_SECRET` | Authenticates the scheduled jobs | Set (keep secret) |
| `EMERGENT_LLM_KEY`, `SEO_AI_MODEL` | AI drafts (Claude Sonnet 5.5) | Set |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Refund API today; online checkout not built yet | You add when ready |
| `CORS_ORIGINS`, `APP_URL`, `ADMIN_APP_URL` | Allowed origins / site / Studio URLs — set to production domains at deploy | Update at launch |
