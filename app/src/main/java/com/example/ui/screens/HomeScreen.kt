package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.SpendRecordEntity
import com.example.data.local.UserSettings
import com.example.data.model.MealSlot
import com.example.data.model.UkSupermarket
import com.example.domain.AllergenSafetyEngine
import com.example.domain.BasketCalculationSummary
import com.example.domain.MealPlanGenerator
import com.example.ui.components.EditorialRecipeCard
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExpiring
import com.example.util.BasketFormatters
import java.util.Calendar
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: UserSettings,
    recipes: List<RecipeEntity>,
    mealPlan: List<MealPlanEntryEntity>,
    kitchen: List<KitchenItemEntity>,
    shopping: List<ShoppingItemEntity>,
    spendRecords: List<SpendRecordEntity>,
    profiles: List<HouseholdProfileEntity>,
    basketSummary: BasketCalculationSummary,
    onRecipeClick: (RecipeEntity) -> Unit,
    onToggleFavourite: (RecipeEntity) -> Unit,
    onOpenAiChef: () -> Unit,
    onOpenProfile: () -> Unit,
    onNavigateTab: (String) -> Unit,
    onGeneratePlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEmergencySheet by remember { mutableStateOf(false) }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    val todayIdx = remember { BasketFormatters.todayDayIndex() }
    val recipesById = remember(recipes) { recipes.associateBy { it.id } }
    val todayMeals = remember(mealPlan, todayIdx) {
        mealPlan.filter { it.dayIndex == todayIdx }
    }

    // Expiring items within 4 days
    val expiringSoon = remember(kitchen) {
        kitchen.filter { item ->
            val exp = item.expiryDateMs ?: return@filter false
            BasketFormatters.daysUntil(exp) in -2..4
        }.sortedBy { it.expiryDateMs }
    }

    // Actual spending in last 7 days
    val weekSpend = remember(spendRecords) {
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        spendRecords.filter { it.dateMs >= cutoff }.sumOf { it.totalAmountGbp }
    }
    val plannedCost = basketSummary.checkoutCostGbp
    val budget = settings.weeklyBudgetGbp.coerceAtLeast(1.0)
    val remaining = (budget - weekSpend.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    val budgetRatio = (weekSpend / budget).toFloat().coerceIn(0f, 1f)

    // Shopping progress
    val toBuyTotal = shopping.count { !it.isMarkedOwned }
    val checkedCount = shopping.count { !it.isMarkedOwned && it.isChecked }

    // Safe recommended recipes
    val recommended = remember(recipes, settings, profiles) {
        recipes.filter { AllergenSafetyEngine.checkRecipe(it, settings, profiles).isSafe && it.swipeState != "DISLIKED" }
            .sortedByDescending {
                var s = 0
                if (it.isFavourite || it.swipeState == "LIKED") s += 10
                if (settings.favouriteCuisines.any { c -> it.cuisine.equals(c, true) }) s += 5
                s
            }
            .take(8)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial hero header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.img_hero_banner),
                    contentDescription = "Basket kitchen table",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF0E261C).copy(alpha = 0.35f),
                                    Color(0xFF0E261C).copy(alpha = 0.65f),
                                    Color(0xFF0E261C).copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Basket",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFFFAF6F0)
                    )
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_profile_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = "Profile & settings", tint = Color(0xFFFAF6F0))
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "$greeting • ${BasketFormatters.dayFullLabels[todayIdx]}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCFE0D5)
                    )
                    Text(
                        if (todayMeals.isNotEmpty()) "Dinner is sorted tonight." else "Ready to plan your week?",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color(0xFFFAF6F0)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = Color(0xFF84B59F).copy(alpha = 0.28f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color(0xFFDCE7E0).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(onClick = onOpenAiChef)
                                .testTag("home_ai_chef_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFAF6F0), modifier = Modifier.size(16.dp))
                                Text("Ask AI Chef", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFAF6F0))
                            }
                        }
                        Surface(
                            color = Color(0xFFB85D3B).copy(alpha = 0.85f),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { showEmergencySheet = true }
                                .testTag("home_emergency_dinner_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Emergency Dinner", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Weekly budget & shopping snapshot card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    val arcColor = if (budgetRatio > 0.9f) StatusDanger else MaterialTheme.colorScheme.primary
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = 360f * budgetRatio,
                                useCenter = false,
                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${(budgetRatio * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Weekly Grocery Budget", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${BasketFormatters.gbp(remaining)} left",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Budget ${BasketFormatters.gbp(budget)} • Est. basket ${BasketFormatters.gbp(plannedCost)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Primary: ${UkSupermarket.fromId(settings.primarySupermarketId).displayName} • Recorded spend: ${BasketFormatters.gbp(weekSpend)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Expiring ingredients alert (only when real items are expiring!)
        if (expiringSoon.isNotEmpty()) {
            item {
                val pastUseBy = expiringSoon.any {
                    it.expiryType == "USE_BY" && (it.expiryDateMs?.let { ms -> BasketFormatters.daysUntil(ms) < 0 } == true)
                }
                Surface(
                    color = if (pastUseBy) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onNavigateTab("kitchen") }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (pastUseBy) StatusDanger else StatusExpiring
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (pastUseBy) "Check past Use-By item(s) safely" else "${expiringSoon.size} ingredient(s) approaching expiry",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                expiringSoon.take(3).joinToString(" • ") {
                                    val d = it.expiryDateMs?.let(BasketFormatters::daysUntil) ?: 0
                                    val label = when {
                                        d < 0 -> "${it.name} (past ${it.expiryType.replace('_', '-').lowercase()})"
                                        d == 0L -> "${it.name} (today)"
                                        else -> "${it.name} (${d}d)"
                                    }
                                    label
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Text("View", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Quick action tiles
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionCard(
                    icon = Icons.Rounded.ShoppingBasket,
                    title = "Shopping",
                    subtitle = if (toBuyTotal > 0) "$checkedCount/$toBuyTotal ticked" else "List ready",
                    progress = if (toBuyTotal > 0) checkedCount.toFloat() / toBuyTotal else null,
                    onClick = { onNavigateTab("shopping") },
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    icon = Icons.Rounded.Kitchen,
                    title = "My Kitchen",
                    subtitle = if (kitchen.isEmpty()) "Add items" else "${kitchen.size} tracked",
                    progress = null,
                    onClick = { onNavigateTab("kitchen") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Today's planned meals
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Today's Meals",
                    actionLabel = "Full week",
                    onActionClick = { onNavigateTab("plan") }
                )
                if (todayMeals.isEmpty()) {
                    EmptyStateBanner(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No meals planned for today",
                        description = "Generate a personalised UK week tailored to your budget, equipment, and household allergies.",
                        action = {
                            Button(onClick = onGeneratePlan, modifier = Modifier.testTag("home_generate_week_btn")) {
                                Text("Generate My Week")
                            }
                        }
                    )
                } else {
                    todayMeals.forEach { entry ->
                        val recipe = recipesById[entry.recipeId] ?: return@forEach
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRecipeClick(recipe) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(BasketFormatters.recipeDrawableRes(recipe.imageKey)),
                                    contentDescription = recipe.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        MealSlot.entries.firstOrNull { it.name == entry.mealSlot }?.displayName ?: entry.mealSlot,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(recipe.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${recipe.totalMinutes} min • ${entry.servings} servings • ${BasketFormatters.gbp(recipe.estimatedCostPerServingGbp)}/p", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Recommended recipes horizontal carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Picked for Your Kitchen",
                    subtitle = "Checked against household allergy settings",
                    actionLabel = "Discover",
                    onActionClick = { onNavigateTab("discover") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recommended, key = { it.id }) { recipe ->
                        EditorialRecipeCard(
                            recipe = recipe,
                            onClick = { onRecipeClick(recipe) },
                            onToggleFavourite = { onToggleFavourite(recipe) },
                            modifier = Modifier.width(246.dp)
                        )
                    }
                }
            }
        }
    }

    if (showEmergencySheet) {
        val quickPicks = remember(recipes, kitchen, settings, profiles) {
            MealPlanGenerator.emergencyDinnerSuggestions(recipes, kitchen, settings, profiles)
        }
        ModalBottomSheet(onDismissRequest = { showEmergencySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Emergency Dinner", style = MaterialTheme.typography.headlineMedium)
                Text("Fastest allergy-safe meals using the most ingredients you already own.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                quickPicks.forEach { (recipe, pct) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showEmergencySheet = false
                                onRecipeClick(recipe)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(BasketFormatters.recipeDrawableRes(recipe.imageKey)),
                                contentDescription = recipe.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(recipe.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${recipe.totalMinutes} min • $pct% owned in My Kitchen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            TextButton(onClick = {
                                showEmergencySheet = false
                                onRecipeClick(recipe)
                            }) { Text("Cook") }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}
