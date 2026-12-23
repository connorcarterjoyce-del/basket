package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.local.RecipeEntity
import com.example.ui.BasketViewModel
import com.example.ui.screens.AiChefBottomSheet
import com.example.ui.screens.CookingModeScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KitchenScreen
import com.example.ui.screens.MealPlanScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.ShoppingScreen
import com.example.ui.theme.BasketTheme

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab("discover", "Discover", Icons.Rounded.Explore, Icons.Outlined.Explore),
    NavTab("plan", "Meal Plan", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavTab("shopping", "Shopping", Icons.Rounded.ShoppingBasket, Icons.Outlined.ShoppingBasket),
    NavTab("kitchen", "Kitchen", Icons.Rounded.Kitchen, Icons.Outlined.Kitchen)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: BasketViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> isSystemInDarkTheme()
            }
            BasketTheme(darkTheme = darkTheme) {
                BasketAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun BasketAppRoot(viewModel: BasketViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val kitchen by viewModel.kitchenItems.collectAsStateWithLifecycle()
    val mealPlan by viewModel.mealPlan.collectAsStateWithLifecycle()
    val shopping by viewModel.shoppingItems.collectAsStateWithLifecycle()
    val profiles by viewModel.householdProfiles.collectAsStateWithLifecycle()
    val spendRecords by viewModel.spendRecords.collectAsStateWithLifecycle()
    val wasteLogs by viewModel.wasteLogs.collectAsStateWithLifecycle()
    val savedPlans by viewModel.savedPlans.collectAsStateWithLifecycle()
    val chefMessages by viewModel.chefMessages.collectAsStateWithLifecycle()
    val basketSummary by viewModel.basketSummary.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedPlanningMode.collectAsStateWithLifecycle()
    val includeDelivery by viewModel.includeDeliveryFees.collectAsStateWithLifecycle()
    val comparisons by viewModel.supermarketComparisons.collectAsStateWithLifecycle()
    val aiRecipeState by viewModel.aiRecipeState.collectAsStateWithLifecycle()
    val chefStreamState by viewModel.chefStreamState.collectAsStateWithLifecycle()
    val receiptState by viewModel.receiptScanState.collectAsStateWithLifecycle()
    val barcodeState by viewModel.barcodeState.collectAsStateWithLifecycle()
    val connState by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("home") }
    var openRecipe by remember { mutableStateOf<RecipeEntity?>(null) }
    var cookingRecipe by remember { mutableStateOf<RecipeEntity?>(null) }
    var cookingServings by remember { mutableIntStateOf(2) }
    var showProfile by remember { mutableStateOf(false) }
    var showAiChef by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    if (!settings.onboardingComplete) {
        OnboardingScreen(
            initialSettings = settings,
            onFinish = { viewModel.completeOnboarding(it) }
        )
        return
    }

    // Keep openRecipe reactive if favourited/rated
    val activeRecipe = openRecipe?.let { sel -> recipes.firstOrNull { it.id == sel.id } ?: sel }
    if (cookingRecipe != null) {
        val activeCook = recipes.firstOrNull { it.id == cookingRecipe!!.id } ?: cookingRecipe!!
        CookingModeScreen(
            recipe = activeCook,
            servings = cookingServings,
            onExit = { cookingRecipe = null },
            onMarkCooked = {
                val matchingEntry = mealPlan.firstOrNull { it.recipeId == activeCook.id && !it.isCooked }
                viewModel.markRecipeCookedAndDeduct(activeCook, cookingServings, matchingEntry)
                cookingRecipe = null
            }
        )
        return
    }

    if (activeRecipe != null) {
        RecipeDetailScreen(
            recipe = activeRecipe,
            kitchen = kitchen,
            settings = settings,
            profiles = profiles,
            onBack = { openRecipe = null },
            onToggleFavourite = { viewModel.toggleFavourite(activeRecipe) },
            onRate = { viewModel.rateRecipe(activeRecipe, it) },
            onAddToPlan = { day, slot, serv -> viewModel.addRecipeToPlan(activeRecipe, day, slot, serv) },
            onStartCooking = { serv ->
                cookingServings = serv
                cookingRecipe = activeRecipe
            }
        )
        return
    }

    if (showProfile) {
        ProfileScreen(
            settings = settings,
            profiles = profiles,
            spendRecords = spendRecords,
            wasteLogs = wasteLogs,
            connectionTestState = connState,
            onBack = { showProfile = false },
            onUpdateSettings = viewModel::updateSettings,
            onAddProfile = viewModel::addHouseholdProfile,
            onDeleteProfile = viewModel::deleteHouseholdProfile,
            onRecordManualSpend = viewModel::recordManualSpend,
            onTestAiConnection = viewModel::testAiConnection,
            onExportJson = viewModel::exportAllDataJson,
            onClearAllData = {
                showProfile = false
                viewModel.resetAllUserData()
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        mainTabs.forEach { tab ->
                            val selected = currentTab == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab.route },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab != "home") {
                    FloatingActionButton(
                        onClick = { showAiChef = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_ai_chef")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Open AI Chef")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentTab == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab.route },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        "home" -> HomeScreen(
                            settings = settings,
                            recipes = recipes,
                            mealPlan = mealPlan,
                            kitchen = kitchen,
                            shopping = shopping,
                            spendRecords = spendRecords,
                            profiles = profiles,
                            basketSummary = basketSummary,
                            onRecipeClick = { openRecipe = it },
                            onToggleFavourite = viewModel::toggleFavourite,
                            onOpenAiChef = { showAiChef = true },
                            onOpenProfile = { showProfile = true },
                            onNavigateTab = { currentTab = it },
                            onGeneratePlan = {
                                viewModel.generateWeeklyPlan()
                                currentTab = "plan"
                            }
                        )

                        "discover" -> DiscoverScreen(
                            settings = settings,
                            recipes = recipes,
                            kitchen = kitchen,
                            profiles = profiles,
                            aiRecipeState = aiRecipeState,
                            onRecipeClick = { openRecipe = it },
                            onToggleFavourite = viewModel::toggleFavourite,
                            onSwipeRecipe = viewModel::recordSwipe,
                            onGenerateAiRecipe = { viewModel.generateAiRecipe(it) },
                            onClearAiRecipe = viewModel::clearAiRecipeState,
                            onSaveCustomRecipe = viewModel::saveCustomRecipe
                        )

                        "plan" -> MealPlanScreen(
                            settings = settings,
                            recipes = recipes,
                            entries = mealPlan,
                            savedPlans = savedPlans,
                            selectedMode = selectedMode,
                            basketSummary = basketSummary,
                            onSelectMode = viewModel::setPlanningMode,
                            onGenerateWeek = viewModel::generateWeeklyPlan,
                            onRecipeClick = { openRecipe = it },
                            onToggleLock = viewModel::toggleLockMeal,
                            onMoveToDay = viewModel::moveMealToDay,
                            onAdjustServings = viewModel::adjustMealServings,
                            onDuplicate = viewModel::duplicateMeal,
                            onRemove = viewModel::removeMealEntry,
                            onSwapMeal = viewModel::swapMealWithRecipe,
                            onAddMeal = viewModel::addRecipeToPlan,
                            onSaveTemplate = viewModel::saveCurrentPlanTemplate,
                            onLoadTemplate = viewModel::applySavedPlan
                        )

                        "shopping" -> ShoppingScreen(
                            settings = settings,
                            items = shopping,
                            basketSummary = basketSummary,
                            comparisons = comparisons,
                            includeDeliveryFees = includeDelivery,
                            receiptState = receiptState,
                            onToggleDeliveryFees = viewModel::setIncludeDeliveryFees,
                            onToggleChecked = viewModel::toggleShoppingChecked,
                            onToggleOwned = viewModel::toggleShoppingOwned,
                            onUpdatePackCount = viewModel::updateShoppingPackCount,
                            onUpdateBrandPrice = viewModel::updateShoppingBrandOrPrice,
                            onAddCustomItem = viewModel::addCustomShoppingItem,
                            onDeleteItem = viewModel::deleteShoppingItem,
                            onSelectPrimaryStore = { id ->
                                viewModel.updateSettings { it.copy(primarySupermarketId = id) }
                                viewModel.syncShoppingListFromPlan()
                            },
                            onToggleOfflineMode = { on -> viewModel.updateSettings { it.copy(offlineShoppingMode = on) } },
                            onScanReceipt = viewModel::scanReceiptImage,
                            onCommitReceipt = viewModel::commitReviewedReceipt,
                            onClearReceiptState = viewModel::clearReceiptState,
                            onSyncFromPlan = viewModel::syncShoppingListFromPlan
                        )

                        "kitchen" -> KitchenScreen(
                            items = kitchen,
                            barcodeState = barcodeState,
                            onAddItem = viewModel::addKitchenItem,
                            onAdjustQty = viewModel::adjustKitchenQty,
                            onToggleStaple = viewModel::toggleStaple,
                            onDeleteItem = viewModel::deleteKitchenItem,
                            onQuickAddStarter = viewModel::quickAddStarterPantry,
                            onLookupBarcode = viewModel::lookupBarcode,
                            onClearBarcode = viewModel::clearBarcodeState,
                            onAskChefLeftovers = {
                                showAiChef = true
                                viewModel.sendChefMessage("Suggest quick UK dinners using my ingredients that expire soon.")
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAiChef) {
        AiChefBottomSheet(
            messages = chefMessages,
            streamState = chefStreamState,
            onSend = viewModel::sendChefMessage,
            onClear = viewModel::clearChefHistory,
            onDismiss = { showAiChef = false }
        )
    }
}
