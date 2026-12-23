package com.example.domain

import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.UserSettings
import com.example.data.model.UkAllergen

data class AllergenCheckResult(
    val isSafe: Boolean,
    val conflictingAllergens: List<String>,
    val customConflicts: List<String>,
    val verificationNote: String
)

/**
 * Treats household & user allergies as MANDATORY safety constraints.
 * Always reminds users to check physical product packaging.
 */
object AllergenSafetyEngine {

    private val ingredientAllergenHints: Map<String, List<UkAllergen>> = mapOf(
        "milk" to listOf(UkAllergen.MILK),
        "cream" to listOf(UkAllergen.MILK),
        "butter" to listOf(UkAllergen.MILK),
        "cheese" to listOf(UkAllergen.MILK),
        "cheddar" to listOf(UkAllergen.MILK),
        "parmesan" to listOf(UkAllergen.MILK),
        "halloumi" to listOf(UkAllergen.MILK),
        "feta" to listOf(UkAllergen.MILK),
        "yoghurt" to listOf(UkAllergen.MILK),
        "yogurt" to listOf(UkAllergen.MILK),
        "egg" to listOf(UkAllergen.EGGS),
        "eggs" to listOf(UkAllergen.EGGS),
        "wheat" to listOf(UkAllergen.GLUTEN),
        "flour" to listOf(UkAllergen.GLUTEN),
        "bread" to listOf(UkAllergen.GLUTEN),
        "sourdough" to listOf(UkAllergen.GLUTEN),
        "pasta" to listOf(UkAllergen.GLUTEN),
        "rigatoni" to listOf(UkAllergen.GLUTEN),
        "spaghetti" to listOf(UkAllergen.GLUTEN),
        "ramen" to listOf(UkAllergen.GLUTEN),
        "couscous" to listOf(UkAllergen.GLUTEN),
        "soy sauce" to listOf(UkAllergen.SOYA, UkAllergen.GLUTEN),
        "tofu" to listOf(UkAllergen.SOYA),
        "miso" to listOf(UkAllergen.SOYA),
        "salmon" to listOf(UkAllergen.FISH),
        "fish sauce" to listOf(UkAllergen.FISH),
        "cod" to listOf(UkAllergen.FISH),
        "prawn" to listOf(UkAllergen.CRUSTACEANS),
        "shrimp" to listOf(UkAllergen.CRUSTACEANS),
        "mussel" to listOf(UkAllergen.MOLLUSCS),
        "peanut" to listOf(UkAllergen.PEANUTS),
        "almond" to listOf(UkAllergen.NUTS),
        "cashew" to listOf(UkAllergen.NUTS),
        "walnut" to listOf(UkAllergen.NUTS),
        "pesto" to listOf(UkAllergen.NUTS, UkAllergen.MILK),
        "sesame" to listOf(UkAllergen.SESAME),
        "tahini" to listOf(UkAllergen.SESAME),
        "celery" to listOf(UkAllergen.CELERY),
        "mustard" to listOf(UkAllergen.MUSTARD),
        "lupin" to listOf(UkAllergen.LUPIN),
        "wine" to listOf(UkAllergen.SULPHITES),
        "vinegar" to listOf(UkAllergen.SULPHITES)
    )

    fun activeAllergens(settings: UserSettings, profiles: List<HouseholdProfileEntity>): Set<String> {
        val all = mutableSetOf<String>()
        all.addAll(settings.allergens.map { it.uppercase() })
        profiles.forEach { p ->
            p.allergensCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }.forEach(all::add)
        }
        return all
    }

    fun activeCustomAllergens(settings: UserSettings, profiles: List<HouseholdProfileEntity>): Set<String> {
        val all = mutableSetOf<String>()
        settings.customAllergensCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.forEach(all::add)
        profiles.forEach { p ->
            p.customAllergensCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.forEach(all::add)
        }
        return all
    }

    fun checkRecipe(
        recipe: RecipeEntity,
        settings: UserSettings,
        profiles: List<HouseholdProfileEntity>
    ): AllergenCheckResult {
        val blockedStandard = activeAllergens(settings, profiles)
        val blockedCustom = activeCustomAllergens(settings, profiles)
        val recipeAllergens = recipe.parsedAllergens().map { it.uppercase() }.toMutableSet()

        // Also scan ingredient names defensively
        val ingredientsLower = recipe.parsedIngredients().map { it.name.lowercase() }
        for (ing in ingredientsLower) {
            ingredientAllergenHints.forEach { (keyword, allergens) ->
                if (ing.contains(keyword)) {
                    allergens.forEach { recipeAllergens.add(it.name) }
                }
            }
        }

        val conflicts = recipeAllergens.intersect(blockedStandard).map { code ->
            UkAllergen.entries.firstOrNull { it.name == code }?.displayName ?: code
        }
        val customHits = blockedCustom.filter { custom ->
            ingredientsLower.any { it.contains(custom) } || recipe.description.lowercase().contains(custom)
        }

        val note = if (recipe.isAiGenerated) {
            "AI-generated allergen estimate — always verify physical product packaging and cross-contamination warnings."
        } else {
            "Always check current physical product packaging for formulations & may-contain warnings."
        }

        return AllergenCheckResult(
            isSafe = conflicts.isEmpty() && customHits.isEmpty(),
            conflictingAllergens = conflicts,
            customConflicts = customHits,
            verificationNote = note
        )
    }

    fun checkIngredientName(
        name: String,
        settings: UserSettings,
        profiles: List<HouseholdProfileEntity>
    ): String {
        val lower = name.lowercase()
        val blocked = activeAllergens(settings, profiles)
        val hits = mutableListOf<String>()
        ingredientAllergenHints.forEach { (keyword, list) ->
            if (lower.contains(keyword)) {
                list.forEach { a ->
                    if (a.name in blocked && a.displayName !in hits) hits.add(a.displayName)
                }
            }
        }
        activeCustomAllergens(settings, profiles).forEach { custom ->
            if (lower.contains(custom)) hits.add(custom.replaceFirstChar { it.uppercase() })
        }
        return if (hits.isEmpty()) "" else "Contains/may contain: ${hits.joinToString(", ")} — check packaging"
    }
}
