package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.KitchenItemEntity
import com.example.data.model.ExpiryType
import com.example.data.model.StorageLocation
import com.example.domain.UnitConverter
import com.example.ui.AiTaskState
import com.example.ui.BarcodeLookupResult
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.StatusChip
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusExpiring
import com.example.ui.theme.StatusFresh
import com.example.util.BasketFormatters
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KitchenScreen(
    items: List<KitchenItemEntity>,
    barcodeState: AiTaskState<BarcodeLookupResult>,
    onAddItem: (KitchenItemEntity) -> Unit,
    onAdjustQty: (KitchenItemEntity, Double) -> Unit,
    onToggleStaple: (KitchenItemEntity) -> Unit,
    onDeleteItem: (KitchenItemEntity, Boolean) -> Unit,
    onQuickAddStarter: () -> Unit,
    onLookupBarcode: (String) -> Unit,
    onClearBarcode: () -> Unit,
    onAskChefLeftovers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedLoc by remember { mutableStateOf<StorageLocation?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showBarcodeSheet by remember { mutableStateOf(false) }
    var prefillName by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                prefillName = spoken.replaceFirstChar { it.uppercase() }
                showAddSheet = true
            }
        }
    }

    val filtered = remember(items, selectedLoc) {
        if (selectedLoc == null) items else items.filter { it.location == selectedLoc!!.name }
    }

    val quickStaples = listOf(
        Triple("Semi-skimmed milk", 1136.0, "ml"),
        Triple("Eggs", 6.0, "each"),
        Triple("Chicken breast", 600.0, "g"),
        Triple("Baby spinach", 200.0, "g"),
        Triple("Onion", 4.0, "each"),
        Triple("Chopped tomatoes", 400.0, "g"),
        Triple("Basmati rice", 500.0, "g")
    )

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("My Kitchen", style = MaterialTheme.typography.headlineLarge)
                Text("${items.size} items tracked across storage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.UK)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say an ingredient to add")
                        }
                        try {
                            voiceLauncher.launch(intent)
                        } catch (_: Exception) {
                            showAddSheet = true
                        }
                    },
                    modifier = Modifier.testTag("kitchen_voice_add_btn")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Add by voice")
                }
                IconButton(onClick = { showBarcodeSheet = true }, modifier = Modifier.testTag("kitchen_barcode_btn")) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Barcode lookup")
                }
                IconButton(onClick = { prefillName = ""; showAddSheet = true }, modifier = Modifier.testTag("kitchen_add_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add ingredient")
                }
            }
        }

        // Storage location tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = selectedLoc == null, onClick = { selectedLoc = null }, label = { Text("All (${items.size})") })
            StorageLocation.entries.forEach { loc ->
                val c = items.count { it.location == loc.name }
                FilterChip(
                    selected = selectedLoc == loc,
                    onClick = { selectedLoc = loc },
                    label = { Text("${loc.displayName} ($c)") }
                )
            }
        }

        // Quick-add common UK ingredients
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickStaples.forEach { (name, qty, unit) ->
                OutlinedButton(
                    onClick = {
                        val loc = when {
                            name in listOf("Semi-skimmed milk", "Eggs", "Chicken breast", "Baby spinach") -> "FRIDGE"
                            else -> "CUPBOARDS"
                        }
                        val days = if (loc == "FRIDGE") 5L else 180L
                        val expType = if (name == "Chicken breast" || name == "Baby spinach") "USE_BY" else "BEST_BEFORE"
                        onAddItem(
                            KitchenItemEntity(
                                name = name, quantity = qty, unit = unit, location = loc,
                                expiryDateMs = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days),
                                expiryType = expType
                            )
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text("+ $name", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (items.any { it.expiryDateMs != null && BasketFormatters.daysUntil(it.expiryDateMs) <= 4 }) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusExpiring)
                                Column {
                                    Text("Rescue expiring ingredients", style = MaterialTheme.typography.titleSmall)
                                    Text("Never eat food past its Use-By date.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Button(onClick = onAskChefLeftovers, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                Text("Ideas")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Rounded.Kitchen,
                        title = "Nothing in this storage yet",
                        description = "Add what you own so Basket deducts it from shopping lists and prioritises expiring items.",
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onQuickAddStarter) { Text("Load UK staples") }
                                Button(onClick = { prefillName = ""; showAddSheet = true }) { Text("Add item") }
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val days = item.expiryDateMs?.let(BasketFormatters::daysUntil)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    val locLabel = StorageLocation.entries.firstOrNull { it.name == item.location }?.displayName ?: item.location
                                    Text(
                                        "$locLabel${if (item.brand.isNotBlank()) " • ${item.brand}" else ""}${if (item.isStaple) " • Staple" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (days != null) {
                                    val label = when {
                                        days < 0 && item.expiryType == "USE_BY" -> "Past Use-By!"
                                        days < 0 -> "Past Best-Before"
                                        days == 0L -> "Today"
                                        else -> "${days}d left"
                                    }
                                    val bg = when {
                                        days < 0 && item.expiryType == "USE_BY" -> MaterialTheme.colorScheme.errorContainer
                                        days <= 3 -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    }
                                    val fg = when {
                                        days < 0 && item.expiryType == "USE_BY" -> StatusDanger
                                        days <= 3 -> StatusExpiring
                                        else -> StatusFresh
                                    }
                                    StatusChip(label = "$label (${item.expiryType.replace('_', '-')})", bg = bg, fg = fg)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val step = if (item.unit in listOf("g", "ml")) 50.0 else 1.0
                                    IconButton(onClick = { onAdjustQty(item, -step) }) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity") }
                                    Text(UnitConverter.formatQty(item.quantity, item.unit), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { onAdjustQty(item, step) }) { Icon(Icons.Rounded.Add, contentDescription = "Increase quantity") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilterChip(
                                        selected = item.isStaple,
                                        onClick = { onToggleStaple(item) },
                                        label = { Text("Staple") }
                                    )
                                    IconButton(onClick = { onDeleteItem(item, false) }) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Mark used", tint = StatusFresh)
                                    }
                                    IconButton(onClick = { onDeleteItem(item, true) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Discard", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        var name by remember(prefillName) { mutableStateOf(prefillName) }
        var qty by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("each") }
        var brand by remember { mutableStateOf("") }
        var daysToExpiry by remember { mutableStateOf("7") }
        var loc by remember { mutableStateOf(StorageLocation.FRIDGE) }
        var expiryType by remember { mutableStateOf(ExpiryType.BEST_BEFORE) }
        var isStaple by remember { mutableStateOf(false) }

        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add Kitchen Item", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Ingredient name") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (g/ml/each)") }, modifier = Modifier.weight(1.2f))
                }
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand (optional)") }, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StorageLocation.entries.forEach { s ->
                        FilterChip(selected = loc == s, onClick = { loc = s }, label = { Text(s.displayName) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = daysToExpiry, onValueChange = { daysToExpiry = it.filter(Char::isDigit) }, label = { Text("Days until expiry") }, modifier = Modifier.weight(1f))
                    ExpiryType.entries.forEach { et ->
                        FilterChip(selected = expiryType == et, onClick = { expiryType = et }, label = { Text(et.displayName) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mark as pantry staple", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isStaple, onCheckedChange = { isStaple = it })
                }
                Button(
                    onClick = {
                        val expMs = daysToExpiry.toLongOrNull()?.let { System.currentTimeMillis() + TimeUnit.DAYS.toMillis(it) }
                        onAddItem(
                            KitchenItemEntity(
                                name = name.trim(),
                                quantity = qty.toDoubleOrNull() ?: 1.0,
                                unit = unit.ifBlank { "each" },
                                location = loc.name,
                                expiryDateMs = expMs,
                                expiryType = expiryType.name,
                                brand = brand.trim(),
                                isStaple = isStaple
                            )
                        )
                        showAddSheet = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Save to My Kitchen") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showBarcodeSheet) {
        var code by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = {
            showBarcodeSheet = false
            onClearBarcode()
        }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Barcode Product Lookup", style = MaterialTheme.typography.headlineSmall)
                Text("Powered by the live Open Food Facts database. Enter the EAN/UPC barcode printed below the stripes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit) },
                    label = { Text("Barcode number") },
                    placeholder = { Text("e.g. 5000159461122") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onLookupBarcode(code) },
                    enabled = code.length >= 6 && barcodeState !is AiTaskState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (barcodeState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Looking up…")
                    } else Text("Search Open Food Facts")
                }

                when (barcodeState) {
                    is AiTaskState.Success -> {
                        val p = barcodeState.data
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium)
                                if (p.brand.isNotBlank()) Text("Brand: ${p.brand}", style = MaterialTheme.typography.bodySmall)
                                if (p.quantityText.isNotBlank()) Text("Pack: ${p.quantityText}", style = MaterialTheme.typography.bodySmall)
                                if (p.allergens.isNotBlank()) Text("Allergens (verify pack): ${p.allergens}", style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                                Button(
                                    onClick = {
                                        onAddItem(
                                            KitchenItemEntity(
                                                name = p.name, quantity = 1.0, unit = "each",
                                                location = "CUPBOARDS", brand = p.brand, barcode = p.barcode, allergensCsv = p.allergens
                                            )
                                        )
                                        showBarcodeSheet = false
                                        onClearBarcode()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Add to My Kitchen") }
                            }
                        }
                    }
                    is AiTaskState.Error -> {
                        Text(barcodeState.message, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                    }
                    else -> Unit
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
