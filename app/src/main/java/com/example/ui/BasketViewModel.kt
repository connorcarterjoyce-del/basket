package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BasketAiRepository
import com.example.ai.ParsedReceiptResult
import com.example.data.local.BasketDatabase
import com.example.data.local.BasketPreferences
import com.example.data.local.ChefMessageEntity
import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.SavedMealPlanEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.SpendRecordEntity
import com.example.data.local.UserSettings
import com.example.data.local.WasteLogEntity
import com.example.data.model.MealSlot
import com.example.data.model.PlanningMode
import com.example.data.model.UkSupermarket
import com.example.data.remote.OpenFoodFactsClient
import com.example.data.seed.SeedRecipes
import com.example.domain.AllergenSafetyEngine
import com.example.domain.BasketCalculationSummary
import com.example.domain.BasketOptimizer
import com.example.domain.IngredientCalculatorEngine
import com.example.domain.MealPlanGenerator
import com.example.domain.SupermarketComparisonRow
import com.example.domain.UnitConverter
import com.example.util.BasketFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class BarcodeLookupResult(
    val barcode: String,
    val name: String,
    val brand: String,
    val quantityText: String,
    val allergens: String
)

class BasketViewModel(application: Application) : AndroidViewModel(application) {
    private val db = BasketDatabase.getInstance(application)
    private val prefs = BasketPreferences(application)
    private val aiRepo = BasketAiRepository()

    val currentWeekIso: String = BasketFormatters.currentWeekMondayIso()

    val settings: StateFlow<UserSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val recipes: StateFlow<List<RecipeEntity>> = db.recipeDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kitchenItems: StateFlow<List<KitchenItemEntity>> = db.kitchenDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mealPlan: StateFlow<List<MealPlanEntryEntity>> = db.mealPlanDao().observeWeek(currentWeekIso)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingItems: StateFlow<List<ShoppingItemEntity>> = db.shoppingDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val householdProfiles: StateFlow<List<HouseholdProfileEntity>> = db.householdDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val spendRecords: StateFlow<List<SpendRecordEntity>> = db.spendDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wasteLogs: StateFlow<List<WasteLogEntity>> = db.wasteLogDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedPlans: StateFlow<List<SavedMealPlanEntity>> = db.savedPlanDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chefMessages: StateFlow<List<ChefMessageEntity>> = db.chefMessageDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val basketSummary: StateFlow<BasketCalculationSummary> = combine(
        mealPlan, recipes, kitchenItems, settings, householdProfiles
    ) { plan, recs, kitchen, s, profiles ->
        val map = recs.associateBy { it.id }
        IngredientCalculatorEngine.calculateShoppingList(plan, map, kitchen, s, profiles)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BasketCalculationSummary(emptyList(), 0.0, 0.0, 0.0, 0, 0)
    )

    private val _selectedPlanningMode = MutableStateFlow(PlanningMode.BALANCED)
    val selectedPlanningMode: StateFlow<PlanningMode> = _selectedPlanningMode.asStateFlow()

    private val _includeDeliveryFees = MutableStateFlow(false)
    val includeDeliveryFees: StateFlow<Boolean> = _includeDeliveryFees.asStateFlow()

    val supermarketComparisons: StateFlow<List<SupermarketComparisonRow>> = combine(
        shoppingItems, settings, _includeDeliveryFees
    ) { items, s, delivery ->
        val stores = s.selectedSupermarketIds.map { UkSupermarket.fromId(it) }.ifEmpty { UkSupermarket.entries }
        BasketOptimizer.compareSupermarkets(
            items = items,
            stores = stores,
            primaryStore = UkSupermarket.fromId(s.primarySupermarketId),
            includeDeliveryFees = delivery
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // AI states
    private val _aiRecipeState = MutableStateFlow<AiTaskState<RecipeEntity>>(AiTaskState.Idle)
    val aiRecipeState: StateFlow<AiTaskState<RecipeEntity>> = _aiRecipeState.asStateFlow()

    private val _chefStreamState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val chefStreamState: StateFlow<AiTaskState<String>> = _chefStreamState.asStateFlow()

    private val _receiptScanState = MutableStateFlow<AiTaskState<ParsedReceiptResult>>(AiTaskState.Idle)
    val receiptScanState: StateFlow<AiTaskState<ParsedReceiptResult>> = _receiptScanState.asStateFlow()

    private val _barcodeState = MutableStateFlow<AiTaskState<BarcodeLookupResult>>(AiTaskState.Idle)
    val barcodeState: StateFlow<AiTaskState<BarcodeLookupResult>> = _barcodeState.asStateFlow()

    private val _connectionTestState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val connectionTestState: StateFlow<AiTaskState<String>> = _connectionTestState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            if (db.recipeDao().count() == 0) {
                db.recipeDao().insertAllIgnore(SeedRecipes.all)
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showToast(msg: String) {
        _snackbarMessage.value = msg
    }

    // ---- Settings & Onboarding ----
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            val updated = transform(prefs.settingsFlow.first())
            prefs.saveSettings(updated)
        }
    }

    fun completeOnboarding(finalSettings: UserSettings) {
        viewModelScope.launch {
            prefs.saveSettings(finalSettings.copy(onboardingComplete = true))
            // Seed primary household profile if none exist
            if (db.householdDao().getAllOnce().isEmpty()) {
                db.householdDao().insert(
                    HouseholdProfileEntity(
                        name = "Household Lead",
                        isChild = false,
                        dietaryTagsCsv = finalSettings.dietaryTags.joinToString(", "),
                        allergensCsv = finalSettings.allergens.joinToString(", "),
                        customAllergensCsv = finalSettings.customAllergensCsv,
                        dislikedIngredientsCsv = finalSettings.dislikedIngredientsCsv,
                        calorieTarget = finalSettings.dailyCaloriesGoal,
                        proteinTargetG = finalSettings.dailyProteinGoalG
                    )
                )
            }
        }
    }

    // ---- Household Profiles ----
    fun addHouseholdProfile(profile: HouseholdProfileEntity) {
        viewModelScope.launch { db.householdDao().insert(profile) }
    }

    fun deleteHouseholdProfile(profile: HouseholdProfileEntity) {
        viewModelScope.launch { db.householdDao().delete(profile) }
    }

    // ---- Recipes ----
    fun toggleFavourite(recipe: RecipeEntity) {
        viewModelScope.launch { db.recipeDao().setFavourite(recipe.id, !recipe.isFavourite) }
    }

    fun rateRecipe(recipe: RecipeEntity, rating: Int) {
        viewModelScope.launch { db.recipeDao().setRating(recipe.id, rating.coerceIn(0, 5)) }
    }

    fun recordSwipe(recipe: RecipeEntity, state: String) {
        viewModelScope.launch {
            db.recipeDao().setSwipeState(recipe.id, state)
            if (state == "SAVED") db.recipeDao().setFavourite(recipe.id, true)
        }
    }

    fun saveCustomRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            db.recipeDao().upsert(recipe)
            _snackbarMessage.value = "Saved \"${recipe.title}\" to your recipes."
        }
    }

    fun generateAiRecipe(prompt: String, image: Bitmap? = null) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiRecipeState.value = AiTaskState.Loading
            val s = settings.value
            val profiles = householdProfiles.value
            val res = aiRepo.generateStructuredRecipe(
                userPrompt = prompt,
                householdAllergens = AllergenSafetyEngine.activeAllergens(s, profiles),
                customAllergens = AllergenSafetyEngine.activeCustomAllergens(s, profiles),
                dietaryTags = s.dietaryTags,
                equipment = s.equipment,
                ownedIngredients = kitchenItems.value.map { it.name },
                servings = (s.adultCount + s.childCount).coerceAtLeast(1),
                image = image
            )
            res.onSuccess { recipe ->
                val check = AllergenSafetyEngine.checkRecipe(recipe, s, profiles)
                if (!check.isSafe) {
                    _aiRecipeState.value = AiTaskState.Error(
                        "Safety filter blocked this generated recipe because it flagged: ${(check.conflictingAllergens + check.customConflicts).joinToString(", ")}. Try clarifying your request."
                    )
                } else {
                    db.recipeDao().upsert(recipe)
                    _aiRecipeState.value = AiTaskState.Success(recipe)
                }
            }.onFailure { err ->
                _aiRecipeState.value = AiTaskState.Error(err.localizedMessage ?: "Recipe generation failed.")
            }
        }
    }

    fun clearAiRecipeState() {
        _aiRecipeState.value = AiTaskState.Idle
    }

    // ---- Meal Planning ----
    fun setPlanningMode(mode: PlanningMode) {
        _selectedPlanningMode.value = mode
    }

    fun generateWeeklyPlan(mode: PlanningMode = _selectedPlanningMode.value) {
        viewModelScope.launch {
            val allRecipes = db.recipeDao().observeAll().first()
            val currentEntries = db.mealPlanDao().getWeekOnce(currentWeekIso)
            val locked = currentEntries.filter { it.isLocked }
            val generated = MealPlanGenerator.generateWeekPlan(
                weekIso = currentWeekIso,
                mode = mode,
                daysCount = 7,
                recipes = allRecipes,
                existingLocked = locked,
                kitchen = db.kitchenDao().getAllOnce(),
                settings = settings.value,
                profiles = db.householdDao().getAllOnce()
            )
            db.mealPlanDao().deleteUnlockedForWeek(currentWeekIso)
            val toInsert = generated.filter { !it.isLocked }
            if (toInsert.isNotEmpty()) db.mealPlanDao().insertAll(toInsert)
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Updated your week using ${mode.displayName} mode."
        }
    }

    fun addRecipeToPlan(recipe: RecipeEntity, dayIndex: Int, slot: MealSlot, servings: Int) {
        viewModelScope.launch {
            db.mealPlanDao().insert(
                MealPlanEntryEntity(
                    weekStartIso = currentWeekIso,
                    dayIndex = dayIndex,
                    mealSlot = slot.name,
                    recipeId = recipe.id,
                    servings = servings.coerceAtLeast(1)
                )
            )
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Added \"${recipe.title}\" to ${BasketFormatters.dayLabels[dayIndex]} ${slot.displayName}."
        }
    }

    fun toggleLockMeal(entry: MealPlanEntryEntity) {
        viewModelScope.launch { db.mealPlanDao().update(entry.copy(isLocked = !entry.isLocked)) }
    }

    fun moveMealToDay(entry: MealPlanEntryEntity, newDayIndex: Int) {
        viewModelScope.launch { db.mealPlanDao().update(entry.copy(dayIndex = newDayIndex.coerceIn(0, 6))) }
    }

    fun adjustMealServings(entry: MealPlanEntryEntity, delta: Int) {
        viewModelScope.launch {
            val next = (entry.servings + delta).coerceIn(1, 16)
            db.mealPlanDao().update(entry.copy(servings = next))
            syncShoppingListFromPlan()
        }
    }

    fun duplicateMeal(entry: MealPlanEntryEntity) {
        viewModelScope.launch {
            val nextDay = (entry.dayIndex + 1) % 7
            db.mealPlanDao().insert(entry.copy(id = 0, dayIndex = nextDay, isLocked = false, isCooked = false))
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Duplicated meal to ${BasketFormatters.dayLabels[nextDay]}."
        }
    }

    fun removeMealEntry(entry: MealPlanEntryEntity) {
        viewModelScope.launch {
            db.mealPlanDao().delete(entry)
            syncShoppingListFromPlan()
        }
    }

    fun swapMealWithRecipe(entry: MealPlanEntryEntity, replacement: RecipeEntity) {
        viewModelScope.launch {
            db.mealPlanDao().update(entry.copy(recipeId = replacement.id, isCooked = false))
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Swapped in \"${replacement.title}\"."
        }
    }

    fun saveCurrentPlanTemplate(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val entries = db.mealPlanDao().getWeekOnce(currentWeekIso)
            val arr = JSONArray()
            entries.forEach {
                arr.put(
                    JSONObject()
                        .put("dayIndex", it.dayIndex)
                        .put("mealSlot", it.mealSlot)
                        .put("recipeId", it.recipeId)
                        .put("servings", it.servings)
                )
            }
            db.savedPlanDao().insert(SavedMealPlanEntity(name = name.trim(), entriesJson = arr.toString()))
            _snackbarMessage.value = "Saved meal plan template \"$name\"."
        }
    }

    fun applySavedPlan(template: SavedMealPlanEntity) {
        viewModelScope.launch {
            try {
                val arr = JSONArray(template.entriesJson)
                db.mealPlanDao().deleteUnlockedForWeek(currentWeekIso)
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    MealPlanEntryEntity(
                        weekStartIso = currentWeekIso,
                        dayIndex = o.getInt("dayIndex"),
                        mealSlot = o.getString("mealSlot"),
                        recipeId = o.getString("recipeId"),
                        servings = o.optInt("servings", 2)
                    )
                }
                db.mealPlanDao().insertAll(list)
                syncShoppingListFromPlan()
                _snackbarMessage.value = "Loaded \"${template.name}\"."
            } catch (e: Exception) {
                Log.e("BasketVM", "Failed to load saved plan", e)
            }
        }
    }

    fun markRecipeCookedAndDeduct(recipe: RecipeEntity, servingsCooked: Int, planEntry: MealPlanEntryEntity? = null) {
        viewModelScope.launch {
            if (planEntry != null) {
                db.mealPlanDao().update(planEntry.copy(isCooked = true))
            }
            val scale = servingsCooked.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()
            val stock = db.kitchenDao().getAllOnce()
            var deductedCount = 0
            for (ing in recipe.parsedIngredients()) {
                val match = stock.firstOrNull {
                    it.name.contains(ing.name, true) || ing.name.contains(it.name, true)
                } ?: continue
                if (match.isStaple) continue
                val converted = UnitConverter.convert(ing.quantity * scale, ing.unit, match.unit) ?: continue
                val remaining = (match.quantity - converted).coerceAtLeast(0.0)
                if (remaining <= 0.01) {
                    db.kitchenDao().delete(match)
                } else {
                    db.kitchenDao().update(match.copy(quantity = remaining))
                }
                deductedCount++
            }
            db.wasteLogDao().insert(
                WasteLogEntity(
                    itemName = recipe.title,
                    quantityLabel = "$servingsCooked portions",
                    outcome = "USED",
                    estimatedValueGbp = recipe.estimatedCostPerServingGbp * servingsCooked
                )
            )
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Cooked! Deducted $deductedCount matching kitchen items."
        }
    }

    // ---- Shopping List ----
    fun setIncludeDeliveryFees(include: Boolean) {
        _includeDeliveryFees.value = include
    }

    fun syncShoppingListFromPlan() {
        viewModelScope.launch {
            val plan = db.mealPlanDao().getWeekOnce(currentWeekIso)
            val recs = db.recipeDao().observeAll().first().associateBy { it.id }
            val kitchen = db.kitchenDao().getAllOnce()
            val profiles = db.householdDao().getAllOnce()
            val existingByName = db.shoppingDao().getAllOnce().filter { !it.isCustom }.associateBy { it.name.lowercase() }
            val calc = IngredientCalculatorEngine.calculateShoppingList(plan, recs, kitchen, settings.value, profiles)
            db.shoppingDao().clearGeneratedItems()
            val merged = calc.items.map { fresh ->
                val prev = existingByName[fresh.name.lowercase()]
                if (prev != null) fresh.copy(isChecked = prev.isChecked, userOverridePriceGbp = prev.userOverridePriceGbp)
                else fresh
            }
            if (merged.isNotEmpty()) db.shoppingDao().insertAll(merged)
        }
    }

    fun toggleShoppingChecked(item: ShoppingItemEntity) {
        viewModelScope.launch { db.shoppingDao().update(item.copy(isChecked = !item.isChecked)) }
    }

    fun toggleShoppingOwned(item: ShoppingItemEntity) {
        viewModelScope.launch { db.shoppingDao().update(item.copy(isMarkedOwned = !item.isMarkedOwned)) }
    }

    fun updateShoppingPackCount(item: ShoppingItemEntity, delta: Int) {
        viewModelScope.launch {
            val next = (item.packCount + delta).coerceAtLeast(1)
            db.shoppingDao().update(item.copy(packCount = next))
        }
    }

    fun updateShoppingBrandOrPrice(item: ShoppingItemEntity, brandLabel: String, overridePrice: Double?) {
        viewModelScope.launch {
            db.shoppingDao().update(
                item.copy(
                    selectedBrandLabel = brandLabel,
                    userOverridePriceGbp = overridePrice,
                    priceSource = if (overridePrice != null) "USER_ENTERED" else "REFERENCE_ESTIMATE"
                )
            )
        }
    }

    fun addCustomShoppingItem(name: String, dept: String, qty: Double, unit: String, priceGbp: Double?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val store = UkSupermarket.fromId(settings.value.primarySupermarketId)
            val est = priceGbp ?: IngredientCalculatorEngine.estimatePackFor(name, unit, store).basePackPriceGbp
            db.shoppingDao().insert(
                ShoppingItemEntity(
                    name = name.trim(),
                    department = dept,
                    requiredQty = qty,
                    unit = unit,
                    toBuyQty = qty,
                    packCount = 1,
                    packSizeLabel = "${UnitConverter.formatQty(qty, unit)}",
                    estimatedPackPriceGbp = est,
                    userOverridePriceGbp = priceGbp,
                    selectedSupermarketId = store.id,
                    isCustom = true,
                    priceSource = if (priceGbp != null) "USER_ENTERED" else "REFERENCE_ESTIMATE",
                    allergenWarning = AllergenSafetyEngine.checkIngredientName(name, settings.value, householdProfiles.value)
                )
            )
        }
    }

    fun deleteShoppingItem(item: ShoppingItemEntity) {
        viewModelScope.launch { db.shoppingDao().delete(item) }
    }

    // ---- Kitchen Inventory ----
    fun addKitchenItem(item: KitchenItemEntity) {
        viewModelScope.launch {
            db.kitchenDao().insert(item)
            syncShoppingListFromPlan()
        }
    }

    fun adjustKitchenQty(item: KitchenItemEntity, delta: Double) {
        viewModelScope.launch {
            val next = (item.quantity + delta).coerceAtLeast(0.0)
            if (next <= 0.0) {
                db.kitchenDao().delete(item)
            } else {
                db.kitchenDao().update(item.copy(quantity = next))
            }
            syncShoppingListFromPlan()
        }
    }

    fun toggleStaple(item: KitchenItemEntity) {
        viewModelScope.launch {
            db.kitchenDao().update(item.copy(isStaple = !item.isStaple))
            syncShoppingListFromPlan()
        }
    }

    fun deleteKitchenItem(item: KitchenItemEntity, wasDiscarded: Boolean) {
        viewModelScope.launch {
            db.kitchenDao().delete(item)
            db.wasteLogDao().insert(
                WasteLogEntity(
                    itemName = item.name,
                    quantityLabel = UnitConverter.formatQty(item.quantity, item.unit),
                    outcome = if (wasDiscarded) "DISCARDED" else "USED",
                    estimatedValueGbp = item.purchasePriceGbp ?: 1.25
                )
            )
            syncShoppingListFromPlan()
        }
    }

    fun quickAddStarterPantry() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val starters = listOf(
                KitchenItemEntity(name = "Olive oil", quantity = 500.0, unit = "ml", location = "OILS_CONDIMENTS", isStaple = true, expiryDateMs = now + TimeUnit.DAYS.toMillis(180), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Basmati rice", quantity = 500.0, unit = "g", location = "CUPBOARDS", expiryDateMs = now + TimeUnit.DAYS.toMillis(240), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Chopped tomatoes", quantity = 800.0, unit = "g", location = "CUPBOARDS", expiryDateMs = now + TimeUnit.DAYS.toMillis(300), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Baby spinach", quantity = 120.0, unit = "g", location = "FRIDGE", expiryDateMs = now + TimeUnit.DAYS.toMillis(2), expiryType = "USE_BY"),
                KitchenItemEntity(name = "Eggs", quantity = 6.0, unit = "each", location = "FRIDGE", expiryDateMs = now + TimeUnit.DAYS.toMillis(9), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Frozen peas", quantity = 450.0, unit = "g", location = "FREEZER", expiryDateMs = now + TimeUnit.DAYS.toMillis(150), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Garlic cloves", quantity = 6.0, unit = "each", location = "CUPBOARDS", expiryDateMs = now + TimeUnit.DAYS.toMillis(14), expiryType = "BEST_BEFORE"),
                KitchenItemEntity(name = "Smoked paprika", quantity = 35.0, unit = "g", location = "HERBS_SPICES", isStaple = true)
            )
            db.kitchenDao().insertAll(starters)
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Added common UK kitchen staples."
        }
    }

    // ---- Barcode Lookup (Real Open Food Facts API) ----
    fun lookupBarcode(barcode: String) {
        val clean = barcode.trim()
        if (clean.length < 6) {
            _barcodeState.value = AiTaskState.Error("Enter a valid barcode number (EAN/UPC).")
            return
        }
        viewModelScope.launch {
            _barcodeState.value = AiTaskState.Loading
            try {
                val res = OpenFoodFactsClient.api.getProduct(clean)
                val p = res.product
                if (res.status == 1 && p != null && !p.productName.isNullOrBlank()) {
                    _barcodeState.value = AiTaskState.Success(
                        BarcodeLookupResult(
                            barcode = clean,
                            name = p.productName,
                            brand = p.brands.orEmpty(),
                            quantityText = p.quantity.orEmpty(),
                            allergens = p.allergensTags.orEmpty().joinToString(", ") { it.removePrefix("en:") }
                        )
                    )
                } else {
                    _barcodeState.value = AiTaskState.Error("Product not found in Open Food Facts database. Add manually below.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _barcodeState.value = AiTaskState.Error("Lookup failed: ${e.localizedMessage ?: "Check internet connection"}")
            }
        }
    }

    fun clearBarcodeState() {
        _barcodeState.value = AiTaskState.Idle
    }

    // ---- Receipt Scanning (Gemini Vision) ----
    fun scanReceiptImage(bitmap: Bitmap) {
        viewModelScope.launch {
            _receiptScanState.value = AiTaskState.Loading
            val res = aiRepo.scanReceipt(bitmap)
            res.onSuccess { _receiptScanState.value = AiTaskState.Success(it) }
                .onFailure { _receiptScanState.value = AiTaskState.Error(it.localizedMessage ?: "Receipt scan failed.") }
        }
    }

    fun commitReviewedReceipt(result: ParsedReceiptResult, addToKitchen: Boolean) {
        viewModelScope.launch {
            val matchedStore = UkSupermarket.entries.firstOrNull {
                result.supermarketName.contains(it.displayName, ignoreCase = true) ||
                    result.supermarketName.contains(it.name, ignoreCase = true)
            } ?: UkSupermarket.fromId(settings.value.primarySupermarketId)

            val catTotals = mutableMapOf<String, Double>()
            result.items.forEach { line ->
                catTotals[line.department] = (catTotals[line.department] ?: 0.0) + line.priceGbp
                if (addToKitchen) {
                    val loc = when (line.department) {
                        "MEAT_FISH", "DAIRY_EGGS", "PRODUCE" -> "FRIDGE"
                        "FROZEN" -> "FREEZER"
                        "HERBS_SPICES" -> "HERBS_SPICES"
                        else -> "CUPBOARDS"
                    }
                    db.kitchenDao().insert(
                        KitchenItemEntity(
                            name = line.name,
                            quantity = line.quantity,
                            unit = line.unit,
                            location = loc,
                            purchasePriceGbp = line.priceGbp
                        )
                    )
                }
            }
            db.spendDao().insert(
                SpendRecordEntity(
                    supermarketId = matchedStore.id,
                    totalAmountGbp = result.totalAmountGbp,
                    discountAmountGbp = result.discountAmountGbp,
                    itemCount = result.items.size,
                    categoryBreakdown = catTotals.entries.joinToString(",") { "${it.key}:${String.format(java.util.Locale.UK, "%.2f", it.value)}" },
                    source = "RECEIPT_SCAN",
                    note = "Scanned from ${result.supermarketName}"
                )
            )
            _receiptScanState.value = AiTaskState.Idle
            syncShoppingListFromPlan()
            _snackbarMessage.value = "Recorded ${BasketFormatters.gbp(result.totalAmountGbp)} spend & updated My Kitchen."
        }
    }

    fun clearReceiptState() {
        _receiptScanState.value = AiTaskState.Idle
    }

    fun recordManualSpend(supermarketId: String, amountGbp: Double, note: String) {
        viewModelScope.launch {
            db.spendDao().insert(
                SpendRecordEntity(
                    supermarketId = supermarketId,
                    totalAmountGbp = amountGbp,
                    source = "MANUAL",
                    note = note
                )
            )
            _snackbarMessage.value = "Logged ${BasketFormatters.gbp(amountGbp)} spending."
        }
    }

    // ---- AI Chef ----
    fun sendChefMessage(userText: String, image: Bitmap? = null) {
        if (userText.isBlank()) return
        viewModelScope.launch {
            db.chefMessageDao().insert(ChefMessageEntity(role = "user", text = userText.trim()))
            _chefStreamState.value = AiTaskState.Loading

            val s = settings.value
            val profiles = householdProfiles.value
            val invSummary = kitchenItems.value.take(25).joinToString(", ") {
                "${it.name} (${UnitConverter.formatQty(it.quantity, it.unit)})"
            }.ifBlank { "Empty" }
            val planSummary = mealPlan.value.take(10).mapNotNull { entry ->
                recipes.value.firstOrNull { it.id == entry.recipeId }?.let { "${BasketFormatters.dayLabels[entry.dayIndex]}: ${it.title}" }
            }.joinToString("; ").ifBlank { "None planned" }
            val ctx = """
                Household: ${s.adultCount} adults, ${s.childCount} children. Weekly budget: £${s.weeklyBudgetGbp}.
                Primary supermarket: ${UkSupermarket.fromId(s.primarySupermarketId).displayName}.
                Mandatory Allergies (NEVER violate): ${AllergenSafetyEngine.activeAllergens(s, profiles).ifEmpty { setOf("None") }.joinToString(", ")}.
                Custom allergens: ${AllergenSafetyEngine.activeCustomAllergens(s, profiles).ifEmpty { setOf("None") }.joinToString(", ")}.
                Dietary preferences: ${s.dietaryTags.ifEmpty { setOf("None") }.joinToString(", ")}.
                Equipment: ${s.equipment.joinToString(", ")}.
                Current kitchen inventory: $invSummary.
                Current week meal plan: $planSummary.
                Give concise, practical, warm UK culinary guidance. Use metric units and °C. Always remind about packaging checks for allergies. Never judge food safety from a photo alone.
            """.trimIndent()

            val history = chefMessages.value.map { it.role to it.text }
            val res = aiRepo.streamChefReply(
                systemContext = ctx,
                history = history,
                userMessage = userText.trim(),
                attachedImage = image,
                onPartial = { partial -> _chefStreamState.value = AiTaskState.Streaming(partial) }
            )
            res.onSuccess { reply ->
                db.chefMessageDao().insert(ChefMessageEntity(role = "model", text = reply))
                _chefStreamState.value = AiTaskState.Idle
            }.onFailure { err ->
                _chefStreamState.value = AiTaskState.Error(err.localizedMessage ?: "AI Chef failed to reply.")
            }
        }
    }

    fun clearChefHistory() {
        viewModelScope.launch {
            db.chefMessageDao().clearAll()
            _chefStreamState.value = AiTaskState.Idle
        }
    }

    fun testAiConnection() {
        viewModelScope.launch {
            _connectionTestState.value = AiTaskState.Loading
            val res = aiRepo.testConnection()
            res.onSuccess { _connectionTestState.value = AiTaskState.Success(it) }
                .onFailure { _connectionTestState.value = AiTaskState.Error(it.localizedMessage ?: "Connection failed.") }
        }
    }

    fun exportAllDataJson(): String {
        val root = JSONObject()
        root.put("exportedAt", System.currentTimeMillis())
        root.put("supermarket", settings.value.primarySupermarketId)
        root.put("weeklyBudgetGbp", settings.value.weeklyBudgetGbp)
        root.put("kitchenCount", kitchenItems.value.size)
        val kArr = JSONArray()
        kitchenItems.value.forEach {
            kArr.put(JSONObject().put("name", it.name).put("qty", it.quantity).put("unit", it.unit).put("location", it.location))
        }
        root.put("kitchen", kArr)
        val spArr = JSONArray()
        spendRecords.value.forEach {
            spArr.put(JSONObject().put("store", it.supermarketId).put("totalGbp", it.totalAmountGbp).put("dateMs", it.dateMs))
        }
        root.put("spendRecords", spArr)
        return root.toString(2)
    }

    fun resetAllUserData() {
        viewModelScope.launch {
            db.kitchenDao().clearAll()
            db.mealPlanDao().clearAll()
            db.shoppingDao().clearAll()
            db.householdDao().clearAll()
            db.spendDao().clearAll()
            db.wasteLogDao().clearAll()
            db.savedPlanDao().clearAll()
            db.chefMessageDao().clearAll()
            prefs.clearAll()
            _snackbarMessage.value = "All personal data cleared."
        }
    }
}
