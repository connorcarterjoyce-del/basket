package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.KitchenItemEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.UserSettings
import com.example.domain.AllergenSafetyEngine
import com.example.ui.AiTaskState
import com.example.ui.components.EditorialRecipeCard
import com.example.ui.components.EmptyStateBanner
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusFresh
import com.example.util.BasketFormatters
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    settings: UserSettings,
    recipes: List<RecipeEntity>,
    kitchen: List<KitchenItemEntity>,
    profiles: List<HouseholdProfileEntity>,
    aiRecipeState: AiTaskState<RecipeEntity>,
    onRecipeClick: (RecipeEntity) -> Unit,
    onToggleFavourite: (RecipeEntity) -> Unit,
    onSwipeRecipe: (RecipeEntity, String) -> Unit,
    onGenerateAiRecipe: (String) -> Unit,
    onClearAiRecipe: () -> Unit,
    onSaveCustomRecipe: (RecipeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0=Browse, 1=Swipe, 2=AI Studio
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showFilters by remember { mutableStateOf(false) }
    var showCreateCustom by remember { mutableStateOf(false) }

    // Advanced filter states
    var maxCost by remember { mutableFloatStateOf(5.0f) }
    var maxMinutes by remember { mutableFloatStateOf(90f) }
    var minProtein by remember { mutableFloatStateOf(0f) }
    var safeOnly by remember { mutableStateOf(true) }
    var favouritesOnly by remember { mutableStateOf(false) }
    var selectedEquipment by remember { mutableStateOf<String?>(null) }

    val categories = listOf(
        "All", "Quick Meals", "High Protein", "Budget Meals", "Fakeaways",
        "Air Fryer", "Slow Cooker", "One-Pot", "Vegetarian", "Vegan",
        "British", "Italian", "Indian", "Chinese", "Thai", "Mexican",
        "Mediterranean", "Japanese", "Korean", "Breakfast", "Lunch", "Snacks", "Desserts"
    )

    val ownedNames = remember(kitchen) { kitchen.map { it.name.lowercase() } }

    val filtered = remember(recipes, query, selectedCategory, maxCost, maxMinutes, minProtein, safeOnly, favouritesOnly, selectedEquipment, settings, profiles) {
        recipes.filter { r ->
            val safety = AllergenSafetyEngine.checkRecipe(r, settings, profiles)
            if (safeOnly && !safety.isSafe) return@filter false
            if (favouritesOnly && !r.isFavourite) return@filter false
            if (r.estimatedCostPerServingGbp > maxCost) return@filter false
            if (r.totalMinutes > maxMinutes) return@filter false
            if (r.proteinG < minProtein) return@filter false
            if (selectedEquipment != null && !r.equipmentCsv.contains(selectedEquipment!!, true)) return@filter false
            if (selectedCategory != "All") {
                val catHit = r.category.equals(selectedCategory, true) ||
                    r.cuisine.equals(selectedCategory, true) ||
                    r.mealSlot.equals(selectedCategory, true) ||
                    r.dietaryTagsCsv.contains(selectedCategory, true) ||
                    r.equipmentCsv.contains(selectedCategory, true)
                if (!catHit) return@filter false
            }
            if (query.isNotBlank()) {
                val q = query.trim().lowercase()
                val textHit = r.title.lowercase().contains(q) ||
                    r.description.lowercase().contains(q) ||
                    r.cuisine.lowercase().contains(q) ||
                    r.ingredientsPipe.lowercase().contains(q)
                if (!textHit) return@filter false
            }
            true
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Discover", style = MaterialTheme.typography.headlineLarge)
                Text("${recipes.size} recipes • Allergy filters active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                IconButton(onClick = { showCreateCustom = true }, modifier = Modifier.testTag("discover_create_custom_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create custom recipe")
                }
                IconButton(onClick = { showFilters = true }, modifier = Modifier.testTag("discover_filters_btn")) {
                    Icon(Icons.Rounded.FilterList, contentDescription = "Advanced filters")
                }
            }
        }

        TabRow(selectedTabIndex = modeTab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = modeTab == 0, onClick = { modeTab = 0 }, text = { Text("Browse") })
            Tab(selected = modeTab == 1, onClick = { modeTab = 1 }, text = { Text("Swipe") })
            Tab(selected = modeTab == 2, onClick = { modeTab = 2 }, text = { Text("AI Studio") })
        }

        AnimatedContent(targetState = modeTab, label = "discover_mode", modifier = Modifier.weight(1f)) { tab ->
            when (tab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Search recipes, cuisines, ingredients…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = if (query.isNotEmpty()) {
                                    { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") } }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_search_input")
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateBanner(
                                    icon = Icons.Rounded.Search,
                                    title = "No matching recipes",
                                    description = "Try relaxing your filters or ask the AI Studio to invent something tailored to you.",
                                    action = {
                                        Button(onClick = { modeTab = 2 }) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open AI Studio")
                                        }
                                    }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { recipe ->
                                val ings = recipe.parsedIngredients().map { it.name.lowercase() }
                                val matched = if (ownedNames.isEmpty() || ings.isEmpty()) null else {
                                    (ings.count { i -> ownedNames.any { o -> o.contains(i) || i.contains(o) } } * 100) / ings.size
                                }
                                EditorialRecipeCard(
                                    recipe = recipe,
                                    allergenSafe = AllergenSafetyEngine.checkRecipe(recipe, settings, profiles).isSafe,
                                    matchPercent = matched,
                                    onClick = { onRecipeClick(recipe) },
                                    onToggleFavourite = { onToggleFavourite(recipe) }
                                )
                            }
                        }
                    }
                }

                1 -> SwipeDiscoveryPane(
                    recipes = recipes.filter {
                        AllergenSafetyEngine.checkRecipe(it, settings, profiles).isSafe && it.swipeState == "NONE"
                    },
                    onSwipe = onSwipeRecipe,
                    onOpen = onRecipeClick
                )

                2 -> AiRecipeStudioPane(
                    state = aiRecipeState,
                    onGenerate = onGenerateAiRecipe,
                    onClear = onClearAiRecipe,
                    onOpenRecipe = onRecipeClick
                )
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Advanced Filters", style = MaterialTheme.typography.headlineSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide household allergen conflicts", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = safeOnly, onCheckedChange = { safeOnly = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Favourites only", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = favouritesOnly, onCheckedChange = { favouritesOnly = it })
                }
                Text("Max price per portion: ${BasketFormatters.gbp(maxCost.toDouble())}", style = MaterialTheme.typography.titleSmall)
                Slider(value = maxCost, onValueChange = { maxCost = it }, valueRange = 0.5f..8.0f)

                Text("Max total time: ${maxMinutes.toInt()} min", style = MaterialTheme.typography.titleSmall)
                Slider(value = maxMinutes, onValueChange = { maxMinutes = it }, valueRange = 10f..120f)

                Text("Minimum protein: ${minProtein.toInt()}g", style = MaterialTheme.typography.titleSmall)
                Slider(value = minProtein, onValueChange = { minProtein = it }, valueRange = 0f..50f)

                Text("Cooking equipment", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hob", "Oven", "Air Fryer", "Slow Cooker", "One-Pot", "Blender").forEach { eq ->
                        FilterChip(
                            selected = selectedEquipment == eq,
                            onClick = { selectedEquipment = if (selectedEquipment == eq) null else eq },
                            label = { Text(eq) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = {
                            maxCost = 5f; maxMinutes = 90f; minProtein = 0f; safeOnly = true; favouritesOnly = false; selectedEquipment = null
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Reset") }
                    Button(onClick = { showFilters = false }, modifier = Modifier.weight(1.4f)) { Text("Apply") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCreateCustom) {
        CreateCustomRecipeDialog(
            onDismiss = { showCreateCustom = false },
            onSave = { rec ->
                onSaveCustomRecipe(rec)
                showCreateCustom = false
            }
        )
    }
}

@Composable
private fun SwipeDiscoveryPane(
    recipes: List<RecipeEntity>,
    onSwipe: (RecipeEntity, String) -> Unit,
    onOpen: (RecipeEntity) -> Unit
) {
    val current = recipes.firstOrNull()
    var dragX by remember(current?.id) { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (current == null) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateBanner(
                    icon = Icons.Rounded.Swipe,
                    title = "You've seen every card!",
                    description = "Your likes and saves will now boost future meal plans and recommendations."
                )
            }
        } else {
            Text(
                "Swipe right to like • left to skip (${recipes.size} left)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .offset { IntOffset(dragX.roundToInt(), 0) }
                    .graphicsLayer { rotationZ = (dragX / 35f).coerceIn(-12f, 12f) }
                    .pointerInput(current.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    dragX > 180f -> onSwipe(current, "LIKED")
                                    dragX < -180f -> onSwipe(current, "DISLIKED")
                                    else -> dragX = 0f
                                }
                            },
                            onDragCancel = { dragX = 0f },
                            onHorizontalDrag = { _, delta -> dragX += delta }
                        )
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxSize(),
                    onClick = { onOpen(current) }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(BasketFormatters.recipeDrawableRes(current.imageKey)),
                            contentDescription = current.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.85f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${current.cuisine} • ${current.totalMinutes} min • ${BasketFormatters.gbp(current.estimatedCostPerServingGbp)}/p", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCFE0D5))
                            Text(current.title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Text(current.description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f), maxLines = 2)
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onSwipe(current, "DISLIKED") },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = StatusDanger),
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("swipe_dislike_btn")
                ) { Icon(Icons.Rounded.Close, contentDescription = "Skip recipe", modifier = Modifier.size(28.dp)) }

                FilledTonalIconButton(
                    onClick = { onSwipe(current, "SAVED") },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("swipe_save_btn")
                ) { Icon(Icons.Rounded.Bookmark, contentDescription = "Save recipe") }

                FilledTonalIconButton(
                    onClick = { onSwipe(current, "LIKED") },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = StatusFresh),
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("swipe_like_btn")
                ) { Icon(Icons.Rounded.Favorite, contentDescription = "Like recipe", modifier = Modifier.size(28.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiRecipeStudioPane(
    state: AiTaskState<RecipeEntity>,
    onGenerate: (String) -> Unit,
    onClear: () -> Unit,
    onOpenRecipe: (RecipeEntity) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val ideas = listOf(
        "Spicy chicken dinner under 20 min",
        "Healthier Chinese takeaway fakeaway",
        "Air fryer meal with peppers & rice",
        "High-protein budget vegetarian pasta",
        "Use up spinach and tomatoes",
        "Cosy Sunday roast for two"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column {
                    Text("AI Recipe Studio", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Respects your UK allergens, kitchen inventory & equipment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                }
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("What do you fancy cooking?") },
            placeholder = { Text("e.g. A high-protein air fryer curry under £6") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_recipe_prompt_input")
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { idea ->
                FilterChip(selected = false, onClick = { prompt = idea }, label = { Text(idea) })
            }
        }

        Button(
            onClick = { onGenerate(prompt) },
            enabled = prompt.isNotBlank() && state !is AiTaskState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("ai_generate_recipe_btn")
        ) {
            if (state is AiTaskState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(10.dp))
                Text("Creating & safety-checking…")
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate Recipe with Gemini")
            }
        }

        Text(
            "Note: AI-generated nutrition values, allergen assessments, and estimated costs are not independently verified. Always check physical product packaging.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        when (state) {
            is AiTaskState.Success -> {
                val r = state.data
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Generated & Saved!", style = MaterialTheme.typography.labelMedium, color = StatusFresh)
                        Text(r.title, style = MaterialTheme.typography.headlineSmall)
                        Text(r.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${r.totalMinutes} min • ${r.servings} servings • ~${BasketFormatters.gbp(r.estimatedCostPerServingGbp)}/serving", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { onOpenRecipe(r) }, modifier = Modifier.weight(1f)) { Text("Open Recipe") }
                            FilledTonalButton(onClick = onClear) { Text("Clear") }
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            else -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCustomRecipeDialog(onDismiss: () -> Unit, onSave: (RecipeEntity) -> Unit) {
    var title by remember { mutableStateOf("") }
    var cuisine by remember { mutableStateOf("British") }
    var description by remember { mutableStateOf("") }
    var ingredients by remember { mutableStateOf("chicken breast|400|g|MEAT_FISH|0") }
    var steps by remember { mutableStateOf("") }
    var cookMin by remember { mutableStateOf("25") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add Custom Recipe", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Recipe title") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = cuisine, onValueChange = { cuisine = it }, label = { Text("Cuisine") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = cookMin, onValueChange = { cookMin = it.filter(Char::isDigit) }, label = { Text("Cook mins") }, modifier = Modifier.weight(0.7f))
            }
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Short description") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = ingredients, onValueChange = { ingredients = it }, label = { Text("Ingredients (one per line: name qty unit)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps (one per line)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val ingPipe = ingredients.lines().filter { it.isNotBlank() }.joinToString(";;") { line ->
                        if (line.contains("|")) line else {
                            val parts = line.trim().split(" ")
                            val name = parts.takeWhile { it.toDoubleOrNull() == null }.joinToString(" ").ifBlank { line.trim() }
                            "$name|1|each|CUPBOARD|0"
                        }
                    }
                    val stepPipe = steps.lines().filter { it.isNotBlank() }.joinToString(";;").ifBlank { "Prepare and cook according to your notes." }
                    onSave(
                        RecipeEntity(
                            id = "custom_${UUID.randomUUID().toString().take(8)}",
                            title = title.trim(),
                            description = description.ifBlank { "Personal recipe saved to your Basket collection." },
                            cuisine = cuisine.ifBlank { "British" },
                            category = "Personal",
                            mealSlot = "DINNER",
                            prepMinutes = 10,
                            cookMinutes = cookMin.toIntOrNull() ?: 25,
                            servings = 4,
                            difficulty = "Easy",
                            equipmentCsv = "Hob",
                            dietaryTagsCsv = "Custom",
                            allergensCsv = "",
                            caloriesPerServing = 0,
                            proteinG = 0.0, carbsG = 0.0, fatG = 0.0, satFatG = 0.0,
                            fibreG = 0.0, sugarG = 0.0, saltG = 0.0,
                            estimatedCostPerServingGbp = 1.50,
                            ingredientsPipe = ingPipe,
                            stepsPipe = stepPipe,
                            substitutionsText = "",
                            storageGuidance = "Refrigerate promptly and consume within 2–3 days.",
                            reheatingGuidance = "Reheat until piping hot.",
                            foodSafetyNote = "Verify all ingredient packaging for allergens.",
                            imageKey = "hero",
                            isCustom = true,
                            isFavourite = true
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) { Text("Save to My Recipes") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
