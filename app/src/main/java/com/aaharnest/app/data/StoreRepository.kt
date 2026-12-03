package com.aaharnest.app.data

import android.content.Context
import com.aaharnest.app.data.remote.AaharNestApiClient
import com.aaharnest.app.data.remote.ApiLoginRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

class StoreRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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

    fun updateBackendBaseUrl(baseUrl: String) {
        mutate { s ->
            s.copy(authSession = s.authSession.copy(backendBaseUrl = baseUrl.trim()))
        }
    }

    suspend fun verifyBackendHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val service = AaharNestApiClient.create(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid FastAPI HTTPS base URL."))
        runCatching {
            val response = service.health()
            if (response.isSuccessful) {
                "Connected to AaharNest FastAPI (${response.body()?.status ?: "ok"})"
            } else {
                throw IllegalStateException("Backend returned HTTP ${response.code()}")
            }
        }
    }

    /**
     * Authenticates strictly against the configured FastAPI backend.
     * Admin privileges are granted ONLY when verified by the backend response role.
     */
    suspend fun signInWithBackend(email: String, password: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        val baseUrl = _state.value.authSession.backendBaseUrl
        val service = AaharNestApiClient.create(baseUrl)
            ?: return@withContext Result.failure(
                IllegalStateException("Configure your FastAPI server URL in Account Settings before signing in.")
            )
        runCatching {
            val response = service.login(ApiLoginRequest(email.trim(), password))
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                throw IllegalStateException("Sign-in failed (HTTP ${response.code()}).")
            }
            val verifiedRole = if (body.role.equals("admin", ignoreCase = true)) {
                UserRole.ADMIN
            } else {
                UserRole.CUSTOMER
            }
            val session = AuthSession(
                isSignedIn = true,
                email = body.email,
                role = verifiedRole,
                backendBaseUrl = baseUrl
            )
            mutate { s ->
                s.copy(
                    authSession = session,
                    profile = s.profile.copy(
                        displayName = body.name.ifBlank { s.profile.displayName },
                        email = body.email
                    )
                )
            }
            session
        }
    }

    fun signOut() {
        mutate { s ->
            s.copy(
                authSession = s.authSession.copy(
                    isSignedIn = false,
                    email = "",
                    role = UserRole.CUSTOMER
                )
            )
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

    companion object {
        private const val PREFS_NAME = "aaharnest_store_prefs"
        private const val KEY_STATE = "persisted_store_state_v1"
    }
}
