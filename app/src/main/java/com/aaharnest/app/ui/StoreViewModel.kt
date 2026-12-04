package com.aaharnest.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aaharnest.app.data.Address
import com.aaharnest.app.data.BoxDiscountEngine
import com.aaharnest.app.data.BoxDiscountSummary
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.NotificationPreferences
import com.aaharnest.app.data.Order
import com.aaharnest.app.data.PackVariant
import com.aaharnest.app.data.PaymentMethod
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.StoreRepository
import com.aaharnest.app.data.UserProfile
import com.aaharnest.app.data.remote.ApiAuthCheckResponse
import com.aaharnest.app.data.remote.ApiChatOrderSummaryDto
import com.aaharnest.app.data.remote.ApiChatRecommendedProductDto
import com.aaharnest.app.data.remote.ApiChatRecommendedRecipeDto
import com.aaharnest.app.data.remote.ApiChatTicketDto
import com.aaharnest.app.data.remote.ApiFarmerDto
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.NestiTranslations
import com.aaharnest.app.notifications.AaharNestPushManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NestiChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val at: String = "",
    val ticketNumber: String? = null,
    val orders: List<ApiChatOrderSummaryDto> = emptyList(),
    val recommendedProducts: List<ApiChatRecommendedProductDto> = emptyList(),
    val recommendedRecipes: List<ApiChatRecommendedRecipeDto> = emptyList()
)

data class NestiChatUiState(
    val chatId: String? = null,
    val chatLang: String = AppLanguage.ENGLISH.code,
    val messages: List<NestiChatMessage> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val isStarting: Boolean = false,
    val isSending: Boolean = false,
    val error: String? = null,
    val lastFailedText: String? = null,
    val lastTicket: ApiChatTicketDto? = null
)

data class FarmersUiState(
    val isLoading: Boolean = false,
    val farmers: List<ApiFarmerDto> = emptyList(),
    val loadedFromBackend: Boolean = false,
    val error: String? = null
)

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StoreRepository(application.applicationContext)
    val state: StateFlow<PersistedStoreState> = repository.state

    private val _nestiState = MutableStateFlow(
        NestiChatUiState(chatLang = repository.state.value.languageCode)
    )
    val nestiState: StateFlow<NestiChatUiState> = _nestiState.asStateFlow()

    private val _farmersState = MutableStateFlow(FarmersUiState())
    val farmersState: StateFlow<FarmersUiState> = _farmersState.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    suspend fun restoreSessionOnLaunch(): Boolean = repository.restoreSession()

    fun recordRecentlyViewed(slug: String) {
        repository.recordRecentlyViewed(slug)
    }

    fun addToCart(product: Product, variant: PackVariant? = null, quantity: Int = 1) {
        repository.addToCart(product, variant, quantity)
        val pack = variant?.packSize ?: product.packSize
        emitToast("Added ${product.name} ($pack) to cart")
    }

    fun decrementProductInCart(product: Product) {
        repository.decrementProductInCart(product.slug)
    }

    fun addAllToCart(products: List<Product>) {
        if (products.isEmpty()) return
        products.forEach { repository.addToCart(it, null, 1) }
        emitToast("Moved ${products.size} saved ${if (products.size == 1) "item" else "items"} to cart")
    }

    fun addBoxSelectionToCart(selectedProducts: Map<Product, Int>) {
        val summary = BoxDiscountEngine.calculateForSelection(selectedProducts)
        if (summary.distinctEligibleCount == 0) return
        repository.addBoxSelectionToCart(selectedProducts)
        val msg = if (summary.discountPct > 0) {
            "Added ${summary.distinctEligibleCount} items to cart (${summary.discountPct}% Box Discount applied)"
        } else {
            "Added ${summary.distinctEligibleCount} items to cart"
        }
        emitToast(msg)
    }

    fun addCustomComboToCart(items: List<Product>, discountPct: Int) {
        repository.addCustomComboToCart(items, discountPct)
        emitToast("Added ${items.size} box items to cart")
    }

    fun updateCartQuantity(variantSlug: String, newQty: Int) {
        repository.updateCartQuantity(variantSlug, newQty)
    }

    fun removeFromCart(variantSlug: String) {
        repository.removeFromCart(variantSlug)
        emitToast("Removed item from cart")
    }

    fun toggleWishlist(product: Product) {
        val added = repository.toggleWishlist(product.slug)
        emitToast(if (added) "Saved ${product.name} to wishlist" else "Removed from wishlist")
    }

    fun toggleSavedRecipe(slug: String, title: String) {
        val saved = repository.toggleSavedRecipe(slug)
        emitToast(if (saved) "Bookmarked $title" else "Removed bookmark")
    }

    fun saveAddress(address: Address) {
        repository.saveAddress(address)
        emitToast("Address saved")
    }

    fun deleteAddress(id: String) {
        repository.deleteAddress(id)
        emitToast("Address removed")
    }

    fun setDefaultAddress(id: String) {
        repository.setDefaultAddress(id)
    }

    fun updateProfile(profile: UserProfile) {
        repository.updateProfile(profile)
        emitToast("Profile updated")
    }

    fun updateBackendBaseUrl(baseUrl: String) {
        repository.updateBackendBaseUrl(baseUrl)
        emitToast("Server URL saved")
    }

    fun verifyBackendConnection(baseUrl: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyBackendHealth(baseUrl)
            val message = result.fold(
                onSuccess = { it },
                onFailure = { it.message ?: "Unable to connect to server" }
            )
            onResult(message)
            emitToast(message)
        }
    }

    fun checkEmail(email: String, onResult: (Result<ApiAuthCheckResponse>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.checkEmail(email))
        }
    }

    fun requestOtp(email: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.requestOtp(email)
            result.fold(
                onSuccess = { msg ->
                    emitToast(msg)
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Unable to send verification code"
                    emitToast(msg)
                    onComplete(false, msg)
                }
            )
        }
    }

    fun verifyOtp(email: String, code: String, name: String?, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyOtp(email, code, name)
            result.fold(
                onSuccess = { session ->
                    val msg = "Signed in as ${session.email}"
                    emitToast(msg)
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Code verification failed"
                    emitToast(msg)
                    onComplete(false, msg)
                }
            )
        }
    }

    fun signInWithPassword(email: String, password: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.signInWithPassword(email, password)
            result.fold(
                onSuccess = { session ->
                    val msg = "Welcome back, ${session.email}"
                    emitToast(msg)
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Sign-in failed"
                    emitToast(msg)
                    onComplete(false, msg)
                }
            )
        }
    }

    fun forgotPassword(email: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.forgotPassword(email)
            result.fold(
                onSuccess = { msg ->
                    emitToast(msg)
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Unable to send reset code"
                    emitToast(msg)
                    onComplete(false, msg)
                }
            )
        }
    }

    fun resetPassword(email: String, code: String, newPassword: String, onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.resetPassword(email, code, newPassword)
            result.fold(
                onSuccess = { msg ->
                    emitToast(msg)
                    onComplete(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Unable to reset password"
                    emitToast(msg)
                    onComplete(false, msg)
                }
            )
        }
    }

    fun signOut(allDevices: Boolean = false, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.signOut(allDevices)
            emitToast(result.getOrDefault("Signed out"))
            onComplete()
        }
    }

    fun addReview(productSlug: String, rating: Int, comment: String) {
        val author = state.value.profile.displayName
        repository.addReview(productSlug, author, rating, comment)
        emitToast("Thank you for your review")
    }

    fun placeOrder(
        address: Address,
        paymentMethod: PaymentMethod,
        redeemCoins: Boolean,
        paymentReference: String = ""
    ): Order? {
        val order = repository.placeOrder(address, paymentMethod, redeemCoins, paymentReference)
        if (order != null) {
            emitToast("Order #${order.orderNumber} placed")
        }
        return order
    }

    fun cancelOrder(orderNumber: String) {
        val result = repository.cancelOrder(orderNumber)
        result.fold(
            onSuccess = { emitToast("Order #$orderNumber cancelled") },
            onFailure = { emitToast(it.message ?: "Cannot cancel this order") }
        )
    }

    fun cartBoxDiscount(): BoxDiscountSummary = BoxDiscountEngine.calculateForCart(state.value.cart)

    fun cartCount(): Int = state.value.cart.sumOf { it.quantity }

    fun cartSubtotal(): Int = state.value.cart.sumOf { it.unitPrice * it.quantity }

    fun shippingFee(netSubtotal: Int): Int =
        if (netSubtotal >= CatalogData.FREE_SHIPPING_THRESHOLD || netSubtotal == 0) 0 else CatalogData.STANDARD_SHIPPING_FEE

    fun setLanguage(code: String, markSelectedOnLaunch: Boolean = true) {
        val norm = AppLanguage.normalizeCode(code)
        repository.setLanguage(norm, markSelectedOnLaunch)
        if (_nestiState.value.chatId == null) {
            _nestiState.update { it.copy(chatLang = norm) }
        }
        viewModelScope.launch {
            if (state.value.fcmToken.isNotBlank() && AaharNestPushManager.isFirebaseConfigured(getApplication())) {
                repository.syncFcmTokenWithBackend()
            }
        }
    }

    fun markLanguageOnboardingDone() {
        repository.markLanguageOnboardingDone()
    }

    fun updateNotificationPreferences(updated: NotificationPreferences) {
        repository.updateNotificationPreferences(updated)
        viewModelScope.launch {
            if (state.value.fcmToken.isNotBlank() && AaharNestPushManager.isFirebaseConfigured(getApplication())) {
                repository.syncFcmTokenWithBackend()
            }
        }
    }

    fun refreshAndRegisterFcmToken() {
        AaharNestPushManager.fetchCurrentToken(getApplication()) { token ->
            if (!token.isNullOrBlank()) {
                repository.updateFcmToken(token)
                viewModelScope.launch {
                    repository.syncFcmTokenWithBackend(token)
                }
            }
        }
    }

    fun setNestiLanguage(langCode: String) {
        val norm = AppLanguage.normalizeCode(langCode)
        _nestiState.update {
            it.copy(
                chatLang = norm,
                suggestions = NestiTranslations.suggestionsByLang[norm]
                    ?: NestiTranslations.suggestionsByLang["en"].orEmpty()
            )
        }
    }

    fun startNestiChat(name: String, email: String, phone: String, consent: Boolean) {
        if (!consent) {
            _nestiState.update { it.copy(error = "Please accept consent to start a support chat.") }
            return
        }
        val targetLang = _nestiState.value.chatLang
        _nestiState.update { it.copy(isStarting = true, error = null) }
        viewModelScope.launch {
            val result = repository.startSupportChat(
                name = name,
                email = email,
                phone = phone,
                lang = targetLang,
                consent = consent
            )
            result.fold(
                onSuccess = { started ->
                    val msgs = started.messages.mapIndexed { idx, dto ->
                        NestiChatMessage(
                            id = "start_${idx}_${dto.at}",
                            role = dto.role,
                            text = dto.text,
                            at = dto.at,
                            ticketNumber = dto.ticketNumber,
                            recommendedProducts = dto.recommendedProducts,
                            recommendedRecipes = dto.recommendedRecipes
                        )
                    }
                    _nestiState.update {
                        it.copy(
                            chatId = started.chatId,
                            chatLang = AppLanguage.normalizeCode(started.lang),
                            messages = msgs,
                            suggestions = started.suggestions.ifEmpty {
                                NestiTranslations.suggestionsByLang[started.lang].orEmpty()
                            },
                            isStarting = false,
                            error = null
                        )
                    }
                },
                onFailure = { err ->
                    _nestiState.update {
                        it.copy(
                            isStarting = false,
                            error = err.message ?: "Unable to connect to Nesti assistant."
                        )
                    }
                }
            )
        }
    }

    fun sendNestiMessage(rawText: String) {
        val cleaned = rawText.trim()
        val current = _nestiState.value
        val activeChatId = current.chatId ?: return
        if (cleaned.isEmpty() || current.isSending) return

        val optimisticMsg = NestiChatMessage(
            id = "user_${System.nanoTime()}",
            role = "user",
            text = cleaned
        )
        _nestiState.update {
            it.copy(
                messages = it.messages + optimisticMsg,
                suggestions = emptyList(),
                isSending = true,
                error = null,
                lastFailedText = null
            )
        }

        viewModelScope.launch {
            val result = repository.sendSupportChatMessage(
                chatId = activeChatId,
                text = cleaned,
                lang = current.chatLang
            )
            result.fold(
                onSuccess = { resp ->
                    val botMsg = NestiChatMessage(
                        id = "bot_${System.nanoTime()}",
                        role = "assistant",
                        text = resp.reply,
                        ticketNumber = resp.ticket?.ticketNumber,
                        orders = resp.orders,
                        recommendedProducts = resp.recommendedProducts,
                        recommendedRecipes = resp.recommendedRecipes
                    )
                    _nestiState.update {
                        it.copy(
                            chatLang = AppLanguage.normalizeCode(resp.lang),
                            messages = it.messages + botMsg,
                            isSending = false,
                            error = null,
                            lastFailedText = null,
                            lastTicket = resp.ticket ?: it.lastTicket
                        )
                    }
                },
                onFailure = { err ->
                    _nestiState.update {
                        it.copy(
                            isSending = false,
                            error = err.message ?: "Message delivery failed. Please retry.",
                            lastFailedText = cleaned
                        )
                    }
                }
            )
        }
    }

    fun retryLastNestiMessage() {
        val pending = _nestiState.value.lastFailedText ?: return
        _nestiState.update { it.copy(error = null, lastFailedText = null) }
        sendNestiMessage(pending)
    }

    fun resetNestiChat() {
        val currentLang = state.value.languageCode
        _nestiState.value = NestiChatUiState(chatLang = currentLang)
    }

    fun loadFarmers(forceRefresh: Boolean = false) {
        val current = _farmersState.value
        if (current.isLoading || (current.loadedFromBackend && !forceRefresh)) return
        _farmersState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.fetchFarmers()
            result.fold(
                onSuccess = { list ->
                    _farmersState.value = FarmersUiState(
                        isLoading = false,
                        farmers = list,
                        loadedFromBackend = true,
                        error = null
                    )
                },
                onFailure = { err ->
                    _farmersState.value = FarmersUiState(
                        isLoading = false,
                        farmers = emptyList(),
                        loadedFromBackend = false,
                        error = err.message ?: "Unable to load farmer stories right now."
                    )
                }
            )
        }
    }
}
