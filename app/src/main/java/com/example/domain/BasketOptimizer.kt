package com.example.domain

import com.example.data.local.ShoppingItemEntity
import com.example.data.model.UkSupermarket

data class SupermarketComparisonRow(
    val supermarket: UkSupermarket,
    val totalBasketGbp: Double,
    val deliveryFeeGbp: Double,
    val matchedItemsCount: Int,
    val totalItemsCount: Int,
    val isCompleteComparison: Boolean,
    val estimatedSavingsVsPrimaryGbp: Double,
    val loyaltyNote: String,
    val statusNote: String
)

/**
 * Compares baskets honestly across supported UK supermarkets.
 * Clearly distinguishes complete vs incomplete comparisons and discloses that prices are reference estimates.
 */
object BasketOptimizer {

    fun compareSupermarkets(
        items: List<ShoppingItemEntity>,
        stores: List<UkSupermarket>,
        primaryStore: UkSupermarket,
        includeDeliveryFees: Boolean
    ): List<SupermarketComparisonRow> {
        val toBuy = items.filter { !it.isMarkedOwned && (it.toBuyQty > 0 || it.isCustom) }
        if (toBuy.isEmpty()) return emptyList()

        fun basketFor(store: UkSupermarket): Pair<Double, Int> {
            var total = 0.0
            var matched = 0
            for (item in toBuy) {
                val base = item.userOverridePriceGbp ?: run {
                    val ref = IngredientCalculatorEngine.estimatePackFor(item.name, item.unit, store)
                    ref.basePackPriceGbp
                }
                total += base * item.packCount.coerceAtLeast(1)
                matched++
            }
            return total to matched
        }

        val (primaryBase, _) = basketFor(primaryStore)
        val primaryTotal = primaryBase + if (includeDeliveryFees) (primaryStore.typicalDeliveryFeeGbp ?: 0.0) else 0.0

        return stores.map { store ->
            val (subtotal, matched) = basketFor(store)
            val isDeliveryUnsupported = includeDeliveryFees && store.typicalDeliveryFeeGbp == null
            val fee = if (includeDeliveryFees && !isDeliveryUnsupported) store.typicalDeliveryFeeGbp ?: 0.0 else 0.0
            val grandTotal = subtotal + fee
            val complete = matched == toBuy.size && !isDeliveryUnsupported
            SupermarketComparisonRow(
                supermarket = store,
                totalBasketGbp = grandTotal,
                deliveryFeeGbp = fee,
                matchedItemsCount = matched,
                totalItemsCount = toBuy.size,
                isCompleteComparison = complete,
                estimatedSavingsVsPrimaryGbp = primaryTotal - grandTotal,
                loyaltyNote = store.loyaltyCard?.let { "$it card offers not included (varies by week)" } ?: "No loyalty card scheme",
                statusNote = if (isDeliveryUnsupported) "In-store only — no online delivery" else store.liveIntegrationStatus
            )
        }.sortedWith(
            // Never rank an incomplete basket above complete ones as "cheaper"
            compareByDescending<SupermarketComparisonRow> { it.isCompleteComparison }
                .thenBy { it.totalBasketGbp }
        )
    }
}
