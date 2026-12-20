package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AdjustmentType
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Material
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoldAccentTag
import com.example.ui.components.GradientScreenHeader
import com.example.ui.components.LowStockBadgeChip
import com.example.ui.components.StockDistributionBar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue50
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun MaterialsScreen(
    data: GmAppData,
    strings: AppStrings,
    openAddOnStart: Boolean = false,
    onConsumeOpenAdd: () -> Unit = {},
    onSaveMaterial: (Material, () -> Unit) -> Unit,
    onAdjustStock: (String, AdjustmentType, Long, String, () -> Unit) -> Unit
) {
    val isMarathi = strings.language == AppLanguage.MARATHI
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingMaterial by remember { mutableStateOf<Material?>(null) }
    var showForm by remember { mutableStateOf(openAddOnStart) }
    var adjustingMaterial by remember { mutableStateOf<Material?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(openAddOnStart) {
        if (openAddOnStart) {
            showForm = true
            onConsumeOpenAdd()
        }
    }

    val categories = remember(data.materials) {
        listOf("ALL") + data.materials.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(data.materials, selectedCategory) {
        if (selectedCategory == "ALL") data.materials else data.materials.filter { it.category == selectedCategory }
    }

    val totalUnits = data.materials.sumOf { it.totalQty }
    val availUnits = data.materials.sumOf { it.availableQty }
    val rentedUnits = data.materials.sumOf { it.rentedQty }
    val damagedUnits = data.materials.sumOf { it.damagedQty }
    val missingUnits = data.materials.sumOf { it.missingQty }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingMaterial = null
                    showForm = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = strings.addMaterial) },
                text = { Text(if (isMarathi) "साहित्य जोडा" else "Add Material", fontWeight = FontWeight.Bold) },
                containerColor = RoyalBlue900,
                contentColor = PureWhite,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_material_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            GradientScreenHeader {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.materialsTitle} (${data.materials.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    IconButton(onClick = { showHistory = true }) {
                        Icon(Icons.Default.History, contentDescription = strings.stockHistory, tint = PureWhite)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StockHeaderChip(strings.totalQty, totalUnits, PureWhite, PureWhite.copy(alpha = 0.14f), Modifier.weight(1f))
                    StockHeaderChip(strings.availableQty, availUnits, PureWhite, SuccessGreen.copy(alpha = 0.4f), Modifier.weight(1f))
                    StockHeaderChip(strings.rentedQty, rentedUnits, PureWhite, InfoBlue.copy(alpha = 0.4f), Modifier.weight(1f))
                    StockHeaderChip(strings.damagedQty, damagedUnits + missingUnits, PureWhite, DangerRed.copy(alpha = 0.4f), Modifier.weight(1f))
                }
            }

            // Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (cat == "ALL") strings.allBills else cat, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(50.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoyalBlue900,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Inventory2,
                    title = strings.noDataYet,
                    subtitle = if (isMarathi) "प्लायवुड, प्लेट, प्रॉप्स यांसारखे साहित्य जोडा." else "Add shuttering materials like Plywood, Plates, Props, or Channels.",
                    actionLabel = strings.addMaterial,
                    onAction = { editingMaterial = null; showForm = true },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { mat ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            border = BorderStroke(
                                1.dp,
                                if (mat.lowStock()) DangerRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mat.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${mat.category} • ${mat.unit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (mat.lowStock()) LowStockBadgeChip(isMarathi)
                                        }
                                    }
                                    GoldAccentTag("${RentalCalculator.formatInr(mat.dailyRate)}/d")
                                }

                                Spacer(Modifier.height(10.dp))
                                StockDistributionBar(
                                    available = mat.availableQty,
                                    rented = mat.rentedQty,
                                    damaged = mat.damagedQty,
                                    missing = mat.missingQty
                                )
                                Spacer(Modifier.height(8.dp))

                                Surface(
                                    color = RoyalBlue50,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        StockCountCol(strings.totalQty, mat.totalQty, MaterialTheme.colorScheme.onSurface)
                                        StockCountCol(strings.availableQty, mat.availableQty, if (mat.lowStock()) DangerRed else SuccessGreen)
                                        StockCountCol(strings.rentedQty, mat.rentedQty, InfoBlue)
                                        StockCountCol(strings.damagedQty, mat.damagedQty, WarningAmber)
                                        StockCountCol(strings.missingQty, mat.missingQty, DangerRed)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { adjustingMaterial = mat },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = strings.adjustStock, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.adjustStock, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            editingMaterial = mat
                                            showForm = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.edit, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }
    }

    if (showForm) {
        MaterialFormDialog(
            existing = editingMaterial,
            strings = strings,
            onDismiss = { showForm = false },
            onSave = { mat -> onSaveMaterial(mat) { showForm = false } }
        )
    }

    adjustingMaterial?.let { mat ->
        StockAdjustDialog(
            material = mat,
            strings = strings,
            onDismiss = { adjustingMaterial = null },
            onSubmit = { type, qty, reason ->
                onAdjustStock(mat.id, type, qty, reason) { adjustingMaterial = null }
            }
        )
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text(strings.stockHistory, fontWeight = FontWeight.Bold) },
            text = {
                if (data.stockAdjustments.isEmpty()) {
                    Text(strings.noDataYet)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        data.stockAdjustments.take(30).forEach { adj ->
                            Surface(
                                color = RoyalBlue100.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${adj.materialName} • ${adj.adjustmentType} (${adj.quantity})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                    Text("Avail: ${adj.previousAvailable} → ${adj.newAvailable} • ${RentalCalculator.formatDisplayDate(adj.dateIso)}", style = MaterialTheme.typography.bodySmall)
                                    if (adj.reason.isNotBlank()) Text(adj.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun StockHeaderChip(
    label: String,
    value: Long,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(color = bg, shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), color = fg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(label, color = fg.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun StockCountCol(label: String, value: Long, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MaterialFormDialog(
    existing: Material?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (Material) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Plywood") }
    var unit by remember { mutableStateOf(existing?.unit ?: "Sheet") }
    var rateText by remember { mutableStateOf(existing?.let { RentalCalculator.formatNumber(it.dailyRate) } ?: "") }
    var totalQtyText by remember { mutableStateOf(existing?.totalQty?.toString() ?: "") }
    var lowStockText by remember { mutableStateOf(existing?.lowStockAlert?.toString() ?: "10") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val quickCategories = listOf("Plywood", "Plates", "Props", "Scaffolding", "Channels", "Mixer")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addMaterial else strings.editMaterial, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(strings.materialName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("material_name_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(strings.category) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text(strings.unit) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it; error = null },
                        label = { Text(strings.dailyRate) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("material_rate_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (existing == null) {
                        OutlinedTextField(
                            value = totalQtyText,
                            onValueChange = { totalQtyText = it; error = null },
                            label = { Text(strings.totalQty) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("material_qty_input")
                        )
                    }
                    OutlinedTextField(
                        value = lowStockText,
                        onValueChange = { lowStockText = it },
                        label = { Text(strings.lowStockLevel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.description) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing != null) {
                    Text(
                        text = if (strings.language == AppLanguage.MARATHI)
                            "टीप: दर बदलल्यास जुन्या बिलांमधील दर सुरक्षित राहतील."
                        else
                            "Note: Updating rate preserves historical rates in old bills. Use Adjust Stock to change quantities.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue900
                    )
                }
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.toDoubleOrNull()
                    val qty = if (existing == null) totalQtyText.toLongOrNull() else existing.totalQty
                    val alert = lowStockText.toLongOrNull() ?: 10L
                    when {
                        name.isBlank() -> error = "Enter material name"
                        rate == null || rate < 0 -> error = "Enter valid rate"
                        qty == null || qty < 0 -> error = "Enter valid quantity"
                        else -> onSave(
                            (existing ?: Material()).copy(
                                name = name.trim(),
                                category = category.trim().ifBlank { "General" },
                                unit = unit.trim().ifBlank { "Pcs" },
                                dailyRate = rate,
                                totalQty = qty,
                                lowStockAlert = alert.coerceAtLeast(0L),
                                description = description.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                modifier = Modifier.testTag("save_material_button")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun StockAdjustDialog(
    material: Material,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSubmit: (AdjustmentType, Long, String) -> Unit
) {
    val isMarathi = strings.language == AppLanguage.MARATHI
    var selectedType by remember { mutableStateOf(AdjustmentType.ADD) }
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val options = if (isMarathi) {
        listOf(
            AdjustmentType.ADD to "वाढवा",
            AdjustmentType.REMOVE to "कमी करा",
            AdjustmentType.DAMAGE to "खराब",
            AdjustmentType.MISSING to "गहाळ",
            AdjustmentType.REPAIR to "दुरुस्त"
        )
    } else {
        listOf(
            AdjustmentType.ADD to "Add Stock",
            AdjustmentType.REMOVE to "Remove",
            AdjustmentType.DAMAGE to "Damaged",
            AdjustmentType.MISSING to "Missing",
            AdjustmentType.REPAIR to "Repair"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.adjustStock}: ${material.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isMarathi)
                        "उपलब्ध: ${material.availableQty} | खराब: ${material.damagedQty} | भाड्याने: ${material.rentedQty}"
                    else
                        "Available: ${material.availableQty} | Damaged: ${material.damagedQty} | Rented: ${material.rentedQty}",
                    style = MaterialTheme.typography.bodySmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(options) { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type; error = null },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = { Text(strings.quantity) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (isMarathi) "कारण / टीप" else "Reason / Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toLongOrNull() ?: 0L
                    when {
                        qty <= 0 -> error = "Enter quantity > 0"
                        selectedType in listOf(AdjustmentType.REMOVE, AdjustmentType.DAMAGE, AdjustmentType.MISSING) && qty > material.availableQty ->
                            error = "Exceeds available stock (${material.availableQty})"
                        selectedType == AdjustmentType.REPAIR && qty > material.damagedQty ->
                            error = "Exceeds damaged stock (${material.damagedQty})"
                        else -> onSubmit(selectedType, qty, reason)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
