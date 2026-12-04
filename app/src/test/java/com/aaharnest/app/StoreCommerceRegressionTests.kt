package com.aaharnest.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aaharnest.app.data.Address
import com.aaharnest.app.data.BoxDiscountEngine
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.OrderStatus
import com.aaharnest.app.data.PaymentMethod
import com.aaharnest.app.data.StoreRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StoreCommerceRegressionTests {

    @Test
    fun cartWishlistCheckoutAndCancellationRulesRemainIntact() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoreRepository(context)

        val nonCombos = CatalogData.allProducts.filter { BoxDiscountEngine.isEligibleProduct(it) }.take(5)
        assertEquals(5, nonCombos.size)

        nonCombos.forEach { repo.addToCart(it, quantity = 1) }
        val discount = BoxDiscountEngine.calculateForCart(repo.state.value.cart)
        assertEquals(10, discount.discountPct)
        assertTrue(discount.discountAmount > 0)

        val target = nonCombos.first()
        val addedWish = repo.toggleWishlist(target.slug)
        assertTrue(addedWish)
        assertTrue(target.slug in repo.state.value.wishlistSlugs)

        val address = Address(
            id = "test_addr",
            label = "Home",
            recipientName = "Test Customer",
            phone = "9861012345",
            line1 = "123 Market Rd",
            city = "Cuttack",
            state = "Odisha",
            pincode = "753001",
            isDefault = true
        )
        val order = repo.placeOrder(address, PaymentMethod.COD, redeemCoins = false)
        assertNotNull(order)
        assertEquals(OrderStatus.PLACED, order!!.resolvedStatus)
        assertTrue(repo.state.value.cart.isEmpty())

        val cancelResult = repo.cancelOrder(order.orderNumber)
        assertTrue(cancelResult.isSuccess)
        assertEquals(OrderStatus.CANCELLED, cancelResult.getOrNull()?.resolvedStatus)

        assertFalse(repo.toggleWishlist(target.slug))
    }
}
