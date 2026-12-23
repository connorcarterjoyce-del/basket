package com.example.domain

import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.UserSettings
import com.example.data.model.UkSupermarket
import kotlin.math.ceil

data class PackSpec(val packQty: Double, val unit: String, val basePackPriceGbp: Double, val label: String)

data class BasketCalculationSummary(
    val items: List<ShoppingItemEntity>,
    val consumedValueGbp: Double,
    val checkoutCostGbp: Double,
    val savedByInventoryGbp: Double,
    val itemsCoveredByKitchen: Int,
    val unitMismatchCount: Int
)

/**
 * Deterministic ingredient aggregation, inventory subtraction, UK pack size matching,
 * and consumed-value vs actual checkout-cost calculation.
 */
object IngredientCalculatorEngine {

    // Reference UK supermarket pack sizes (base Tesco reference, clearly labelled as estimates)
    private val ukPackCatalog: Map<String, PackSpec> = mapOf(
        "chicken breast" to PackSpec(600.0, "g", 4.25, "600g pack"),
        "beef mince" to PackSpec(500.0, "g", 3.50, "500g pack"),
        "salmon fillets" to PackSpec(2.0, "each", 4.95, "2-fillet pack (240g)"),
        "firm tofu" to PackSpec(280.0, "g", 1.75, "280g block"),
        "halloumi" to PackSpec(225.0, "g", 2.40, "225g block"),
        "feta cheese" to PackSpec(200.0, "g", 1.45, "200g block"),
        "cheddar cheese" to PackSpec(350.0, "g", 3.10, "350g block"),
        "parmesan" to PackSpec(100.0, "g", 2.75, "100g wedge"),
        "butter" to PackSpec(250.0, "g", 1.85, "250g block"),
        "double cream" to PackSpec(300.0, "ml", 1.45, "300ml pot"),
        "semi-skimmed milk" to PackSpec(1136.0, "ml", 1.25, "2 pint bottle"),
        "greek yoghurt" to PackSpec(500.0, "g", 1.65, "500g pot"),
        "eggs" to PackSpec(6.0, "each", 1.95, "6 free-range"),
        "egg" to PackSpec(6.0, "each", 1.95, "6 free-range"),
        "basmati rice" to PackSpec(1000.0, "g", 2.15, "1kg bag"),
        "jasmine rice" to PackSpec(1000.0, "g", 2.30, "1kg bag"),
        "rigatoni pasta" to PackSpec(500.0, "g", 1.20, "500g bag"),
        "spaghetti" to PackSpec(500.0, "g", 0.95, "500g bag"),
        "ramen noodles" to PackSpec(250.0, "g", 1.50, "250g pack"),
        "couscous" to PackSpec(500.0, "g", 1.15, "500g bag"),
        "red lentils" to PackSpec(500.0, "g", 1.35, "500g bag"),
        "porridge oats" to PackSpec(1000.0, "g", 1.45, "1kg bag"),
        "plain flour" to PackSpec(1500.0, "g", 0.95, "1.5kg bag"),
        "cornflour" to PackSpec(250.0, "g", 1.10, "250g tub"),
        "chopped tomatoes" to PackSpec(400.0, "g", 0.55, "400g tin"),
        "coconut milk" to PackSpec(400.0, "ml", 1.00, "400ml tin"),
        "chickpeas" to PackSpec(400.0, "g", 0.65, "400g tin"),
        "kidney beans" to PackSpec(400.0, "g", 0.65, "400g tin"),
        "sun-dried tomatoes" to PackSpec(280.0, "g", 2.10, "280g jar"),
        "green pesto" to PackSpec(190.0, "g", 1.35, "190g jar"),
        "thai green curry paste" to PackSpec(200.0, "g", 1.95, "200g jar"),
        "white miso paste" to PackSpec(200.0, "g", 2.60, "200g tub"),
        "baby spinach" to PackSpec(240.0, "g", 1.35, "240g bag"),
        "tenderstem broccoli" to PackSpec(200.0, "g", 1.75, "200g pack"),
        "pak choi" to PackSpec(2.0, "each", 1.20, "2-pack"),
        "baby new potatoes" to PackSpec(750.0, "g", 1.30, "750g bag"),
        "potatoes" to PackSpec(2000.0, "g", 1.65, "2kg bag"),
        "bell peppers" to PackSpec(3.0, "each", 1.75, "3-pack"),
        "cherry tomatoes" to PackSpec(250.0, "g", 1.10, "250g punnet"),
        "onion" to PackSpec(4.0, "each", 0.95, "4-pack"),
        "red onion" to PackSpec(4.0, "each", 1.05, "4-pack"),
        "garlic cloves" to PackSpec(10.0, "each", 0.75, "1 bulb (~10 cloves)"),
        "carrots" to PackSpec(6.0, "each", 0.65, "500g bag"),
        "celery stalks" to PackSpec(8.0, "each", 0.75, "1 head"),
        "courgette" to PackSpec(2.0, "each", 1.35, "2-pack"),
        "cucumber" to PackSpec(1.0, "each", 0.85, "1 whole"),
        "avocado" to PackSpec(2.0, "each", 1.75, "2-pack"),
        "lemon" to PackSpec(4.0, "each", 1.15, "4-pack"),
        "lime" to PackSpec(4.0, "each", 1.15, "4-pack"),
        "apples" to PackSpec(6.0, "each", 1.85, "6-pack"),
        "spring onions" to PackSpec(6.0, "each", 0.65, "1 bunch"),
        "red chilli" to PackSpec(2.0, "each", 0.65, "pack"),
        "fresh coriander" to PackSpec(30.0, "g", 0.70, "30g bunch"),
        "fresh basil" to PackSpec(30.0, "g", 0.70, "30g bunch"),
        "fresh dill" to PackSpec(20.0, "g", 0.70, "20g bunch"),
        "frozen peas" to PackSpec(900.0, "g", 1.65, "900g bag"),
        "frozen berries" to PackSpec(500.0, "g", 2.40, "500g bag"),
        "sourdough bread" to PackSpec(8.0, "slice", 2.20, "400g loaf"),
        "olive oil" to PackSpec(500.0, "ml", 5.50, "500ml bottle"),
        "sesame oil" to PackSpec(250.0, "ml", 2.40, "250ml bottle"),
        "soy sauce" to PackSpec(150.0, "ml", 1.25, "150ml bottle"),
        "fish sauce" to PackSpec(150.0, "ml", 1.60, "150ml bottle"),
        "honey" to PackSpec(340.0, "g", 2.15, "340g jar"),
        "mustard" to PackSpec(180.0, "g", 1.10, "180g jar"),
        "vegetable stock" to PackSpec(1000.0, "ml", 1.20, "stock cubes/carton"),
        "beef stock" to PackSpec(1000.0, "ml", 1.35, "stock cubes/carton"),
        "tomato puree" to PackSpec(200.0, "g", 0.75, "200g tube"),
        "garam masala" to PackSpec(40.0, "g", 1.20, "40g jar"),
        "smoked paprika" to PackSpec(40.0, "g", 1.20, "40g jar"),
        "ground cumin" to PackSpec(40.0, "g", 1.20, "40g jar"),
        "curry powder" to PackSpec(85.0, "g", 1.35, "85g jar"),
        "dried oregano" to PackSpec(18.0, "g", 1.10, "18g jar")
    )

    fun estimatePackFor(name: String, requiredUnit: String, supermarket: UkSupermarket): PackSpec {
        val key = name.trim().lowercase()
        val base = ukPackCatalog[key]
            ?: ukPackCatalog.entries.firstOrNull { key.contains(it.key) || it.key.contains(key) }?.value
            ?: PackSpec(1.0, UnitConverter.normalizeUnit(requiredUnit), 1.80, "Standard pack")
        val factor = supermarket.priceIndexFactor
        return base.copy(basePackPriceGbp = ((base.basePackPriceGbp * factor) * 100).toInt() / 100.0)
    }

    fun calculateShoppingList(
        entries: List<MealPlanEntryEntity>,
        recipesById: Map<String, RecipeEntity>,
        kitchen: List<KitchenItemEntity>,
        settings: UserSettings,
        profiles: List<HouseholdProfileEntity>,
        storeOverride: UkSupermarket? = null
    ): BasketCalculationSummary {
        val store = storeOverride ?: UkSupermarket.fromId(settings.primarySupermarketId)

        // 1. Aggregate required ingredients across all planned meals
        data class Agg(var qty: Double, val unit: String, val dept: String, var optional: Boolean, val displayName: String)
        val aggregated = linkedMapOf<String, Agg>()
        var mismatchCount = 0

        for (entry in entries) {
            val recipe = recipesById[entry.recipeId] ?: continue
            val scale = entry.servings.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()
            for (ing in recipe.parsedIngredients()) {
                val key = ing.name.trim().lowercase()
                val scaledQty = ing.quantity * scale
                val existing = aggregated[key]
                if (existing == null) {
                    aggregated[key] = Agg(
                        qty = scaledQty,
                        unit = UnitConverter.normalizeUnit(ing.unit),
                        dept = ing.department,
                        optional = ing.optional,
                        displayName = ing.name.replaceFirstChar { it.uppercase() }
                    )
                } else {
                    val converted = UnitConverter.convert(scaledQty, ing.unit, existing.unit)
                    if (converted != null) {
                        existing.qty += converted
                        if (!ing.optional) existing.optional = false
                    } else {
                        // Do NOT silently merge incompatible weight vs volume
                        val altKey = "${key}__${UnitConverter.normalizeUnit(ing.unit)}"
                        val alt = aggregated[altKey]
                        if (alt == null) {
                            aggregated[altKey] = Agg(scaledQty, UnitConverter.normalizeUnit(ing.unit), ing.department, ing.optional, "${ing.name.replaceFirstChar { it.uppercase() }} (${ing.unit})")
                        } else {
                            alt.qty += scaledQty
                        }
                        mismatchCount++
                    }
                }
            }
        }

        // 2. Match against kitchen inventory & pack sizes
        val items = mutableListOf<ShoppingItemEntity>()
        var totalConsumed = 0.0
        var totalCheckout = 0.0
        var totalSavedByInventory = 0.0
        var coveredCount = 0

        for ((rawKey, agg) in aggregated) {
            val baseName = rawKey.substringBefore("__")
            val matchingStock = kitchen.filter { item ->
                val stockName = item.name.trim().lowercase()
                stockName == baseName || stockName.contains(baseName) || baseName.contains(stockName)
            }

            var ownedInReqUnit = 0.0
            var mismatchNote = ""
            var isStapleAvailable = false
            for (stock in matchingStock) {
                if (stock.isStaple) {
                    isStapleAvailable = true
                }
                val converted = UnitConverter.convert(stock.quantity, stock.unit, agg.unit)
                if (converted != null) {
                    ownedInReqUnit += converted
                } else if (stock.quantity > 0 && !stock.isStaple) {
                    mismatchNote = "Owned ${UnitConverter.formatQty(stock.quantity, stock.unit)} (unit differs from ${agg.unit})"
                    mismatchCount++
                }
            }

            val remaining = if (isStapleAvailable && agg.unit in listOf("tsp", "tbsp") && ownedInReqUnit == 0.0) {
                0.0
            } else {
                (agg.qty - ownedInReqUnit).coerceAtLeast(0.0)
            }

            val pack = estimatePackFor(baseName, agg.unit, store)
            val packQtyInReqUnit = UnitConverter.convert(pack.packQty, pack.unit, agg.unit)

            val (packCount, leftoverLabel) = if (remaining <= 0.001) {
                0 to ""
            } else if (packQtyInReqUnit != null && packQtyInReqUnit > 0.0) {
                val count = ceil(remaining / packQtyInReqUnit).toInt().coerceAtLeast(1)
                val boughtTotal = count * packQtyInReqUnit
                val leftover = (boughtTotal - remaining).coerceAtLeast(0.0)
                val label = if (leftover > 0.5 || (agg.unit == "each" && leftover >= 1.0)) {
                    "${UnitConverter.formatQty(leftover, agg.unit)} left over"
                } else ""
                count to label
            } else {
                1 to ""
            }

            // Consumed value vs checkout cost
            val unitValueRatio = if (packQtyInReqUnit != null && packQtyInReqUnit > 0.0) {
                (agg.qty / packQtyInReqUnit).coerceAtLeast(0.0)
            } else 1.0
            val consumedCost = pack.basePackPriceGbp * unitValueRatio
            val checkoutCost = if (remaining <= 0.001) 0.0 else pack.basePackPriceGbp * packCount
            val savedByInv = if (ownedInReqUnit > 0 && packQtyInReqUnit != null && packQtyInReqUnit > 0) {
                val coveredQty = agg.qty.coerceAtMost(ownedInReqUnit)
                pack.basePackPriceGbp * (coveredQty / packQtyInReqUnit)
            } else 0.0

            if (remaining <= 0.001) coveredCount++
            totalConsumed += consumedCost
            totalCheckout += checkoutCost
            totalSavedByInventory += savedByInv

            val allergenWarn = AllergenSafetyEngine.checkIngredientName(baseName, settings, profiles)

            items.add(
                ShoppingItemEntity(
                    name = agg.displayName,
                    department = agg.dept,
                    requiredQty = agg.qty,
                    unit = agg.unit,
                    ownedQty = ownedInReqUnit,
                    toBuyQty = remaining,
                    packCount = packCount,
                    packSizeLabel = pack.label,
                    expectedLeftoverLabel = leftoverLabel,
                    estimatedUnitCostGbp = consumedCost,
                    estimatedPackPriceGbp = pack.basePackPriceGbp,
                    selectedSupermarketId = store.id,
                    selectedBrandLabel = if (settings.brandPreference == "BRANDED") "Branded option" else "Own-brand",
                    isMarkedOwned = remaining <= 0.001,
                    isOptional = agg.optional,
                    priceSource = "REFERENCE_ESTIMATE",
                    allergenWarning = allergenWarn,
                    unitMismatchNote = mismatchNote
                )
            )
        }

        return BasketCalculationSummary(
            items = items.sortedWith(compareBy({ it.isMarkedOwned }, { it.department }, { it.name })),
            consumedValueGbp = totalConsumed,
            checkoutCostGbp = totalCheckout,
            savedByInventoryGbp = totalSavedByInventory,
            itemsCoveredByKitchen = coveredCount,
            unitMismatchCount = mismatchCount
        )
    }
}
