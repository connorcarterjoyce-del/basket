package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val cuisine: String,
    val category: String,
    val mealSlot: String, // BREAKFAST, LUNCH, DINNER, SNACK, DESSERT
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Int,
    val difficulty: String, // Easy, Medium, Advanced
    val equipmentCsv: String, // Air Fryer, Hob, Oven, Slow Cooker, One-Pot, Blender, None
    val dietaryTagsCsv: String, // Vegetarian, Vegan, High Protein, Gluten-Free, etc.
    val allergensCsv: String, // UkAllergen names
    val caloriesPerServing: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val satFatG: Double,
    val fibreG: Double,
    val sugarG: Double,
    val saltG: Double,
    val estimatedCostPerServingGbp: Double,
    val ingredientsPipe: String, // name|qty|unit|department|optional(0/1) separated by ;;
    val stepsPipe: String, // numbered steps separated by ;;
    val substitutionsText: String,
    val storageGuidance: String,
    val reheatingGuidance: String,
    val foodSafetyNote: String,
    val imageKey: String, // curry, salmon, pasta, ramen, hero
    val isAiGenerated: Boolean = false,
    val isCustom: Boolean = false,
    val isFavourite: Boolean = false,
    val userRating: Int = 0, // 0..5
    val swipeState: String = "NONE", // NONE, LIKED, DISLIKED, SAVED
    val seasonTag: String = "All Year",
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalMinutes: Int get() = prepMinutes + cookMinutes

    fun parsedIngredients(): List<RecipeIngredient> =
        ingredientsPipe.split(";;").filter { it.isNotBlank() }.mapNotNull { row ->
            val parts = row.split("|")
            if (parts.size < 3) return@mapNotNull null
            RecipeIngredient(
                name = parts[0].trim(),
                quantity = parts[1].trim().toDoubleOrNull() ?: 1.0,
                unit = parts[2].trim(),
                department = parts.getOrNull(3)?.trim().orEmpty().ifBlank { "CUPBOARD" },
                optional = parts.getOrNull(4)?.trim() == "1"
            )
        }

    fun parsedSteps(): List<String> =
        stepsPipe.split(";;").map { it.trim() }.filter { it.isNotBlank() }

    fun parsedEquipment(): List<String> =
        equipmentCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

    fun parsedDietaryTags(): List<String> =
        dietaryTagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

    fun parsedAllergens(): List<String> =
        allergensCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
}

data class RecipeIngredient(
    val name: String,
    val quantity: Double,
    val unit: String,
    val department: String,
    val optional: Boolean = false
)

@Entity(tableName = "kitchen_items")
data class KitchenItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val quantity: Double,
    val unit: String,
    val location: String, // StorageLocation name
    val purchaseDateMs: Long = System.currentTimeMillis(),
    val expiryDateMs: Long? = null,
    val expiryType: String = "BEST_BEFORE", // USE_BY or BEST_BEFORE
    val isOpened: Boolean = false,
    val isStaple: Boolean = false,
    val brand: String = "",
    val purchasePriceGbp: Double? = null,
    val barcode: String? = null,
    val allergensCsv: String = "",
    val note: String = ""
)

@Entity(tableName = "meal_plan_entries")
data class MealPlanEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekStartIso: String, // e.g. "2026-12-21"
    val dayIndex: Int, // 0 = Mon .. 6 = Sun
    val mealSlot: String, // MealSlot name
    val recipeId: String,
    val customTitle: String = "",
    val servings: Int = 2,
    val isLocked: Boolean = false,
    val isCooked: Boolean = false,
    val votesUp: Int = 0
)

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val department: String, // ShopDepartment name
    val requiredQty: Double,
    val unit: String,
    val ownedQty: Double = 0.0,
    val toBuyQty: Double = 0.0,
    val packCount: Int = 1,
    val packSizeLabel: String = "",
    val expectedLeftoverLabel: String = "",
    val estimatedUnitCostGbp: Double = 0.0, // value consumed
    val estimatedPackPriceGbp: Double = 0.0, // single pack checkout price
    val userOverridePriceGbp: Double? = null,
    val selectedSupermarketId: String = "tesco",
    val selectedBrandLabel: String = "Own-brand",
    val isChecked: Boolean = false,
    val isMarkedOwned: Boolean = false,
    val isOptional: Boolean = false,
    val isCustom: Boolean = false,
    val priceSource: String = "REFERENCE_ESTIMATE", // PriceSourceStatus name
    val allergenWarning: String = "",
    val unitMismatchNote: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val checkoutLineTotalGbp: Double
        get() {
            if (isMarkedOwned || toBuyQty <= 0.0 && !isCustom) return 0.0
            val price = userOverridePriceGbp ?: estimatedPackPriceGbp
            return price * packCount.coerceAtLeast(1)
        }
}

@Entity(tableName = "household_profiles")
data class HouseholdProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isChild: Boolean = false,
    val dietaryTagsCsv: String = "",
    val allergensCsv: String = "",
    val customAllergensCsv: String = "",
    val dislikedIngredientsCsv: String = "",
    val portionMultiplier: Double = 1.0,
    val calorieTarget: Int = 2000,
    val proteinTargetG: Int = 80
)

@Entity(tableName = "spend_records")
data class SpendRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val supermarketId: String,
    val dateMs: Long = System.currentTimeMillis(),
    val totalAmountGbp: Double,
    val discountAmountGbp: Double = 0.0,
    val itemCount: Int = 0,
    val categoryBreakdown: String = "", // e.g. "PRODUCE:8.50,MEAT_FISH:12.00"
    val source: String = "MANUAL", // MANUAL, RECEIPT_SCAN
    val note: String = ""
)

@Entity(tableName = "waste_logs")
data class WasteLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemName: String,
    val quantityLabel: String,
    val outcome: String, // USED, DISCARDED
    val estimatedValueGbp: Double,
    val dateMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_meal_plans")
data class SavedMealPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val entriesJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chef_messages")
data class ChefMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // user, model
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)
