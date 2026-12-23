package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserSettings
import com.example.data.model.BrandPreference
import com.example.data.model.CookingExperience
import com.example.data.model.PortionSize
import com.example.data.model.ShoppingStrategy
import com.example.data.model.UkAllergen
import com.example.data.model.UkSupermarket
import com.example.util.BasketFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialSettings: UserSettings,
    onFinish: (UserSettings) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf(initialSettings) }
    val totalSteps = 5

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (step > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { step-- }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    LinearProgressIndicator(
                        progress = { step.toFloat() / (totalSteps - 1).toFloat() },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .padding(horizontal = 12.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    TextButton(onClick = { onFinish(draft) }) {
                        Text("Skip")
                    }
                }
            }

            AnimatedContent(
                targetState = step,
                label = "onboarding_step",
                modifier = Modifier.weight(1f)
            ) { current ->
                when (current) {
                    0 -> WelcomeStep(onStart = { step = 1 }, onSkip = { onFinish(draft) })
                    1 -> HouseholdStep(draft = draft, onChange = { draft = it })
                    2 -> SupermarketStep(draft = draft, onChange = { draft = it })
                    3 -> SafetyAndDietStep(draft = draft, onChange = { draft = it })
                    else -> KitchenPreferencesStep(draft = draft, onChange = { draft = it })
                }
            }

            if (step > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (step < totalSteps - 1) step++ else onFinish(draft) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Text(if (step < totalSteps - 1) "Skip step" else "Finish")
                        }
                        Button(
                            onClick = { if (step < totalSteps - 1) step++ else onFinish(draft) },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("onboarding_next_btn")
                        ) {
                            Text(if (step < totalSteps - 1) "Continue" else "Enter Basket")
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(onStart: () -> Unit, onSkip: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.img_hero_banner),
            contentDescription = "Fresh British kitchen produce",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0E261C).copy(alpha = 0.25f),
                            Color(0xFF0E261C).copy(alpha = 0.65f),
                            Color(0xFF0E261C).copy(alpha = 0.96f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = Color(0xFF84B59F).copy(alpha = 0.22f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF84B59F).copy(alpha = 0.45f))
            ) {
                Text(
                    "UK MEAL PLANNING & KITCHEN INTELLIGENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFDCE7E0),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Text(
                "Cook brilliantly.\nShop smarter.",
                style = MaterialTheme.typography.displayLarge,
                color = Color(0xFFFAF6F0)
            )
            Text(
                "Plan delicious UK meals around your budget, supermarkets, allergies, and what's already in your fridge — powered by Gemini.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFFAF6F0).copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_start_btn")
            ) {
                Text("Personalise my kitchen", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
            TextButton(
                onClick = onSkip,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Explore first (set up later)", color = Color(0xFFDCE7E0))
            }
        }
    }
}

@Composable
private fun HouseholdStep(draft: UserSettings, onChange: (UserSettings) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Tell us about your household", style = MaterialTheme.typography.headlineLarge)
        Text("We tailor recipes, portions, and weekly budgets around the people around your table.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        StepperRow("Adults", draft.adultCount, { onChange(draft.copy(adultCount = it.coerceIn(1, 10))) })
        StepperRow("Children", draft.childCount, { onChange(draft.copy(childCount = it.coerceIn(0, 10))) })

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Weekly grocery budget", style = MaterialTheme.typography.titleMedium)
                    Text(BasketFormatters.gbp(draft.weeklyBudgetGbp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = draft.weeklyBudgetGbp.toFloat(),
                    onValueChange = { onChange(draft.copy(weeklyBudgetGbp = (it / 5f).roundToInt() * 5.0)) },
                    valueRange = 25f..250f
                )
                Text("You can adjust this per week at any time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        StepperRow("Dinners per week", draft.dinnersPerWeek, { onChange(draft.copy(dinnersPerWeek = it.coerceIn(1, 7))) })

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Also plan these meals", style = MaterialTheme.typography.titleMedium)
            TogglePrefRow("Breakfasts", draft.includeBreakfast) { onChange(draft.copy(includeBreakfast = it)) }
            TogglePrefRow("Lunches", draft.includeLunch) { onChange(draft.copy(includeLunch = it)) }
            TogglePrefRow("Snacks", draft.includeSnacks) { onChange(draft.copy(includeSnacks = it)) }
            TogglePrefRow("Desserts", draft.includeDesserts) { onChange(draft.copy(includeDesserts = it)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupermarketStep(draft: UserSettings, onChange: (UserSettings) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Where do you shop?", style = MaterialTheme.typography.headlineLarge)
        Text("Select the UK supermarkets you use for comparisons. Live APIs are not publicly available for UK retailers, so Basket clearly labels reference estimates and links directly to each store.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UkSupermarket.entries.forEach { store ->
                val selected = store.id in draft.selectedSupermarketIds
                FilterChip(
                    selected = selected,
                    onClick = {
                        val next = if (selected && draft.selectedSupermarketIds.size > 1) draft.selectedSupermarketIds - store.id else draft.selectedSupermarketIds + store.id
                        val primary = if (draft.primarySupermarketId !in next) next.first() else draft.primarySupermarketId
                        onChange(draft.copy(selectedSupermarketIds = next, primarySupermarketId = primary))
                    },
                    label = { Text(store.displayName) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                )
            }
        }

        Text("Primary supermarket", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            draft.selectedSupermarketIds.map { UkSupermarket.fromId(it) }.forEach { store ->
                FilterChip(
                    selected = draft.primarySupermarketId == store.id,
                    onClick = { onChange(draft.copy(primarySupermarketId = store.id)) },
                    label = { Text(store.displayName) }
                )
            }
        }

        OutlinedTextField(
            value = draft.postcode,
            onValueChange = { onChange(draft.copy(postcode = it.uppercase().take(10))) },
            label = { Text("UK postcode (optional)") },
            placeholder = { Text("e.g. SW1A 1AA") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Shopping strategy", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShoppingStrategy.entries.forEach { st ->
                FilterChip(
                    selected = draft.shoppingStrategy == st.name,
                    onClick = { onChange(draft.copy(shoppingStrategy = st.name)) },
                    label = { Text(st.displayName) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafetyAndDietStep(draft: UserSettings, onChange: (UserSettings) -> Unit) {
    val dietOptions = listOf(
        "Vegetarian", "Vegan", "Pescatarian", "Gluten-Free",
        "Dairy-Free", "Lactose-Free", "High Protein", "Lower Carb",
        "Lower Salt", "Halal", "Kosher"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Allergies & dietary needs", style = MaterialTheme.typography.headlineLarge)
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    "Allergies are enforced as mandatory safety filters across planning, AI recipes, and substitutions. Always verify physical product packaging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        Text("14 major UK allergens", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UkAllergen.entries.forEach { allergen ->
                val selected = allergen.name in draft.allergens
                FilterChip(
                    selected = selected,
                    onClick = {
                        val next = if (selected) draft.allergens - allergen.name else draft.allergens + allergen.name
                        onChange(draft.copy(allergens = next))
                    },
                    label = { Text(allergen.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                )
            }
        }

        OutlinedTextField(
            value = draft.customAllergensCsv,
            onValueChange = { onChange(draft.copy(customAllergensCsv = it)) },
            label = { Text("Custom allergens (comma-separated)") },
            placeholder = { Text("e.g. kiwi, pine nuts") },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Dietary preferences", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            dietOptions.forEach { tag ->
                val selected = tag in draft.dietaryTags
                FilterChip(
                    selected = selected,
                    onClick = {
                        val next = if (selected) draft.dietaryTags - tag else draft.dietaryTags + tag
                        onChange(draft.copy(dietaryTags = next))
                    },
                    label = { Text(tag) }
                )
            }
        }

        OutlinedTextField(
            value = draft.dislikedIngredientsCsv,
            onValueChange = { onChange(draft.copy(dislikedIngredientsCsv = it)) },
            label = { Text("Disliked ingredients (optional)") },
            placeholder = { Text("e.g. mushrooms, olives, coriander") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KitchenPreferencesStep(draft: UserSettings, onChange: (UserSettings) -> Unit) {
    val equipmentOptions = listOf("Hob", "Oven", "Air Fryer", "Slow Cooker", "Blender", "Microwave", "One-Pot")
    val cuisineOptions = listOf("British", "Italian", "Indian", "Chinese", "Thai", "Mexican", "Mediterranean", "Japanese", "Korean", "Middle Eastern", "Caribbean", "American")
    val shoppingDays = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Your cooking style", style = MaterialTheme.typography.headlineLarge)

        Text("Kitchen equipment", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            equipmentOptions.forEach { eq ->
                val sel = eq in draft.equipment
                FilterChip(
                    selected = sel,
                    onClick = {
                        val next = if (sel) draft.equipment - eq else draft.equipment + eq
                        onChange(draft.copy(equipment = next))
                    },
                    label = { Text(eq) }
                )
            }
        }

        Text("Favourite cuisines", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cuisineOptions.forEach { c ->
                val sel = c in draft.favouriteCuisines
                FilterChip(
                    selected = sel,
                    onClick = {
                        val next = if (sel) draft.favouriteCuisines - c else draft.favouriteCuisines + c
                        onChange(draft.copy(favouriteCuisines = next))
                    },
                    label = { Text(c) }
                )
            }
        }

        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Max weeknight cooking time", style = MaterialTheme.typography.titleMedium)
                Text("${draft.maxCookMinutes} min", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
            Slider(
                value = draft.maxCookMinutes.toFloat(),
                onValueChange = { onChange(draft.copy(maxCookMinutes = ((it / 5f).roundToInt() * 5).coerceIn(15, 90))) },
                valueRange = 15f..90f
            )
        }

        Text("Portion size & experience", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PortionSize.entries.forEach { p ->
                FilterChip(selected = draft.portionSize == p.name, onClick = { onChange(draft.copy(portionSize = p.name)) }, label = { Text(p.displayName) })
            }
            CookingExperience.entries.forEach { e ->
                FilterChip(selected = draft.cookingExperience == e.name, onClick = { onChange(draft.copy(cookingExperience = e.name)) }, label = { Text(e.displayName) })
            }
        }

        Text("Brand preference", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandPreference.entries.forEach { bp ->
                FilterChip(selected = draft.brandPreference == bp.name, onClick = { onChange(draft.copy(brandPreference = bp.name)) }, label = { Text(bp.displayName) })
            }
        }

        Text("Preferred shopping day", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shoppingDays.forEach { day ->
                FilterChip(selected = draft.shoppingDay == day, onClick = { onChange(draft.copy(shoppingDay = day)) }, label = { Text(day.take(3)) })
            }
        }

        TogglePrefRow("Happy to eat leftovers", draft.willingToEatLeftovers) { onChange(draft.copy(willingToEatLeftovers = it)) }
    }
}

@Composable
private fun StepperRow(label: String, value: Int, onValue: (Int) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { onValue(value - 1) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
                }
                Text("$value", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = { onValue(value + 1) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}

@Composable
private fun TogglePrefRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
