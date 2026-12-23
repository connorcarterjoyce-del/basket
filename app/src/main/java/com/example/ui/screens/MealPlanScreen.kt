package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MealPlanEntryEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.SavedMealPlanEntity
import com.example.data.local.UserSettings
import com.example.data.model.MealSlot
import com.example.data.model.PlanningMode
import com.example.domain.BasketCalculationSummary
import com.example.ui.components.EmptyStateBanner
import com.example.util.BasketFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MealPlanScreen(
    settings: UserSettings,
    recipes: List<RecipeEntity>,
    entries: List<MealPlanEntryEntity>,
    savedPlans: List<SavedMealPlanEntity>,
    selectedMode: PlanningMode,
    basketSummary: BasketCalculationSummary,
    onSelectMode: (PlanningMode) -> Unit,
    onGenerateWeek: (PlanningMode) -> Unit,
    onRecipeClick: (RecipeEntity) -> Unit,
    onToggleLock: (MealPlanEntryEntity) -> Unit,
    onMoveToDay: (MealPlanEntryEntity, Int) -> Unit,
    onAdjustServings: (MealPlanEntryEntity, Int) -> Unit,
    onDuplicate: (MealPlanEntryEntity) -> Unit,
    onRemove: (MealPlanEntryEntity) -> Unit,
    onSwapMeal: (MealPlanEntryEntity, RecipeEntity) -> Unit,
    onAddMeal: (RecipeEntity, Int, MealSlot, Int) -> Unit,
    onSaveTemplate: (String) -> Unit,
    onLoadTemplate: (SavedMealPlanEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDay by remember { mutableIntStateOf(BasketFormatters.todayDayIndex()) }
    var swapTarget by remember { mutableStateOf<MealPlanEntryEntity?>(null) }
    var moveTarget by remember { mutableStateOf<MealPlanEntryEntity?>(null) }
    var showAddModal by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }

    val recipesById = remember(recipes) { recipes.associateBy { it.id } }
    val dayEntries = remember(entries, selectedDay) { entries.filter { it.dayIndex == selectedDay } }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Meal Plan", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${entries.size} meals • Est. basket ${BasketFormatters.gbp(basketSummary.checkoutCostGbp)} / ${BasketFormatters.gbp(settings.weeklyBudgetGbp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = { showTemplatesSheet = true }) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save or load templates")
                }
                IconButton(onClick = { showAddModal = true }, modifier = Modifier.testTag("plan_add_meal_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add meal to day")
                }
            }
        }

        // Planning mode horizontal selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlanningMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.displayName) }
                )
            }
        }

        // Generate bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onGenerateWeek(selectedMode) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("plan_generate_btn")
            ) {
                Icon(if (entries.isEmpty()) Icons.Rounded.AutoAwesome else Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (entries.isEmpty()) "Generate Week" else "Regenerate Unlocked")
            }
        }

        // Day selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BasketFormatters.dayLabels.forEachIndexed { idx, label ->
                val active = idx == selectedDay
                val count = entries.count { it.dayIndex == idx }
                Surface(
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 3.dp)
                        .clickable { selectedDay = idx }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (count > 0) "$count" else "–",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Ingredient overlap & savings banner
        if (entries.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Text(
                    "Consumed value: ${BasketFormatters.gbp(basketSummary.consumedValueGbp)} • Checkout cost: ${BasketFormatters.gbp(basketSummary.checkoutCostGbp)} • Covered by My Kitchen: ${basketSummary.itemsCoveredByKitchen} items (${BasketFormatters.gbp(basketSummary.savedByInventoryGbp)} saved)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (dayEntries.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Nothing planned for ${BasketFormatters.dayFullLabels[selectedDay]}",
                        description = "Generate your week automatically with ingredient overlap optimisation, or add a meal manually.",
                        action = {
                            OutlinedButton(onClick = { showAddModal = true }) { Text("Pick a recipe") }
                        }
                    )
                }
            } else {
                items(dayEntries, key = { it.id }) { entry ->
                    val recipe = recipesById[entry.recipeId] ?: return@items
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            if (entry.isLocked) 1.5.dp else 0.5.dp,
                            if (entry.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRecipeClick(recipe) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(BasketFormatters.recipeDrawableRes(recipe.imageKey)),
                                    contentDescription = recipe.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${MealSlot.entries.firstOrNull { it.name == entry.mealSlot }?.displayName ?: entry.mealSlot} • ${if (entry.isCooked) "Cooked ✓" else "${recipe.totalMinutes} min"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(recipe.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${BasketFormatters.gbp(recipe.estimatedCostPerServingGbp * entry.servings)} est. • ${recipe.proteinG.toInt()}g protein/p",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onAdjustServings(entry, -1) }) { Icon(Icons.Rounded.Remove, contentDescription = "Fewer servings", modifier = Modifier.size(18.dp)) }
                                    Text("${entry.servings}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onAdjustServings(entry, 1) }) { Icon(Icons.Rounded.Add, contentDescription = "More servings", modifier = Modifier.size(18.dp)) }
                                }
                                Row {
                                    IconButton(onClick = { onToggleLock(entry) }) {
                                        Icon(if (entry.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Lock meal", tint = if (entry.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { swapTarget = entry }) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap meal", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { moveTarget = entry }) {
                                        Icon(Icons.Rounded.DriveFileMove, contentDescription = "Move to another day", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDuplicate(entry) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate to next day", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRemove(entry) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove meal", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Swap recipe picker
    swapTarget?.let { target ->
        ModalBottomSheet(onDismissRequest = { swapTarget = null }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text("Swap meal", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recipes) { rec ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSwapMeal(target, rec)
                                    swapTarget = null
                                }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${rec.cuisine} • ${rec.totalMinutes} min • ${BasketFormatters.gbp(rec.estimatedCostPerServingGbp)}/p", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Select", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Move day picker
    moveTarget?.let { target ->
        ModalBottomSheet(onDismissRequest = { moveTarget = null }) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Move meal to day", style = MaterialTheme.typography.headlineSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasketFormatters.dayFullLabels.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = target.dayIndex == idx,
                            onClick = {
                                onMoveToDay(target, idx)
                                moveTarget = null
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Add meal to selected day
    if (showAddModal) {
        var chosenSlot by remember { mutableStateOf(MealSlot.DINNER) }
        ModalBottomSheet(onDismissRequest = { showAddModal = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add to ${BasketFormatters.dayFullLabels[selectedDay]}", style = MaterialTheme.typography.headlineSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealSlot.entries.forEach { s ->
                        FilterChip(selected = chosenSlot == s, onClick = { chosenSlot = s }, label = { Text(s.displayName) })
                    }
                }
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recipes) { rec ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddMeal(rec, selectedDay, chosenSlot, (settings.adultCount + settings.childCount).coerceAtLeast(1))
                                    showAddModal = false
                                }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${rec.totalMinutes}m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Save / load templates
    if (showTemplatesSheet) {
        ModalBottomSheet(onDismissRequest = { showTemplatesSheet = false }) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Saved Meal Plans", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it },
                        label = { Text("Name this week") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSaveTemplate(templateName)
                            templateName = ""
                        },
                        enabled = templateName.isNotBlank() && entries.isNotEmpty()
                    ) { Text("Save") }
                }
                if (savedPlans.isEmpty()) {
                    Text("No saved templates yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    savedPlans.forEach { tpl ->
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = {
                                    onLoadTemplate(tpl)
                                    showTemplatesSheet = false
                                }) { Text("Reuse") }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
