package com.aaharnest.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aaharnest.app.data.Address
import com.aaharnest.app.data.BoxDiscountEngine
import com.aaharnest.app.data.BoxDiscountSummary
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Order
import com.aaharnest.app.data.PackVariant
import com.aaharnest.app.data.PaymentMethod
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.StoreRepository
import com.aaharnest.app.data.UserProfile
import com.aaharnest.app.data.remote.ApiAuthCheckResponse
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StoreRepository(application.applicationContext)
    val state: StateFlow<PersistedStoreState> = repository.state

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
}
