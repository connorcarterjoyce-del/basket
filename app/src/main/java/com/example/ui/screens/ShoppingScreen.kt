package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.ai.ParsedReceiptResult
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.UserSettings
import com.example.data.model.ShopDepartment
import com.example.data.model.UkSupermarket
import com.example.domain.BasketCalculationSummary
import com.example.domain.SupermarketComparisonRow
import com.example.domain.UnitConverter
import com.example.ui.AiTaskState
import com.example.ui.components.CameraCaptureOverlay
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.StatusChip
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusFresh
import com.example.util.BasketFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShoppingScreen(
    settings: UserSettings,
    items: List<ShoppingItemEntity>,
    basketSummary: BasketCalculationSummary,
    comparisons: List<SupermarketComparisonRow>,
    includeDeliveryFees: Boolean,
    receiptState: AiTaskState<ParsedReceiptResult>,
    onToggleDeliveryFees: (Boolean) -> Unit,
    onToggleChecked: (ShoppingItemEntity) -> Unit,
    onToggleOwned: (ShoppingItemEntity) -> Unit,
    onUpdatePackCount: (ShoppingItemEntity, Int) -> Unit,
    onUpdateBrandPrice: (ShoppingItemEntity, String, Double?) -> Unit,
    onAddCustomItem: (String, String, Double, String, Double?) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onSelectPrimaryStore: (String) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onScanReceipt: (Bitmap) -> Unit,
    onCommitReceipt: (ParsedReceiptResult, Boolean) -> Unit,
    onClearReceiptState: () -> Unit,
    onSyncFromPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryStore = remember(settings.primarySupermarketId) { UkSupermarket.fromId(settings.primarySupermarketId) }
    var showCompareSheet by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showReceiptCamera by remember { mutableStateOf(false) }
    var editItemTarget by remember { mutableStateOf<ShoppingItemEntity?>(null) }

    val checkoutTotal = remember(items) { items.sumOf { it.checkoutLineTotalGbp } }
    val grouped = remember(items) {
        items.groupBy { item -> ShopDepartment.entries.firstOrNull { it.name == item.department } ?: ShopDepartment.CUPBOARD }
            .toSortedMap(compareBy { it.order })
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Shopping", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${primaryStore.displayName} • Est. checkout ${BasketFormatters.gbp(checkoutTotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = { showReceiptCamera = true }, modifier = Modifier.testTag("shopping_scan_receipt_btn")) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = "Scan receipt")
                }
                IconButton(
                    onClick = {
                        val export = buildString {
                            appendLine("Basket Shopping List (${primaryStore.displayName})")
                            appendLine("Est. Checkout Total: ${BasketFormatters.gbp(checkoutTotal)} (Reference Estimate)")
                            appendLine()
                            grouped.forEach { (dept, list) ->
                                val needed = list.filter { !it.isMarkedOwned }
                                if (needed.isNotEmpty()) {
                                    appendLine(dept.displayName.uppercase())
                                    needed.forEach { i ->
                                        val mark = if (i.isChecked) "[x]" else "[ ]"
                                        appendLine("$mark ${i.name} — ${i.packCount}× ${i.packSizeLabel} (~${BasketFormatters.gbp(i.checkoutLineTotalGbp)})")
                                    }
                                    appendLine()
                                }
                            }
                        }
                        BasketFormatters.sharePlainText(context, "Basket Shopping List", export)
                    },
                    modifier = Modifier.testTag("shopping_share_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share list")
                }
                IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("shopping_add_item_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add custom item")
                }
            }
        }

        // Offline indicator & Compare bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { showCompareSheet = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("shopping_compare_btn")
            ) {
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Compare Stores")
            }
            FilterChip(
                selected = settings.offlineShoppingMode,
                onClick = { onToggleOfflineMode(!settings.offlineShoppingMode) },
                leadingIcon = { Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Offline") }
            )
        }

        // Cost transparency summary
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Est. checkout cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
                        Text(BasketFormatters.gbp(checkoutTotal), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Ingredient value used", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
                        Text(BasketFormatters.gbp(basketSummary.consumedValueGbp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Text(
                    "Reference estimates only — UK supermarkets do not offer public live price APIs. Tap any item to enter actual prices or open store links.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            }
        }

        if (receiptState is AiTaskState.Loading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Scanning receipt with Gemini Vision…", style = MaterialTheme.typography.bodySmall)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Rounded.ShoppingBasket,
                        title = "Your shopping list is empty",
                        description = "Generate a meal plan to auto-aggregate ingredients, subtract My Kitchen stock, and match UK pack sizes.",
                        action = {
                            Button(onClick = onSyncFromPlan) { Text("Sync from Meal Plan") }
                        }
                    )
                }
            } else {
                grouped.forEach { (dept, list) ->
                    item(key = "hdr_${dept.name}") {
                        Text(
                            "${dept.displayName} (${list.count { !it.isMarkedOwned }})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(list, key = { it.id }) { item ->
                        ShoppingItemRow(
                            item = item,
                            store = primaryStore,
                            onToggleChecked = { onToggleChecked(item) },
                            onToggleOwned = { onToggleOwned(item) },
                            onEdit = { editItemTarget = item },
                            onOpenStore = { BasketFormatters.openSupermarketSearch(context, primaryStore, item.name) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }
            }
        }
    }

    if (showReceiptCamera) {
        CameraCaptureOverlay(
            title = "Scan UK Receipt",
            subtitle = "Capture or choose a photo to extract items & spend",
            onBitmapCaptured = { bmp ->
                showReceiptCamera = false
                onScanReceipt(bmp)
            },
            onDismiss = { showReceiptCamera = false }
        )
    }

    // Review extracted receipt before committing
    when (receiptState) {
        is AiTaskState.Success -> {
            val r = receiptState.data
            ModalBottomSheet(onDismissRequest = onClearReceiptState) {
                var addToKitchen by remember { mutableStateOf(true) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Review Receipt", style = MaterialTheme.typography.headlineSmall)
                    Text("${r.supermarketName} • Total ${BasketFormatters.gbp(r.totalAmountGbp)} • Discounts ${BasketFormatters.gbp(r.discountAmountGbp)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Please verify every line before updating spending or My Kitchen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    r.items.forEach { line ->
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(line.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${UnitConverter.formatQty(line.quantity, line.unit)} ${if (line.confidenceNote.isNotBlank()) "• ${line.confidenceNote}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(BasketFormatters.gbp(line.priceGbp), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Add items to My Kitchen", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = addToKitchen, onCheckedChange = { addToKitchen = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onClearReceiptState, modifier = Modifier.weight(1f)) { Text("Discard") }
                        Button(onClick = { onCommitReceipt(r, addToKitchen) }, modifier = Modifier.weight(1.5f)) { Text("Confirm & Save") }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        is AiTaskState.Error -> {
            ModalBottomSheet(onDismissRequest = onClearReceiptState) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Receipt Scan Issue", style = MaterialTheme.typography.headlineSmall)
                    Text(receiptState.message, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onClearReceiptState, modifier = Modifier.fillMaxWidth()) { Text("OK") }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        else -> Unit
    }

    if (showCompareSheet) {
        ModalBottomSheet(onDismissRequest = { showCompareSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("UK Supermarket Comparison", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Reference price index estimates only — live supermarket feeds are not publicly accessible. Incomplete delivery baskets are separated clearly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include typical delivery fees", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = includeDeliveryFees, onCheckedChange = onToggleDeliveryFees)
                }
                comparisons.forEach { row ->
                    val isPrimary = row.supermarket.id == settings.primarySupermarketId
                    Surface(
                        color = if (isPrimary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        border = if (isPrimary) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPrimaryStore(row.supermarket.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(row.supermarket.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (row.isCompleteComparison) BasketFormatters.gbp(row.totalBasketGbp) else "Incomplete",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (row.isCompleteComparison) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${row.matchedItemsCount}/${row.totalItemsCount} matched • ${if (row.deliveryFeeGbp > 0) "incl. ${BasketFormatters.gbp(row.deliveryFeeGbp)} delivery • " else ""}${row.loyaltyNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(row.statusNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("each") }
        var price by remember { mutableStateOf("") }
        var dept by remember { mutableStateOf(ShopDepartment.CUPBOARD) }
        ModalBottomSheet(onDismissRequest = { showAddDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add Shopping Item", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product or ingredient") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("£ Price") }, modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShopDepartment.entries.forEach { d ->
                        FilterChip(selected = dept == d, onClick = { dept = d }, label = { Text(d.displayName) })
                    }
                }
                Button(
                    onClick = {
                        onAddCustomItem(name, dept.name, qty.toDoubleOrNull() ?: 1.0, unit, price.toDoubleOrNull())
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Add to List") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    editItemTarget?.let { target ->
        var brand by remember(target.id) { mutableStateOf(target.selectedBrandLabel) }
        var overridePrice by remember(target.id) { mutableStateOf(target.userOverridePriceGbp?.toString().orEmpty()) }
        ModalBottomSheet(onDismissRequest = { editItemTarget = null }) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(target.name, style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Packs to buy:", style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { onUpdatePackCount(target, -1) }) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease packs") }
                    Text("${target.packCount}", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { onUpdatePackCount(target, 1) }) { Icon(Icons.Rounded.Add, contentDescription = "Increase packs") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Own-brand", "Value pack", "Branded", "Organic").forEach { opt ->
                        FilterChip(selected = brand == opt, onClick = { brand = opt }, label = { Text(opt) })
                    }
                }
                OutlinedTextField(
                    value = overridePrice,
                    onValueChange = { overridePrice = it },
                    label = { Text("Enter actual pack price (£)") },
                    placeholder = { Text("Est. ${BasketFormatters.gbp(target.estimatedPackPriceGbp)}") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onUpdateBrandPrice(target, brand, overridePrice.toDoubleOrNull())
                        editItemTarget = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) { Text("Update Item") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    store: UkSupermarket,
    onToggleChecked: () -> Unit,
    onToggleOwned: () -> Unit,
    onEdit: () -> Unit,
    onOpenStore: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = if (item.isMarkedOwned || item.isChecked) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onToggleChecked) {
                    Icon(
                        if (item.isChecked || item.isMarkedOwned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Tick item",
                        tint = if (item.isChecked || item.isMarkedOwned) StatusFresh else MaterialTheme.colorScheme.outline
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (item.isChecked || item.isMarkedOwned) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        if (item.isMarkedOwned) "Already covered in My Kitchen"
                        else "Need ${UnitConverter.formatQty(item.requiredQty, item.unit)} • Buy ${item.packCount}× ${item.packSizeLabel}" +
                            if (item.expectedLeftoverLabel.isNotBlank()) " (${item.expectedLeftoverLabel})" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.unitMismatchNote.isNotBlank()) {
                        Text(item.unitMismatchNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (item.allergenWarning.isNotBlank()) {
                        StatusChip(label = item.allergenWarning, icon = Icons.Rounded.Warning, bg = MaterialTheme.colorScheme.errorContainer, fg = StatusDanger)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (item.isMarkedOwned) "£0.00" else BasketFormatters.gbp(item.checkoutLineTotalGbp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (item.userOverridePriceGbp != null) "Your price" else "Est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleOwned) {
                    Text(if (item.isMarkedOwned) "Need to buy" else "Have it", style = MaterialTheme.typography.labelSmall)
                }
                Row {
                    IconButton(onClick = onOpenStore) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Search on ${store.displayName}", modifier = Modifier.size(18.dp))
                    }
                    if (item.isCustom) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
