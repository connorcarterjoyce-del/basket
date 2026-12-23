package com.example

import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.UserSettings
import com.example.data.model.UkSupermarket
import com.example.domain.AllergenSafetyEngine
import com.example.domain.BasketOptimizer
import com.example.domain.IngredientCalculatorEngine
import com.example.domain.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BasketEnginesUnitTest {

    @Test
    fun unitConverterRejectsMassToVolume() {
        assertNull(UnitConverter.convert(200.0, "g", "ml"))
        assertNull(UnitConverter.convert(1.0, "kg", "l"))
        val converted = UnitConverter.convert(1.5, "kg", "g")
        assertNotNull(converted)
        assertEquals(1500.0, converted!!, 0.001)
    }

    @Test
    fun ingredientCalculatorSubtractsOwnedAndMatchesPacks() {
        val r1 = RecipeEntity(
            id = "r1", title = "R1", description = "", cuisine = "British", category = "Test",
            mealSlot = "DINNER", prepMinutes = 5, cookMinutes = 10, servings = 2, difficulty = "Easy",
            equipmentCsv = "Hob", dietaryTagsCsv = "", allergensCsv = "",
            caloriesPerServing = 400, proteinG = 30.0, carbsG = 20.0, fatG = 10.0,
            satFatG = 2.0, fibreG = 2.0, sugarG = 2.0, saltG = 0.5, estimatedCostPerServingGbp = 2.0,
            ingredientsPipe = "chicken breast|300|g|MEAT_FISH|0", stepsPipe = "Cook",
            substitutionsText = "", storageGuidance = "", reheatingGuidance = "", foodSafetyNote = "",
            imageKey = "hero"
        )
        val r2 = r1.copy(id = "r2", title = "R2", ingredientsPipe = "chicken breast|400|g|MEAT_FISH|0")
        val plan = listOf(
            MealPlanEntryEntity(weekStartIso = "2026-12-21", dayIndex = 0, mealSlot = "DINNER", recipeId = "r1", servings = 2),
            MealPlanEntryEntity(weekStartIso = "2026-12-21", dayIndex = 1, mealSlot = "DINNER", recipeId = "r2", servings = 2)
        )
        val kitchen = listOf(
            KitchenItemEntity(name = "chicken breast", quantity = 200.0, unit = "g", location = "FRIDGE")
        )
        val summary = IngredientCalculatorEngine.calculateShoppingList(
            entries = plan,
            recipesById = mapOf("r1" to r1, "r2" to r2),
            kitchen = kitchen,
            settings = UserSettings(),
            profiles = emptyList()
        )
        val chicken = summary.items.first()
        assertEquals(700.0, chicken.requiredQty, 0.01)
        assertEquals(200.0, chicken.ownedQty, 0.01)
        assertEquals(500.0, chicken.toBuyQty, 0.01)
        assertEquals(1, chicken.packCount) // 600g pack covers 500g remaining
    }

    @Test
    fun allergenEngineEnforcesHouseholdConstraints() {
        val rec = RecipeEntity(
            id = "nut_rec", title = "Pesto Pasta", description = "", cuisine = "Italian", category = "Test",
            mealSlot = "DINNER", prepMinutes = 5, cookMinutes = 10, servings = 2, difficulty = "Easy",
            equipmentCsv = "Hob", dietaryTagsCsv = "", allergensCsv = "GLUTEN, NUTS",
            caloriesPerServing = 500, proteinG = 18.0, carbsG = 60.0, fatG = 16.0,
            satFatG = 3.0, fibreG = 3.0, sugarG = 3.0, saltG = 0.8, estimatedCostPerServingGbp = 1.5,
            ingredientsPipe = "rigatoni pasta|200|g|CUPBOARD|0;;green pesto|3|tbsp|CUPBOARD|0",
            stepsPipe = "Cook", substitutionsText = "", storageGuidance = "", reheatingGuidance = "",
            foodSafetyNote = "", imageKey = "pasta"
        )
        val child = HouseholdProfileEntity(name = "Child", isChild = true, allergensCsv = "NUTS")
        val check = AllergenSafetyEngine.checkRecipe(rec, UserSettings(), listOf(child))
        assertFalse(check.isSafe)
        assertTrue(check.conflictingAllergens.any { it.contains("Nut", ignoreCase = true) })
    }

    @Test
    fun basketOptimizerSeparatesIncompleteDeliveryStores() {
        val item = ShoppingItemEntity(
            name = "Chicken breast", department = "MEAT_FISH", requiredQty = 500.0, unit = "g",
            toBuyQty = 500.0, packCount = 1, estimatedPackPriceGbp = 4.25
        )
        val rows = BasketOptimizer.compareSupermarkets(
            items = listOf(item),
            stores = listOf(UkSupermarket.ALDI, UkSupermarket.TESCO),
            primaryStore = UkSupermarket.TESCO,
            includeDeliveryFees = true
        )
        assertTrue(rows.first().isCompleteComparison)
        assertEquals(UkSupermarket.TESCO, rows.first().supermarket)
        assertFalse(rows.last().isCompleteComparison)
        assertEquals(UkSupermarket.ALDI, rows.last().supermarket)
    }
}
