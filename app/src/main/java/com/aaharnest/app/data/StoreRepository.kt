package com.aaharnest.app.data

import android.content.Context
import com.aaharnest.app.BuildConfig
import com.aaharnest.app.data.remote.AaharNestApiClient
import com.aaharnest.app.data.remote.AaharNestApiService
import com.aaharnest.app.data.remote.ApiAuthCheckResponse
import com.aaharnest.app.data.remote.ApiChatGetResponse
import com.aaharnest.app.data.remote.ApiChatMessageRequest
import com.aaharnest.app.data.remote.ApiChatMessageResponse
import com.aaharnest.app.data.remote.ApiChatStartRequest
import com.aaharnest.app.data.remote.ApiChatStartResponse
import com.aaharnest.app.data.remote.ApiDeviceTokenDeleteRequest
import com.aaharnest.app.data.remote.ApiDeviceTokenRequest
import com.aaharnest.app.data.remote.ApiEmailRequest
import com.aaharnest.app.data.remote.ApiFarmerDto
import com.aaharnest.app.data.remote.ApiLoginRequest
import com.aaharnest.app.data.remote.ApiOtpVerifyRequest
import com.aaharnest.app.data.remote.ApiPasswordResetRequest
import com.aaharnest.app.data.remote.ApiTicketLookupResponse
import com.aaharnest.app.data.remote.ApiUserDto
import com.aaharnest.app.localization.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

class StoreRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val apiClient = AaharNestApiClient.getInstance(appContext)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<PersistedStoreState> = _state.asStateFlow()

    private fun loadState(): PersistedStoreState {
        val raw = prefs.getString(KEY_STATE, null) ?: return PersistedStoreState()
        return runCatching { json.decodeFromString<PersistedStoreState>(raw) }
            .getOrDefault(PersistedStoreState())
    }

    private fun mutate(transform: (PersistedStoreState) -> PersistedStoreState) {
        _state.update { current ->
            val updated = transform(current)
            persist(updated)
            updated
        }
    }

    private fun persist(state: PersistedStoreState) {
        runCatching {
            prefs.edit().putString(KEY_STATE, json.encodeToString(state)).apply()
        }
    }

    fun recordRecentlyViewed(slug: String) {
        mutate { s ->
            val next = listOf(slug) + s.recentlyViewedSlugs.filterNot { it == slug }
            s.copy(recentlyViewedSlugs = next.take(10))
        }
    }

    fun addToCart(product: Product, variant: PackVariant? = null, quantity: Int = 1) {
        val vSlug = variant?.slug ?: product.slug
        val pack = variant?.packSize ?: product.packSize
        val unitPrice = variant?.price ?: product.effectivePrice
        val itemMrp = variant?.mrp ?: product.mrp
        mutate { s ->
            val existing = s.cart.find { it.variantSlug == vSlug }
            val updatedCart = if (existing != null) {
                s.cart.map {
                    if (it.variantSlug == vSlug) it.copy(quantity = it.quantity + quantity) else it
                }
            } else {
                s.cart + CartItem(
                    variantSlug = vSlug,
                    productSlug = product.slug,
                    name = product.name,
                    packSize = pack,
                    unitPrice = unitPrice,
                    quantity = quantity,
                    imageUri = product.imageUri,
                    categorySlug = product.category,
                    mrp = itemMrp
                )
            }
            s.copy(cart = updatedCart)
        }
    }

    /**
     * Adds Build Your Own Box eligible items individually to Cart so BoxDiscountEngine
     * tracks distinct eligible SKUs accurately across Cart & Checkout.
     */
    fun addBoxSelectionToCart(selectedProducts: Map<Product, Int>) {
        val valid = selectedProducts.filter { (p, qty) -> qty > 0 && BoxDiscountEngine.isEligibleProduct(p) }
        if (valid.isEmpty()) return
        mutate { s ->
            var cart = s.cart
            valid.forEach { (product, qty) ->
                val vSlug = product.slug
                val existing = cart.find { it.variantSlug == vSlug }
                cart = if (existing != null) {
                    cart.map {
                        if (it.variantSlug == vSlug) it.copy(quantity = it.quantity + qty) else it
                    }
                } else {
                    cart + CartItem(
                        variantSlug = vSlug,
                        productSlug = product.slug,
                        name = product.name,
                        packSize = product.packSize,
                        unitPrice = product.effectivePrice,
                        quantity = qty,
                        imageUri = product.imageUri,
                        categorySlug = product.category,
                        mrp = product.mrp
                    )
                }
            }
            s.copy(cart = cart)
        }
    }

    fun addCustomComboToCart(items: List<Product>, @Suppress("UNUSED_PARAMETER") discountPct: Int) {
        addBoxSelectionToCart(items.associateWith { 1 })
    }

    fun updateCartQuantity(variantSlug: String, newQty: Int) {
        mutate { s ->
            val next = if (newQty <= 0) {
                s.cart.filterNot { it.variantSlug == variantSlug }
            } else {
                s.cart.map { if (it.variantSlug == variantSlug) it.copy(quantity = newQty) else it }
            }
            s.copy(cart = next)
        }
    }

    fun decrementProductInCart(productSlug: String) {
        mutate { s ->
            val target = s.cart.firstOrNull { it.productSlug == productSlug } ?: return@mutate s
            val next = if (target.quantity <= 1) {
                s.cart.filterNot { it.variantSlug == target.variantSlug }
            } else {
                s.cart.map {
                    if (it.variantSlug == target.variantSlug) it.copy(quantity = it.quantity - 1) else it
                }
            }
            s.copy(cart = next)
        }
    }

    fun removeFromCart(variantSlug: String) {
        mutate { s ->
            s.copy(cart = s.cart.filterNot { it.variantSlug == variantSlug })
        }
    }

    fun toggleWishlist(slug: String): Boolean {
        var added = false
        mutate { s ->
            val exists = slug in s.wishlistSlugs
            added = !exists
            val next = if (exists) s.wishlistSlugs - slug else listOf(slug) + s.wishlistSlugs
            s.copy(wishlistSlugs = next)
        }
        return added
    }

    fun toggleSavedRecipe(slug: String): Boolean {
        var saved = false
        mutate { s ->
            val exists = slug in s.savedRecipeSlugs
            saved = !exists
            val next = if (exists) s.savedRecipeSlugs - slug else listOf(slug) + s.savedRecipeSlugs
            s.copy(savedRecipeSlugs = next)
        }
        return saved
    }

    fun saveAddress(address: Address) {
        mutate { s ->
            val normalized = if (address.isDefault) {
                s.addresses.map { it.copy(isDefault = false) }
            } else {
                s.addresses
            }
            val exists = normalized.any { it.id == address.id }
            val updated = if (exists) {
                normalized.map { if (it.id == address.id) address else it }
            } else {
                listOf(address) + normalized
            }
            s.copy(addresses = updated)
        }
    }

    fun deleteAddress(id: String) {
        mutate { s ->
            if (s.addresses.size <= 1) return@mutate s
            val remaining = s.addresses.filterNot { it.id == id }
            val ensuredDefault = if (remaining.none { it.isDefault }) {
                remaining.mapIndexed { idx, a -> if (idx == 0) a.copy(isDefault = true) else a }
            } else {
                remaining
            }
            s.copy(addresses = ensuredDefault)
        }
    }

    fun setDefaultAddress(id: String) {
        mutate { s ->
            s.copy(addresses = s.addresses.map { it.copy(isDefault = it.id == id) })
        }
    }

    fun updateProfile(profile: UserProfile) {
        mutate { s -> s.copy(profile = profile) }
    }

    fun resolvedBackendBaseUrl(): String =
        _state.value.authSession.backendBaseUrl.ifBlank { BuildConfig.AAHARNEST_API_BASE_URL }

    fun updateBackendBaseUrl(baseUrl: String) {
        mutate { s ->
            s.copy(authSession = s.authSession.copy(backendBaseUrl = baseUrl.trim()))
        }
    }

    private fun friendlyException(err: Throwable): IllegalStateException {
        val msg = when (err) {
            is UnknownHostException, is ConnectException ->
                "Unable to reach AaharNest server. Check your internet connection."
            is SocketTimeoutException ->
                "The AaharNest server is waking up or timed out. Please try again."
            else -> err.message?.takeIf { it.isNotBlank() } ?: "Unable to complete request. Please try again."
        }
        return IllegalStateException(msg)
    }

    private fun applyAuthenticatedUser(baseUrl: String, user: ApiUserDto): AuthSession {
        val verifiedRole = if (user.role.equals("admin", ignoreCase = true)) {
            UserRole.ADMIN
        } else {
            UserRole.CUSTOMER
        }
        val resolvedName = user.displayName.ifBlank { user.name }
        val session = AuthSession(
            isSignedIn = true,
            email = user.email,
            role = verifiedRole,
            backendBaseUrl = baseUrl
        )
        mutate { s ->
            s.copy(
                authSession = session,
                profile = s.profile.copy(
                    displayName = resolvedName.ifBlank { s.profile.displayName },
                    email = user.email.ifBlank { s.profile.email },
                    mobile = user.mobile.ifBlank { s.profile.mobile },
                    city = user.city.ifBlank { s.profile.city }
                )
            )
        }
        return session
    }

    private fun clearLocalSession(clearCookies: Boolean) {
        if (clearCookies) {
            apiClient.cookieStore.clearAll()
        }
        mutate { s ->
            s.copy(
                authSession = s.authSession.copy(
                    isSignedIn = false,
                    email = "",
                    role = UserRole.CUSTOMER
                ),
                profile = UserProfile()
            )
        }
    }

    private suspend fun fetchValidatedCurrentUser(
        service: AaharNestApiService,
        baseUrl: String,
        fallbackUser: ApiUserDto? = null
    ): AuthSession {
        val meResponse = service.me()
        if (meResponse.code() == 401) {
            clearLocalSession(clearCookies = true)
            throw IllegalStateException("Your session could not be verified. Please sign in again.")
        }
        val verifiedUser = if (meResponse.isSuccessful) {
            meResponse.body()?.user
        } else {
            null
        } ?: fallbackUser

        if (verifiedUser == null || verifiedUser.email.isBlank()) {
            clearLocalSession(clearCookies = true)
            throw IllegalStateException("Unable to load your account profile from the server.")
        }
        return applyAuthenticatedUser(baseUrl, verifiedUser)
    }

    /**
     * Restores the persisted Keystore-encrypted session cookie and validates it via GET /api/auth/me.
     * Clears stale local auth data if the backend returns 401.
     */
    suspend fun restoreSession(): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl) ?: run {
            clearLocalSession(clearCookies = false)
            return@withContext false
        }
        return@withContext try {
            val response = service.me()
            val user = response.body()?.user
            if (response.isSuccessful && user != null && user.email.isNotBlank()) {
                applyAuthenticatedUser(baseUrl, user)
                true
            } else if (response.code() == 401) {
                clearLocalSession(clearCookies = true)
                false
            } else {
                // Backend temporarily sleeping/unavailable (e.g. 502/503): keep cookies intact, stay unauthenticated until verified.
                mutate { s -> s.copy(authSession = s.authSession.copy(isSignedIn = false)) }
                false
            }
        } catch (_: Throwable) {
            mutate { s -> s.copy(authSession = s.authSession.copy(isSignedIn = false)) }
            false
        }
    }

    suspend fun verifyBackendHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val targetUrl = baseUrl.trim().ifBlank { resolvedBackendBaseUrl() }
        val service = apiClient.create(targetUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid HTTPS backend URL."))
        runCatching {
            val response = service.health()
            if (response.isSuccessful) {
                val envLabel = response.body()?.env?.takeIf { it.isNotBlank() } ?: "live"
                "Connected to AaharNest API (${response.body()?.status ?: "ok"} · $envLabel)"
            } else {
                throw IllegalStateException(
                    AaharNestApiClient.parseErrorMessage(
                        response.errorBody()?.string(),
                        response.code(),
                        "Backend returned HTTP ${response.code()}"
                    )
                )
            }
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun checkEmail(email: String): Result<ApiAuthCheckResponse> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.checkEmail(ApiEmailRequest(email.trim()))
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to check email."
                )
                throw IllegalStateException(errMsg)
            }
            body
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun requestOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.requestOtp(ApiEmailRequest(email.trim()))
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to send verification code."
                )
                throw IllegalStateException(errMsg)
            }
            response.body()?.message?.ifBlank { null }
                ?: "6-digit verification code sent to ${email.trim()}"
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun verifyOtp(email: String, code: String, name: String?): Result<AuthSession> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
            val response = service.verifyOtp(ApiOtpVerifyRequest(email.trim(), code.trim(), cleanName))
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Code verification failed."
                )
                throw IllegalStateException(errMsg)
            }
            fetchValidatedCurrentUser(service, baseUrl, response.body()?.user)
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun signInWithPassword(email: String, password: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.login(ApiLoginRequest(email.trim(), password))
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Invalid email or password."
                )
                throw IllegalStateException(errMsg)
            }
            fetchValidatedCurrentUser(service, baseUrl, response.body()?.user)
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun forgotPassword(email: String): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.forgotPassword(ApiEmailRequest(email.trim()))
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to request password reset code."
                )
                throw IllegalStateException(errMsg)
            }
            response.body()?.message?.ifBlank { null }
                ?: "If an account exists, a reset code was emailed to ${email.trim()}."
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.resetPassword(
                ApiPasswordResetRequest(email.trim(), code.trim(), newPassword)
            )
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to reset password."
                )
                throw IllegalStateException(errMsg)
            }
            response.body()?.message?.ifBlank { null }
                ?: "Password updated. Please sign in."
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun signOut(allDevices: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
        var backendError: String? = null
        try {
            if (service != null) {
                val response = if (allDevices) service.logoutAll() else service.logout()
                if (!response.isSuccessful && response.code() != 401) {
                    backendError = AaharNestApiClient.parseErrorMessage(
                        response.errorBody()?.string(),
                        response.code(),
                        "Signed out locally."
                    )
                }
            }
        } catch (_: Throwable) {
            backendError = "Signed out locally (server unreachable)."
        } finally {
            clearLocalSession(clearCookies = true)
        }
        if (backendError != null) {
            Result.success(backendError)
        } else {
            Result.success(if (allDevices) "Signed out of all devices." else "Signed out.")
        }
    }

    fun addReview(productSlug: String, authorName: String, rating: Int, comment: String) {
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
        val review = ProductReview(
            id = UUID.randomUUID().toString(),
            productSlug = productSlug,
            authorName = authorName.ifBlank { "AaharNest Customer" },
            rating = rating.coerceIn(1, 5),
            comment = comment.trim(),
            createdAt = dateStr
        )
        mutate { s -> s.copy(reviews = listOf(review) + s.reviews) }
    }

    fun placeOrder(
        address: Address,
        paymentMethod: PaymentMethod,
        redeemCoins: Boolean,
        paymentReference: String = ""
    ): Order? {
        val current = _state.value
        if (current.cart.isEmpty()) return null

        val subtotal = current.cart.sumOf { it.unitPrice * it.quantity }
        val boxSummary = BoxDiscountEngine.calculateForCart(current.cart)
        val boxDiscount = boxSummary.discountAmount
        val netSubtotal = (subtotal - boxDiscount).coerceAtLeast(0)
        val shipping = if (netSubtotal >= CatalogData.FREE_SHIPPING_THRESHOLD) 0 else CatalogData.STANDARD_SHIPPING_FEE
        val maxRedeem = minOf(current.coinsBalance, netSubtotal / 5)
        val coinsUsed = if (redeemCoins) maxRedeem else 0
        val grandTotal = (netSubtotal + shipping - coinsUsed).coerceAtLeast(0)
        val coinsEarned = max(5, grandTotal / 25)
        val nowStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        val ordNum = "AN-${(100000..999999).random()}"

        val order = Order(
            orderNumber = ordNum,
            createdAtIso = nowStr,
            status = OrderStatus.PLACED.label,
            items = current.cart,
            subtotal = subtotal,
            boxDiscount = boxDiscount,
            shipping = shipping,
            coinsDiscount = coinsUsed,
            total = grandTotal,
            coinsEarned = coinsEarned,
            paymentMethod = paymentMethod,
            paymentReference = paymentReference,
            deliveryAddress = address
        )

        mutate { s ->
            val historyEntries = mutableListOf<CoinEntry>()
            historyEntries.add(
                CoinEntry(
                    id = "earn_$ordNum",
                    title = "Earned on Order #$ordNum",
                    dateLabel = nowStr,
                    delta = coinsEarned
                )
            )
            if (coinsUsed > 0) {
                historyEntries.add(
                    CoinEntry(
                        id = "redeem_$ordNum",
                        title = "Redeemed on Order #$ordNum",
                        dateLabel = nowStr,
                        delta = -coinsUsed
                    )
                )
            }
            s.copy(
                cart = emptyList(),
                orders = listOf(order) + s.orders,
                coinsBalance = (s.coinsBalance - coinsUsed + coinsEarned).coerceAtLeast(0),
                coinHistory = historyEntries + s.coinHistory
            )
        }
        return order
    }

    /**
     * Enforces strict cancellation policy: only orders in Placed or Packed status may be cancelled.
     */
    fun cancelOrder(orderNumber: String): Result<Order> {
        val target = _state.value.orders.find { it.orderNumber == orderNumber }
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        val currentStatus = target.resolvedStatus
        if (!currentStatus.canCancel) {
            return Result.failure(
                IllegalStateException("Orders in ${currentStatus.label} status can no longer be cancelled.")
            )
        }
        val cancelledAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        val updatedOrder = target.copy(
            status = OrderStatus.CANCELLED.label,
            cancelledAt = cancelledAt
        )
        mutate { s ->
            s.copy(
                orders = s.orders.map { if (it.orderNumber == orderNumber) updatedOrder else it }
            )
        }
        return Result.success(updatedOrder)
    }

    fun setLanguage(code: String, markSelectedOnLaunch: Boolean = true) {
        val normalized = AppLanguage.normalizeCode(code)
        mutate { s ->
            s.copy(
                languageCode = normalized,
                languageSelectedOnLaunch = s.languageSelectedOnLaunch || markSelectedOnLaunch
            )
        }
    }

    fun markLanguageOnboardingDone() {
        mutate { s -> s.copy(languageSelectedOnLaunch = true) }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        mutate { s -> s.copy(notificationPreferences = preferences) }
    }

    fun updateFcmToken(token: String) {
        val cleaned = token.trim()
        mutate { s ->
            s.copy(
                fcmToken = cleaned,
                fcmTokenRegistered = if (cleaned == s.fcmToken) s.fcmTokenRegistered else false
            )
        }
    }

    fun clearFcmTokenLocal() {
        mutate { s -> s.copy(fcmToken = "", fcmTokenRegistered = false) }
    }

    fun guestDeviceId(): String {
        val existing = prefs.getString(KEY_GUEST_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_GUEST_DEVICE_ID, created).apply()
        return created
    }

    suspend fun syncFcmTokenWithBackend(token: String? = null): Result<Boolean> = withContext(Dispatchers.IO) {
        val current = _state.value
        val activeToken = (token ?: current.fcmToken).trim()
        if (activeToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No FCM device token available yet."))
        }
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        val notif = current.notificationPreferences
        runCatching {
            val response = if (!notif.masterEnabled) {
                service.unregisterDeviceToken(ApiDeviceTokenDeleteRequest(token = activeToken))
            } else {
                service.registerDeviceToken(
                    ApiDeviceTokenRequest(
                        token = activeToken,
                        platform = "android",
                        language = current.languageCode,
                        allowOffers = notif.offersEnabled,
                        allowOrders = notif.ordersEnabled,
                        allowNewProducts = notif.newProductsEnabled,
                        guestId = guestDeviceId()
                    )
                )
            }
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to update push notification registration."
                )
                throw IllegalStateException(errMsg)
            }
            mutate { s -> s.copy(fcmToken = activeToken, fcmTokenRegistered = notif.masterEnabled) }
            notif.masterEnabled
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun startSupportChat(
        name: String,
        email: String,
        phone: String,
        lang: String,
        consent: Boolean = true
    ): Result<ApiChatStartResponse> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.startSupportChat(
                ApiChatStartRequest(
                    name = name.trim(),
                    email = email.trim().lowercase(Locale.ROOT),
                    phone = phone.trim(),
                    lang = AppLanguage.normalizeCode(lang),
                    consent = consent
                )
            )
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to start support chat."
                )
                throw IllegalStateException(errMsg)
            }
            response.body() ?: throw IllegalStateException("Empty chat session response.")
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun getSupportChat(chatId: String): Result<ApiChatGetResponse> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.getSupportChat(chatId)
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to restore support chat."
                )
                throw IllegalStateException(errMsg)
            }
            response.body() ?: throw IllegalStateException("Chat transcript unavailable.")
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun sendSupportChatMessage(
        chatId: String,
        text: String,
        lang: String
    ): Result<ApiChatMessageResponse> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.sendSupportChatMessage(
                chatId = chatId,
                body = ApiChatMessageRequest(
                    text = text.trim(),
                    lang = AppLanguage.normalizeCode(lang)
                )
            )
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to deliver your message to Nesti."
                )
                throw IllegalStateException(errMsg)
            }
            response.body() ?: throw IllegalStateException("Empty reply from Nesti.")
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun lookupSupportTicket(
        ticketNumber: String,
        chatId: String
    ): Result<ApiTicketLookupResponse> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.lookupSupportTicket(ticketNumber.trim(), chatId)
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Ticket not found for this chat."
                )
                throw IllegalStateException(errMsg)
            }
            response.body() ?: throw IllegalStateException("Empty ticket status response.")
        }.recoverCatching { throw friendlyException(it) }
    }

    suspend fun fetchFarmers(): Result<List<ApiFarmerDto>> = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBackendBaseUrl()
        val service = apiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalStateException("Backend server URL is invalid."))
        runCatching {
            val response = service.listFarmers()
            if (!response.isSuccessful) {
                val errMsg = AaharNestApiClient.parseErrorMessage(
                    response.errorBody()?.string(),
                    response.code(),
                    "Unable to load verified farmer profiles."
                )
                throw IllegalStateException(errMsg)
            }
            response.body()?.farmers ?: emptyList()
        }.recoverCatching { throw friendlyException(it) }
    }

    companion object {
        private const val PREFS_NAME = "aaharnest_store_prefs"
        private const val KEY_STATE = "persisted_store_state_v1"
        private const val KEY_GUEST_DEVICE_ID = "aaharnest_guest_device_id_v1"
    }
}
