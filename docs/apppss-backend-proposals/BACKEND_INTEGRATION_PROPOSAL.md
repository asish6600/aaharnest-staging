# AaharNest Backend Integration Proposals (`asish6600/apppss`)

> **Status:** Proposal Only — `asish6600/apppss` has **not** been modified or deployed without approval.
> The Android app (`asish6600/aaharnest-staging`) already compiles cleanly against all existing backend routes and conditionally activates enhanced capabilities once these backend changes + Firebase credentials are deployed.

---

## 1. Firebase Cloud Messaging (FCM) — Device Registration & Offer Dispatch

### Missing Environment Variables / Credentials
1. **`FIREBASE_CREDENTIALS_JSON`** *(Backend server env var in `apppss`)*:
   - Service account JSON contents (or file path via `FIREBASE_CREDENTIALS_FILE`) from Firebase Console (`Project Settings -> Service Accounts -> Generate new private key`).
   - Add `firebase-admin>=6.6.0` to `backend/requirements.txt`.
2. **`app/google-services.json`** *(Android CI / build artifact in `aaharnest-staging`)*:
   - Download from Firebase Console for Android package name: **`com.aistudio.aaharnest.kxvmpz`**.
   - **Never commit service-account private keys to either repo.** Provide `FIREBASE_CREDENTIALS_JSON` via hosting environment secrets and `google-services.json` locally / via CI secret if needed.

### Proposed MongoDB Collections (`backend/db.py`)
1. `device_tokens`:
   - `token` (unique index)
   - `platform`: `"android"`
   - `user_id` (nullable `str`, set when authenticated via `get_optional_user`)
   - `guest_id` (`str`, supports guest notification opt-in without forcing login)
   - `language`: `"en" | "hi" | "or" | "bn" | "gu" | "ta" | "te"`
   - `allow_offers`: `bool`
   - `allow_orders`: `bool`
   - `allow_new_products`: `bool`
   - `updated_at`: ISO-8601 UTC string
2. `notification_dispatch_log`:
   - `dispatch_key` (unique index, e.g. `"deal:<slug>:<updated_at>"` or `"campaign:<slug>:<start_at>"`) to **prevent duplicate push sends** on retries or double-clicks.
   - `type`, `target_deep_link`, `sent_count`, `failed_count`, `invalid_pruned_count`, `created_at`.

### Proposed Backend Endpoints (`backend/notifications.py`)
1. `POST /api/notifications/device-token` *(CSRF protected, `get_optional_user`)*:
   - Upserts token + preferences (`allow_offers`, `allow_orders`, `allow_new_products`, `language`, `guest_id`, optional `user_id`).
2. `DELETE /api/notifications/device-token` *(CSRF protected)*:
   - Removes token on opt-out or token invalidation.
3. Hook inside **`admin_routes.py`**:
   - Inside `POST /api/admin/deals` and `PUT /api/admin/deals/{slug}` **ONLY AFTER** `db.products.update_one(...)` succeeds and `out.get("deal_visible") == True`:
     ```python
     await dispatch_offer_push(
         dispatch_key=f"deal:{slug}:{out.get('updated_at')}",
         title=f"Today's Deal: {out['name']}",
         body=f"Now Rs.{out['deal_price']} ({out.get('deal_badge', 'Today\'s Deal')})",
         deep_link=f"aaharnest://product/{slug}",
         product_slug=slug,
         offer_id=slug,
     )
     ```
   - Inside **`routes.py`** `POST /api/admin/campaigns` and `PUT /api/admin/campaigns/{slug}` **ONLY AFTER** DB write succeeds and `doc.get("status") == "active"`:
     ```python
     await dispatch_offer_push(
         dispatch_key=f"campaign:{slug}:{doc.get('start_at')}",
         title=doc["campaign_name"],
         body=doc.get("greeting") or "Fresh seasonal offer live on AaharNest.",
         deep_link="aaharnest://deals",
         offer_id=slug,
     )
     ```
   - `dispatch_offer_push(...)` queries `db.device_tokens.find({"allow_offers": True})`, sends data-only/hybrid FCM payload (`type="offer"`, `offer_id`, `deep_link`, `product_slug`, `title`, `body`), prunes tokens returning `UnregisteredError` / `SenderIdMismatchError`, and logs summary to `db.notification_dispatch_log`.

---

## 2. Catalogue-Aware Nesti Enhancement (`backend/support_bot.py` & `support_kb.py`)

Currently, the website Nesti assistant (`POST /api/support/chat/start` and `POST /api/support/chat/{chat_id}/message`) already runs end-to-end on FastAPI with 7-language responses and support ticket creation, and the Android app reuses those exact endpoints today.

To unlock live AI product comparisons, Odisha origin deep-dives, recipe suggestions, and structured product recommendation cards in `AiAssistantScreen.kt`:

1. Inject a compact live catalogue & recipe lookup block into `support_kb.build_system_prompt(...)` from `db.products.find({"status": "PUBLISHED"})` + `db.recipes.find({"status": "PUBLISHED"})` filtered by query keywords (name, `odia_name`, `category`, `origin_region`, `ingredients`, `price`, `stock`).
2. Extend `_ask_llm(...)` JSON output schema cleanly (backward compatible):
   ```json
   {
     "intent": "PRODUCT",
     "reply": "...",
     "summary": "...",
     "recommended_product_slugs": ["organic-ragi-flour"],
     "recommended_recipe_slugs": ["mandia-peetha"]
   }
   ```
3. Server-side validation before responding: look up each slug in MongoDB so **only real, published products and recipes** (with authoritative server `price`, `pack_size`, `in_stock`) are hydrated into `recommended_products` and `recommended_recipes` in `POST /api/support/chat/{chat_id}/message`.
4. Android is already wired to deserialize `recommended_products` and `recommended_recipes` from `ApiChatMessageResponse` and require explicit user confirmation before adding to Cart.
