package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.basketDataStore: DataStore<Preferences> by preferencesDataStore(name = "basket_prefs")

data class UserSettings(
    val onboardingComplete: Boolean = false,
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val adultCount: Int = 2,
    val childCount: Int = 0,
    val primarySupermarketId: String = "tesco",
    val selectedSupermarketIds: Set<String> = setOf("tesco", "asda", "aldi", "sainsburys"),
    val postcode: String = "",
    val shoppingStrategy: String = "SINGLE_STORE",
    val weeklyBudgetGbp: Double = 65.0,
    val dinnersPerWeek: Int = 5,
    val includeBreakfast: Boolean = false,
    val includeLunch: Boolean = false,
    val includeSnacks: Boolean = false,
    val includeDesserts: Boolean = false,
    val portionSize: String = "STANDARD",
    val cookingExperience: String = "CONFIDENT",
    val maxCookMinutes: Int = 40,
    val equipment: Set<String> = setOf("Hob", "Oven", "Air Fryer"),
    val favouriteCuisines: Set<String> = setOf("British", "Italian", "Indian"),
    val favouriteIngredientsCsv: String = "",
    val dislikedIngredientsCsv: String = "",
    val dietaryTags: Set<String> = emptySet(),
    val allergens: Set<String> = emptySet(),
    val customAllergensCsv: String = "",
    val dailyCaloriesGoal: Int = 2000,
    val dailyProteinGoalG: Int = 90,
    val shoppingDay: String = "Saturday",
    val willingToEatLeftovers: Boolean = true,
    val brandPreference: String = "OWN_BRAND",
    val offlineShoppingMode: Boolean = false,
    val expiryNotificationsEnabled: Boolean = true,
    val shoppingReminderEnabled: Boolean = true
)

class BasketPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ADULT_COUNT = intPreferencesKey("adult_count")
        val CHILD_COUNT = intPreferencesKey("child_count")
        val PRIMARY_STORE = stringPreferencesKey("primary_store")
        val SELECTED_STORES = stringSetPreferencesKey("selected_stores")
        val POSTCODE = stringPreferencesKey("postcode")
        val STRATEGY = stringPreferencesKey("shopping_strategy")
        val WEEKLY_BUDGET = doublePreferencesKey("weekly_budget_gbp")
        val DINNERS_PER_WEEK = intPreferencesKey("dinners_per_week")
        val INCLUDE_BREAKFAST = booleanPreferencesKey("include_breakfast")
        val INCLUDE_LUNCH = booleanPreferencesKey("include_lunch")
        val INCLUDE_SNACKS = booleanPreferencesKey("include_snacks")
        val INCLUDE_DESSERTS = booleanPreferencesKey("include_desserts")
        val PORTION_SIZE = stringPreferencesKey("portion_size")
        val COOKING_EXP = stringPreferencesKey("cooking_experience")
        val MAX_COOK_MIN = intPreferencesKey("max_cook_minutes")
        val EQUIPMENT = stringSetPreferencesKey("equipment")
        val CUISINES = stringSetPreferencesKey("favourite_cuisines")
        val FAV_INGREDIENTS = stringPreferencesKey("favourite_ingredients")
        val DISLIKED_INGREDIENTS = stringPreferencesKey("disliked_ingredients")
        val DIETARY = stringSetPreferencesKey("dietary_tags")
        val ALLERGENS = stringSetPreferencesKey("allergens")
        val CUSTOM_ALLERGENS = stringPreferencesKey("custom_allergens")
        val CALORIES_GOAL = intPreferencesKey("calories_goal")
        val PROTEIN_GOAL = intPreferencesKey("protein_goal")
        val SHOPPING_DAY = stringPreferencesKey("shopping_day")
        val LEFTOVERS = booleanPreferencesKey("willing_leftovers")
        val BRAND_PREF = stringPreferencesKey("brand_pref")
        val OFFLINE_MODE = booleanPreferencesKey("offline_shopping_mode")
        val EXPIRY_NOTIFS = booleanPreferencesKey("expiry_notifs")
        val SHOP_REMINDER = booleanPreferencesKey("shopping_reminder")
    }

    val settingsFlow: Flow<UserSettings> = context.basketDataStore.data.map { p ->
        UserSettings(
            onboardingComplete = p[Keys.ONBOARDING_COMPLETE] ?: false,
            themeMode = p[Keys.THEME_MODE] ?: "SYSTEM",
            adultCount = p[Keys.ADULT_COUNT] ?: 2,
            childCount = p[Keys.CHILD_COUNT] ?: 0,
            primarySupermarketId = p[Keys.PRIMARY_STORE] ?: "tesco",
            selectedSupermarketIds = p[Keys.SELECTED_STORES] ?: setOf("tesco", "asda", "aldi", "sainsburys"),
            postcode = p[Keys.POSTCODE] ?: "",
            shoppingStrategy = p[Keys.STRATEGY] ?: "SINGLE_STORE",
            weeklyBudgetGbp = p[Keys.WEEKLY_BUDGET] ?: 65.0,
            dinnersPerWeek = p[Keys.DINNERS_PER_WEEK] ?: 5,
            includeBreakfast = p[Keys.INCLUDE_BREAKFAST] ?: false,
            includeLunch = p[Keys.INCLUDE_LUNCH] ?: false,
            includeSnacks = p[Keys.INCLUDE_SNACKS] ?: false,
            includeDesserts = p[Keys.INCLUDE_DESSERTS] ?: false,
            portionSize = p[Keys.PORTION_SIZE] ?: "STANDARD",
            cookingExperience = p[Keys.COOKING_EXP] ?: "CONFIDENT",
            maxCookMinutes = p[Keys.MAX_COOK_MIN] ?: 40,
            equipment = p[Keys.EQUIPMENT] ?: setOf("Hob", "Oven", "Air Fryer"),
            favouriteCuisines = p[Keys.CUISINES] ?: setOf("British", "Italian", "Indian"),
            favouriteIngredientsCsv = p[Keys.FAV_INGREDIENTS] ?: "",
            dislikedIngredientsCsv = p[Keys.DISLIKED_INGREDIENTS] ?: "",
            dietaryTags = p[Keys.DIETARY] ?: emptySet(),
            allergens = p[Keys.ALLERGENS] ?: emptySet(),
            customAllergensCsv = p[Keys.CUSTOM_ALLERGENS] ?: "",
            dailyCaloriesGoal = p[Keys.CALORIES_GOAL] ?: 2000,
            dailyProteinGoalG = p[Keys.PROTEIN_GOAL] ?: 90,
            shoppingDay = p[Keys.SHOPPING_DAY] ?: "Saturday",
            willingToEatLeftovers = p[Keys.LEFTOVERS] ?: true,
            brandPreference = p[Keys.BRAND_PREF] ?: "OWN_BRAND",
            offlineShoppingMode = p[Keys.OFFLINE_MODE] ?: false,
            expiryNotificationsEnabled = p[Keys.EXPIRY_NOTIFS] ?: true,
            shoppingReminderEnabled = p[Keys.SHOP_REMINDER] ?: true
        )
    }

    suspend fun saveSettings(settings: UserSettings) {
        context.basketDataStore.edit { p ->
            p[Keys.ONBOARDING_COMPLETE] = settings.onboardingComplete
            p[Keys.THEME_MODE] = settings.themeMode
            p[Keys.ADULT_COUNT] = settings.adultCount
            p[Keys.CHILD_COUNT] = settings.childCount
            p[Keys.PRIMARY_STORE] = settings.primarySupermarketId
            p[Keys.SELECTED_STORES] = settings.selectedSupermarketIds
            p[Keys.POSTCODE] = settings.postcode
            p[Keys.STRATEGY] = settings.shoppingStrategy
            p[Keys.WEEKLY_BUDGET] = settings.weeklyBudgetGbp
            p[Keys.DINNERS_PER_WEEK] = settings.dinnersPerWeek
            p[Keys.INCLUDE_BREAKFAST] = settings.includeBreakfast
            p[Keys.INCLUDE_LUNCH] = settings.includeLunch
            p[Keys.INCLUDE_SNACKS] = settings.includeSnacks
            p[Keys.INCLUDE_DESSERTS] = settings.includeDesserts
            p[Keys.PORTION_SIZE] = settings.portionSize
            p[Keys.COOKING_EXP] = settings.cookingExperience
            p[Keys.MAX_COOK_MIN] = settings.maxCookMinutes
            p[Keys.EQUIPMENT] = settings.equipment
            p[Keys.CUISINES] = settings.favouriteCuisines
            p[Keys.FAV_INGREDIENTS] = settings.favouriteIngredientsCsv
            p[Keys.DISLIKED_INGREDIENTS] = settings.dislikedIngredientsCsv
            p[Keys.DIETARY] = settings.dietaryTags
            p[Keys.ALLERGENS] = settings.allergens
            p[Keys.CUSTOM_ALLERGENS] = settings.customAllergensCsv
            p[Keys.CALORIES_GOAL] = settings.dailyCaloriesGoal
            p[Keys.PROTEIN_GOAL] = settings.dailyProteinGoalG
            p[Keys.SHOPPING_DAY] = settings.shoppingDay
            p[Keys.LEFTOVERS] = settings.willingToEatLeftovers
            p[Keys.BRAND_PREF] = settings.brandPreference
            p[Keys.OFFLINE_MODE] = settings.offlineShoppingMode
            p[Keys.EXPIRY_NOTIFS] = settings.expiryNotificationsEnabled
            p[Keys.SHOP_REMINDER] = settings.shoppingReminderEnabled
        }
    }

    suspend fun clearAll() {
        context.basketDataStore.edit { it.clear() }
    }
}
