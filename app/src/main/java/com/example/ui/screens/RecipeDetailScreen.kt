package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.UserSettings
import com.example.data.model.MealSlot
import com.example.domain.AllergenSafetyEngine
import com.example.domain.UnitConverter
import com.example.ui.components.MetricPill
import com.example.ui.components.StatusChip
import com.example.ui.theme.GoldRating
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusFresh
import com.example.util.BasketFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    recipe: RecipeEntity,
    kitchen: List<KitchenItemEntity>,
    settings: UserSettings,
    profiles: List<HouseholdProfileEntity>,
    onBack: () -> Unit,
    onToggleFavourite: () -> Unit,
    onRate: (Int) -> Unit,
    onAddToPlan: (Int, MealSlot, Int) -> Unit,
    onStartCooking: (Int) -> Unit
) {
    BackHandler { onBack() }

    var servings by remember(recipe.id) { mutableIntStateOf(recipe.servings) }
    var showWholeRecipeNutrition by remember { mutableStateOf(false) }
    var showPlanPicker by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableIntStateOf(BasketFormatters.todayDayIndex()) }
    var selectedSlot by remember { mutableStateOf(MealSlot.entries.firstOrNull { it.name == recipe.mealSlot } ?: MealSlot.DINNER) }

    val scale = servings.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()
    val allergenCheck = remember(recipe, settings, profiles) {
        AllergenSafetyEngine.checkRecipe(recipe, settings, profiles)
    }
    val ownedNames = remember(kitchen) { kitchen.map { it.name.lowercase() } }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 104.dp)
            ) {
                // Hero photo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                ) {
                    Image(
                        painter = painterResource(BasketFormatters.recipeDrawableRes(recipe.imageKey)),
                        contentDescription = recipe.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("recipe_back_btn")) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                        }
                        IconButton(onClick = onToggleFavourite, modifier = Modifier.testTag("recipe_fav_btn")) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (recipe.isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favourite",
                                    tint = if (recipe.isFavourite) Color(0xFFFFB4A2) else Color.White
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(label = recipe.cuisine, bg = Color.White.copy(alpha = 0.22f), fg = Color.White)
                            StatusChip(label = recipe.difficulty, bg = Color.White.copy(alpha = 0.22f), fg = Color.White)
                            if (recipe.isAiGenerated) {
                                StatusChip(label = "AI Created", icon = Icons.Rounded.AutoAwesome, bg = MaterialTheme.colorScheme.primary, fg = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        Text(recipe.title, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(recipe.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    // Allergy safety panel
                    Surface(
                        color = if (allergenCheck.isSafe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                if (allergenCheck.isSafe) Icons.Rounded.Shield else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = if (allergenCheck.isSafe) StatusFresh else StatusDanger
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (allergenCheck.isSafe) "Matches household allergen filters"
                                    else "Allergen Alert: ${(allergenCheck.conflictingAllergens + allergenCheck.customConflicts).joinToString(", ")}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (allergenCheck.isSafe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    allergenCheck.verificationNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (allergenCheck.isSafe) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Key meta pills
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricPill("Prep", "${recipe.prepMinutes}m", modifier = Modifier.weight(1f))
                        MetricPill("Cook", "${recipe.cookMinutes}m", modifier = Modifier.weight(1f))
                        MetricPill("Est./serving", BasketFormatters.gbp(recipe.estimatedCostPerServingGbp), modifier = Modifier.weight(1.2f))
                    }

                    // Servings scaler
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Servings", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { servings = (servings - 1).coerceAtLeast(1) }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Fewer servings")
                                }
                                Text("$servings", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { servings = (servings + 1).coerceAtMost(16) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "More servings")
                                }
                            }
                        }
                    }

                    // Ingredients list with kitchen ownership indicators
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ingredients", style = MaterialTheme.typography.headlineSmall)
                        recipe.parsedIngredients().forEach { ing ->
                            val isOwned = ownedNames.any { it.contains(ing.name.lowercase()) || ing.name.lowercase().contains(it) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isOwned) StatusFresh else MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(ing.name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge)
                                    if (isOwned) {
                                        Text("in kitchen", style = MaterialTheme.typography.labelSmall, color = StatusFresh)
                                    }
                                }
                                Text(
                                    UnitConverter.formatQty(ing.quantity * scale, ing.unit),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Steps
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Method", style = MaterialTheme.typography.headlineSmall)
                        recipe.parsedSteps().forEachIndexed { idx, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${idx + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Nutrition breakdown (per serving / whole recipe)
                    if (recipe.caloriesPerServing > 0) {
                        val mult = if (showWholeRecipeNutrition) servings.toDouble() else 1.0
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Estimated Nutrition", style = MaterialTheme.typography.titleMedium)
                                    FilterChip(
                                        selected = showWholeRecipeNutrition,
                                        onClick = { showWholeRecipeNutrition = !showWholeRecipeNutrition },
                                        label = { Text(if (showWholeRecipeNutrition) "Whole recipe" else "Per serving") }
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NutritionItem("Energy", "${(recipe.caloriesPerServing * mult).toInt()} kcal")
                                    NutritionItem("Protein", "${String.format(java.util.Locale.UK, "%.1f", recipe.proteinG * mult)}g")
                                    NutritionItem("Carbs", "${String.format(java.util.Locale.UK, "%.1f", recipe.carbsG * mult)}g")
                                    NutritionItem("Fat", "${String.format(java.util.Locale.UK, "%.1f", recipe.fatG * mult)}g")
                                    NutritionItem("Sat Fat", "${String.format(java.util.Locale.UK, "%.1f", recipe.satFatG * mult)}g")
                                    NutritionItem("Fibre", "${String.format(java.util.Locale.UK, "%.1f", recipe.fibreG * mult)}g")
                                    NutritionItem("Sugar", "${String.format(java.util.Locale.UK, "%.1f", recipe.sugarG * mult)}g")
                                    NutritionItem("Salt", "${String.format(java.util.Locale.UK, "%.1f", recipe.saltG * mult)}g")
                                }
                                Text("Estimated values only — not lab-verified.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Substitutions, storage, reheating, food safety
                    InfoCard("Substitutions", recipe.substitutionsText)
                    InfoCard("Storage & Reheating", "${recipe.storageGuidance}\n\n${recipe.reheatingGuidance}")
                    InfoCard("UK Food Safety", recipe.foodSafetyNote)

                    // Rating stars
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Your rating:", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(6.dp))
                        (1..5).forEach { star ->
                            IconButton(onClick = { onRate(star) }) {
                                Icon(
                                    if (star <= recipe.userRating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Rate $star stars",
                                    tint = if (star <= recipe.userRating) GoldRating else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }

            // Sticky bottom bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPlanPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("recipe_add_plan_btn")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Plan")
                    }
                    Button(
                        onClick = { onStartCooking(servings) },
                        modifier = Modifier
                            .weight(1.6f)
                            .height(50.dp)
                            .testTag("recipe_start_cooking_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Cooking")
                    }
                }
            }
        }
    }

    if (showPlanPicker) {
        ModalBottomSheet(onDismissRequest = { showPlanPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Add to Weekly Plan", style = MaterialTheme.typography.headlineSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasketFormatters.dayLabels.forEachIndexed { idx, label ->
                        FilterChip(selected = selectedDay == idx, onClick = { selectedDay = idx }, label = { Text(label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(selected = selectedSlot == slot, onClick = { selectedSlot = slot }, label = { Text(slot.displayName) })
                    }
                }
                Button(
                    onClick = {
                        onAddToPlan(selectedDay, selectedSlot, servings)
                        showPlanPicker = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Add for $servings servings") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun NutritionItem(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    if (body.isBlank()) return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
