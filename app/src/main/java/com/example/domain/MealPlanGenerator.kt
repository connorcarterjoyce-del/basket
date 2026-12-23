package com.example.domain

import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.UserSettings
import com.example.data.model.MealSlot
import com.example.data.model.PlanningMode
import java.util.concurrent.TimeUnit

object MealPlanGenerator {

    fun generateWeekPlan(
        weekIso: String,
        mode: PlanningMode,
        daysCount: Int,
        recipes: List<RecipeEntity>,
        existingLocked: List<MealPlanEntryEntity>,
        kitchen: List<KitchenItemEntity>,
        settings: UserSettings,
        profiles: List<HouseholdProfileEntity>,
        randomSeed: Long = System.currentTimeMillis()
    ): List<MealPlanEntryEntity> {
        val totalServings = (settings.adultCount + settings.childCount).coerceAtLeast(1)
        val disliked = settings.dislikedIngredientsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
        val nowMs = System.currentTimeMillis()

        // Identify expiring items (within 5 days, NOT past use-by!)
        val expiringNames = kitchen.filter { item ->
            val exp = item.expiryDateMs ?: return@filter false
            val daysLeft = TimeUnit.MILLISECONDS.toDays(exp - nowMs)
            daysLeft in 0..5
        }.map { it.name.trim().lowercase() }

        val ownedNames = kitchen.map { it.name.trim().lowercase() }.toSet()

        // Filter safe recipes strictly by household allergies & dietary prefs
        val safeRecipes = recipes.filter { recipe ->
            val safety = AllergenSafetyEngine.checkRecipe(recipe, settings, profiles)
            if (!safety.isSafe) return@filter false
            if (recipe.swipeState == "DISLIKED") return@filter false
            val ingLower = recipe.parsedIngredients().map { it.name.lowercase() }
            if (disliked.any { d -> ingLower.any { it.contains(d) } }) return@filter false
            if (settings.dietaryTags.contains("Vegan") && !recipe.dietaryTagsCsv.contains("Vegan", ignoreCase = true)) return@filter false
            if (settings.dietaryTags.contains("Vegetarian") &&
                !(recipe.dietaryTagsCsv.contains("Vegetarian", ignoreCase = true) || recipe.dietaryTagsCsv.contains("Vegan", ignoreCase = true))
            ) return@filter false
            if (settings.dietaryTags.contains("Gluten-Free") && !recipe.dietaryTagsCsv.contains("Gluten-Free", ignoreCase = true)) return@filter false
            if (settings.dietaryTags.contains("Dairy-Free") && !recipe.dietaryTagsCsv.contains("Dairy-Free", ignoreCase = true)) return@filter false
            true
        }.ifEmpty {
            // Never bypass allergen safety! Return empty if nothing is safe.
            return existingLocked
        }

        val slots = buildList {
            if (settings.includeBreakfast) add(MealSlot.BREAKFAST)
            if (settings.includeLunch) add(MealSlot.LUNCH)
            add(MealSlot.DINNER)
            if (settings.includeSnacks) add(MealSlot.SNACK)
            if (settings.includeDesserts) add(MealSlot.DESSERT)
        }

        val lockedMap = existingLocked.associateBy { "${it.dayIndex}_${it.mealSlot}" }
        val result = existingLocked.toMutableList()
        val usedRecipeIds = existingLocked.map { it.recipeId }.toMutableSet()
        val selectedIngredientsPool = mutableSetOf<String>()

        existingLocked.forEach { entry ->
            recipes.firstOrNull { it.id == entry.recipeId }?.parsedIngredients()?.forEach {
                selectedIngredientsPool.add(it.name.lowercase())
            }
        }

        val rng = kotlin.random.Random(randomSeed)

        for (day in 0 until daysCount.coerceIn(1, 7)) {
            for (slot in slots) {
                val key = "${day}_${slot.name}"
                if (lockedMap.containsKey(key)) continue
                if (slot == MealSlot.DINNER && day >= settings.dinnersPerWeek && !settings.includeBreakfast && !settings.includeLunch) {
                    continue
                }

                val slotCandidates = safeRecipes.filter { it.mealSlot.equals(slot.name, ignoreCase = true) }
                    .ifEmpty { safeRecipes.filter { it.mealSlot == "DINNER" }.ifEmpty { safeRecipes } }

                val scored = slotCandidates.map { recipe ->
                    var score = 0.0
                    val ings = recipe.parsedIngredients().map { it.name.lowercase() }

                    // Preference boosts
                    if (recipe.isFavourite || recipe.swipeState == "LIKED" || recipe.swipeState == "SAVED") score += 18.0
                    if (settings.favouriteCuisines.any { recipe.cuisine.equals(it, ignoreCase = true) }) score += 10.0
                    if (recipe.totalMinutes <= settings.maxCookMinutes) score += 8.0

                    // Ingredient overlap optimisation (reduces waste & cost!)
                    val overlap = ings.count { it in selectedIngredientsPool }
                    score += overlap * 5.0

                    // Kitchen ownership & expiring items
                    val ownedMatch = ings.count { i -> ownedNames.any { o -> o.contains(i) || i.contains(o) } }
                    score += ownedMatch * 4.5
                    val expiringMatch = ings.count { i -> expiringNames.any { e -> e.contains(i) || i.contains(e) } }
                    score += expiringMatch * 16.0

                    // Avoid repetition unless batch cook mode
                    if (recipe.id in usedRecipeIds && mode != PlanningMode.BATCH_COOK) score -= 50.0

                    // Planning mode weighting
                    score += when (mode) {
                        PlanningMode.CHEAPEST -> (3.5 - recipe.estimatedCostPerServingGbp) * 14.0
                        PlanningMode.HIGH_PROTEIN -> recipe.proteinG * 1.1
                        PlanningMode.QUICK -> (45 - recipe.totalMinutes).coerceAtLeast(-20) * 1.0
                        PlanningMode.MAX_VARIETY -> rng.nextDouble(0.0, 22.0)
                        PlanningMode.MINIMAL_WASTE -> expiringMatch * 24.0 + overlap * 10.0
                        PlanningMode.FAMILY_FRIENDLY -> if (recipe.dietaryTagsCsv.contains("Family", true)) 25.0 else 0.0
                        PlanningMode.COMFORT -> if (recipe.dietaryTagsCsv.contains("Comfort", true)) 25.0 else 0.0
                        PlanningMode.WEIGHT_MGMT -> (650 - recipe.caloriesPerServing) * 0.08 + recipe.proteinG * 0.5
                        PlanningMode.BATCH_COOK -> if (recipe.dietaryTagsCsv.contains("Batch", true) || recipe.dietaryTagsCsv.contains("Freezer", true)) 22.0 else 0.0
                        PlanningMode.SURPRISE -> rng.nextDouble(0.0, 35.0)
                        PlanningMode.BALANCED -> recipe.fibreG * 1.8 + (3.0 - recipe.estimatedCostPerServingGbp) * 4.0
                    }

                    // Gentle randomness for fresh regenerations
                    score += rng.nextDouble(0.0, 4.0)
                    recipe to score
                }.sortedByDescending { it.second }

                val pick = scored.first().first
                usedRecipeIds.add(pick.id)
                pick.parsedIngredients().forEach { selectedIngredientsPool.add(it.name.lowercase()) }

                result.add(
                    MealPlanEntryEntity(
                        weekStartIso = weekIso,
                        dayIndex = day,
                        mealSlot = slot.name,
                        recipeId = pick.id,
                        servings = totalServings,
                        isLocked = false
                    )
                )
            }
        }
        return result.sortedWith(compareBy({ it.dayIndex }, { MealSlot.entries.indexOfFirst { s -> s.name == it.mealSlot } }))
    }

    /**
     * Emergency Dinner recommender: prioritises owned & expiring items + speed.
     */
    fun emergencyDinnerSuggestions(
        recipes: List<RecipeEntity>,
        kitchen: List<KitchenItemEntity>,
        settings: UserSettings,
        profiles: List<HouseholdProfileEntity>
    ): List<Pair<RecipeEntity, Int>> {
        val owned = kitchen.map { it.name.trim().lowercase() }
        return recipes
            .filter { AllergenSafetyEngine.checkRecipe(it, settings, profiles).isSafe }
            .map { recipe ->
                val ings = recipe.parsedIngredients().map { it.name.lowercase() }
                val matched = ings.count { i -> owned.any { o -> o.contains(i) || i.contains(o) } }
                val pct = if (ings.isEmpty()) 0 else (matched * 100) / ings.size
                recipe to pct
            }
            .sortedWith(compareByDescending<Pair<RecipeEntity, Int>> { it.second }.thenBy { it.first.totalMinutes })
            .take(5)
    }
}
