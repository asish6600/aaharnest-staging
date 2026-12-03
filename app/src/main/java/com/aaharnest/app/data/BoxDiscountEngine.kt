package com.aaharnest.app.data

import kotlin.math.roundToInt

/**
 * Pure domain engine enforcing AaharNest's Build Your Own Box discount rules:
 * - Strictly eligible categories: Millets, Dals, Flours, and Spices.
 * - Discount tier is determined strictly by the count of DISTINCT eligible products:
 *   0–2 distinct items -> 0%
 *   3–4 distinct items -> 5%
 *   5+  distinct items -> 10%
 * - Multiple quantities of the same product SKU count as 1 distinct product.
 * - Discount applies strictly to the eligible product subtotal (excluding oils, combos, and delivery fees).
 */
object BoxDiscountEngine {

    val eligibleCategorySlugs: Set<String> = setOf(
        "organic-millets-grains",
        "organic-pulses-dals",
        "organic-flours",
        "organic-spices"
    )

    fun isEligibleCategory(categorySlug: String): Boolean = categorySlug in eligibleCategorySlugs

    fun isEligibleProduct(product: Product): Boolean =
        !product.isCombo && isEligibleCategory(product.category)

    fun calculateForCart(cart: List<CartItem>): BoxDiscountSummary {
        val eligibleItems = cart.filter { item ->
            val resolvedCategory = item.categorySlug.ifBlank {
                CatalogData.productBySlug(item.productSlug)?.category.orEmpty()
            }
            val isComboItem = item.variantSlug.startsWith("custom-box-") || resolvedCategory == "combos"
            !isComboItem && isEligibleCategory(resolvedCategory)
        }
        val distinctCount = eligibleItems.map { it.productSlug }.distinct().size
        val eligibleSubtotal = eligibleItems.sumOf { it.unitPrice * it.quantity }
        return buildSummary(distinctCount, eligibleSubtotal)
    }

    fun calculateForSelection(selectedProducts: Map<Product, Int>): BoxDiscountSummary {
        val eligibleEntries = selectedProducts.filter { (product, qty) ->
            qty > 0 && isEligibleProduct(product)
        }
        val distinctCount = eligibleEntries.keys.map { it.slug }.distinct().size
        val eligibleSubtotal = eligibleEntries.entries.sumOf { (p, qty) -> p.effectivePrice * qty }
        return buildSummary(distinctCount, eligibleSubtotal)
    }

    private fun buildSummary(distinctCount: Int, eligibleSubtotal: Int): BoxDiscountSummary {
        val discountPct = when {
            distinctCount >= 5 -> 10
            distinctCount >= 3 -> 5
            else -> 0
        }
        val discountAmount = if (discountPct > 0 && eligibleSubtotal > 0) {
            ((eligibleSubtotal * discountPct) / 100.0).roundToInt()
        } else {
            0
        }
        val (nextRemaining, nextPct) = when {
            distinctCount < 3 -> (3 - distinctCount) to 5
            distinctCount < 5 -> (5 - distinctCount) to 10
            else -> 0 to null
        }
        return BoxDiscountSummary(
            distinctEligibleCount = distinctCount,
            discountPct = discountPct,
            eligibleSubtotal = eligibleSubtotal,
            discountAmount = discountAmount,
            nextTierRemaining = nextRemaining,
            nextTierPct = nextPct
        )
    }
}
