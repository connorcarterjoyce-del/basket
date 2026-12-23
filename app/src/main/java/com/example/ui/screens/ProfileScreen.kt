package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.HouseholdProfileEntity
import com.example.data.local.SpendRecordEntity
import com.example.data.local.UserSettings
import com.example.data.local.WasteLogEntity
import com.example.data.model.ThemeMode
import com.example.data.model.UkAllergen
import com.example.data.model.UkSupermarket
import com.example.ui.AiTaskState
import com.example.ui.components.MetricPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusFresh
import com.example.util.BasketFormatters
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    settings: UserSettings,
    profiles: List<HouseholdProfileEntity>,
    spendRecords: List<SpendRecordEntity>,
    wasteLogs: List<WasteLogEntity>,
    connectionTestState: AiTaskState<String>,
    onBack: () -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onAddProfile: (HouseholdProfileEntity) -> Unit,
    onDeleteProfile: (HouseholdProfileEntity) -> Unit,
    onRecordManualSpend: (String, Double, String) -> Unit,
    onTestAiConnection: () -> Unit,
    onExportJson: () -> String,
    onClearAllData: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showAddMember by remember { mutableStateOf(false) }
    var showLogSpend by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val weekSpend = remember(spendRecords) {
        val cut = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        spendRecords.filter { it.dateMs >= cut }.sumOf { it.totalAmountGbp }
    }
    val monthSpend = remember(spendRecords) {
        val cut = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        spendRecords.filter { it.dateMs >= cut }.sumOf { it.totalAmountGbp }
    }
    val usedValue = remember(wasteLogs) { wasteLogs.filter { it.outcome == "USED" }.sumOf { it.estimatedValueGbp } }
    val wastedValue = remember(wasteLogs) { wasteLogs.filter { it.outcome == "DISCARDED" }.sumOf { it.estimatedValueGbp } }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Profile, Budget & Household", style = MaterialTheme.typography.headlineSmall)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Budget & Spending Dashboard
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Budget & Spending", style = MaterialTheme.typography.headlineSmall)
                                TextButton(onClick = { showLogSpend = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Log shop")
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPill("7-day spend", BasketFormatters.gbp(weekSpend), modifier = Modifier.weight(1f))
                                MetricPill("30-day spend", BasketFormatters.gbp(monthSpend), modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricPill("Used value", BasketFormatters.gbp(usedValue), modifier = Modifier.weight(1f))
                                MetricPill("Discarded", BasketFormatters.gbp(wastedValue), modifier = Modifier.weight(1f))
                            }

                            // Recorded spending by supermarket bar chart (honest real records only)
                            val byStore = remember(spendRecords) {
                                spendRecords.groupBy { it.supermarketId }
                                    .mapValues { (_, list) -> list.sumOf { it.totalAmountGbp } }
                                    .entries.sortedByDescending { it.value }
                            }
                            if (byStore.isEmpty()) {
                                Text(
                                    "No spending logged yet. Scan a receipt or tap \"Log shop\" to populate real supermarket spending trends.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val maxVal = byStore.maxOf { it.value }.coerceAtLeast(1.0)
                                val barColor = MaterialTheme.colorScheme.primary
                                Text("Recorded Spend by Supermarket", style = MaterialTheme.typography.labelMedium)
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                ) {
                                    val barW = (size.width / byStore.size.coerceAtLeast(1)) * 0.55f
                                    val step = size.width / byStore.size.coerceAtLeast(1)
                                    byStore.forEachIndexed { idx, entry ->
                                        val h = ((entry.value / maxVal) * (size.height - 16f)).toFloat()
                                        val x = idx * step + (step - barW) / 2f
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset(x, size.height - h),
                                            size = Size(barW, h),
                                            cornerRadius = CornerRadius(10f, 10f)
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    byStore.forEach { (id, total) ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(UkSupermarket.fromId(id).displayName, style = MaterialTheme.typography.labelSmall)
                                            Text(BasketFormatters.gbp(total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }

                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Weekly target budget", style = MaterialTheme.typography.titleSmall)
                                    Text(BasketFormatters.gbp(settings.weeklyBudgetGbp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = settings.weeklyBudgetGbp.toFloat(),
                                    onValueChange = { v -> onUpdateSettings { it.copy(weeklyBudgetGbp = (v / 5f).roundToInt() * 5.0) } },
                                    valueRange = 25f..250f
                                )
                            }
                        }
                    }
                }

                // Household profiles
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Household Members", style = MaterialTheme.typography.headlineSmall)
                                TextButton(onClick = { showAddMember = true }) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                            Text("Local-first household profiles. Each member's allergies apply across every meal plan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            profiles.forEach { p ->
                                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${p.name} ${if (p.isChild) "(Child)" else "(Adult)"}", style = MaterialTheme.typography.titleSmall)
                                            if (p.allergensCsv.isNotBlank()) Text("Allergens: ${p.allergensCsv}", style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                                            if (p.dietaryTagsCsv.isNotBlank()) Text("Diet: ${p.dietaryTagsCsv}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onDeleteProfile(p) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Appearance, Allergens & Preferences
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Appearance & Alerts", style = MaterialTheme.typography.headlineSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.themeMode == mode.name,
                                        onClick = { onUpdateSettings { it.copy(themeMode = mode.name) } },
                                        label = { Text(mode.displayName) }
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Expiry rescue alerts", style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = settings.expiryNotificationsEnabled,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(expiryNotificationsEnabled = c) } }
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Weekly shopping reminder", style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = settings.shoppingReminderEnabled,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(shoppingReminderEnabled = c) } }
                                )
                            }
                        }
                    }
                }

                // Gemini AI Connection Test & Data Management
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("AI & Data", style = MaterialTheme.typography.headlineSmall)
                            Text("Basket connects to Gemini via Firebase AI Logic with App Check — no API key setup needed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = onTestAiConnection,
                                enabled = connectionTestState !is AiTaskState.Loading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("test_ai_connection_btn")
                            ) {
                                if (connectionTestState is AiTaskState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Testing Gemini…")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Test Gemini AI Connection")
                                }
                            }
                            when (connectionTestState) {
                                is AiTaskState.Success -> Text(connectionTestState.data, style = MaterialTheme.typography.bodySmall, color = StatusFresh)
                                is AiTaskState.Error -> Text(connectionTestState.message, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                                else -> Unit
                            }
                            OutlinedButton(
                                onClick = {
                                    val json = onExportJson()
                                    BasketFormatters.sharePlainText(context, "Basket Data Export (JSON)", json)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Export My Data (JSON)")
                            }
                            TextButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Reset all local data", color = StatusDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMember) {
        var name by remember { mutableStateOf("") }
        var isChild by remember { mutableStateOf(false) }
        var selectedAllergens by remember { mutableStateOf(setOf<String>()) }
        ModalBottomSheet(onDismissRequest = { showAddMember = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add Household Member", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Child profile", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isChild, onCheckedChange = { isChild = it })
                }
                Text("Allergies (enforced safely)", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UkAllergen.entries.forEach { a ->
                        val sel = a.name in selectedAllergens
                        FilterChip(
                            selected = sel,
                            onClick = { selectedAllergens = if (sel) selectedAllergens - a.name else selectedAllergens + a.name },
                            label = { Text(a.displayName) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onAddProfile(
                            HouseholdProfileEntity(
                                name = name.trim(),
                                isChild = isChild,
                                allergensCsv = selectedAllergens.joinToString(", ")
                            )
                        )
                        showAddMember = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Add Member") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showLogSpend) {
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var storeId by remember { mutableStateOf(settings.primarySupermarketId) }
        ModalBottomSheet(onDismissRequest = { showLogSpend = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Log Actual Grocery Spend", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Total spent (£)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UkSupermarket.entries.forEach { s ->
                        FilterChip(selected = storeId == s.id, onClick = { storeId = s.id }, label = { Text(s.displayName) })
                    }
                }
                Button(
                    onClick = {
                        amount.toDoubleOrNull()?.let {
                            onRecordManualSpend(storeId, it, note)
                            showLogSpend = false
                        }
                    },
                    enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Save Spend Record") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Reset all local data?") },
            text = { Text("This clears your kitchen inventory, meal plan, shopping list, spend history, and preferences on this device.") },
            confirmButton = {
                Button(onClick = {
                    confirmClear = false
                    onClearAllData()
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}
