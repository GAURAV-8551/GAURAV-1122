package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.GmRepository
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Customer
import com.example.domain.Material
import com.example.domain.PaymentMethod
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.IsoDatePickerField
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import java.util.UUID

private data class DraftLineUi(
    val material: Material,
    val qtyText: String,
    val rateText: String
)

@Composable
fun NewRentalScreen(
    data: GmAppData,
    strings: AppStrings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        customer: Customer,
        startDateIso: String,
        items: List<GmRepository.DraftRentalItem>,
        otherCharges: Double,
        otherChargesNote: String,
        advanceAmount: Double,
        advanceMethod: PaymentMethod,
        notes: String,
        idempotencyKey: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)
    val isMarathi = strings.language == AppLanguage.MARATHI

    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showMaterialPicker by remember { mutableStateOf(false) }
    var startDateIso by remember { mutableStateOf(RentalCalculator.todayIso()) }
    val draftLines = remember { mutableStateListOf<DraftLineUi>() }
    var otherChargesText by remember { mutableStateOf("") }
    var otherChargesNote by remember { mutableStateOf("") }
    var advanceText by remember { mutableStateOf("") }
    var advanceMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val submissionKey = remember { UUID.randomUUID().toString().replace("-", "") }

    val estimatedDailyTotal = draftLines.sumOf { line ->
        val q = line.qtyText.toLongOrNull() ?: 0L
        val r = line.rateText.toDoubleOrNull() ?: 0.0
        q * r
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RoyalBlue900)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
            }
            Text(
                text = strings.newRental,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Inclusive return-day rule banner
            item {
                Surface(
                    color = Gold100,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Gold700.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Gold700, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.inclusiveDayRule, style = MaterialTheme.typography.bodySmall, color = Gold700, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Select Customer
            item {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCustomerPicker = true }
                        .testTag("select_customer_card"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = RoyalBlue900)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.selectCustomer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = selectedCustomer?.let { "${it.name} (${it.mobile})" } ?: if (isMarathi) "ग्राहक निवडण्यासाठी टॅप करा" else "Tap to choose customer",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedCustomer != null) MaterialTheme.colorScheme.onSurface else RoyalBlue900
                            )
                        }
                    }
                }
            }

            // Start Date
            item {
                IsoDatePickerField(
                    label = strings.startDate,
                    dateIso = startDateIso,
                    onDateSelected = { startDateIso = it },
                    testTag = "rental_start_date_picker"
                )
            }

            // Materials section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${strings.materialsTitle} (${draftLines.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showMaterialPicker = true },
                        modifier = Modifier.testTag("add_rental_item_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addLineItem)
                    }
                }
            }

            itemsIndexed(draftLines) { index, line ->
                val enteredQty = line.qtyText.toLongOrNull() ?: 0L
                val overStock = enteredQty > line.material.availableQty
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (overStock) DangerRed else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.material.name, fontWeight = FontWeight.Bold)
                                Text(
                                    "Available: ${line.material.availableQty} ${line.material.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (overStock) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { draftLines.removeAt(index) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = DangerRed)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = line.qtyText,
                                onValueChange = { txt ->
                                    if (txt.all(Char::isDigit)) {
                                        draftLines[index] = line.copy(qtyText = txt)
                                        errorMsg = null
                                    }
                                },
                                label = { Text(strings.quantity) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = overStock,
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = line.rateText,
                                onValueChange = { txt ->
                                    draftLines[index] = line.copy(rateText = txt)
                                    errorMsg = null
                                },
                                label = { Text(strings.dailyRate) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (overStock) {
                            Text(
                                "Exceeds available stock (${line.material.availableQty})!",
                                color = DangerRed,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // Charges & Advance
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = otherChargesText,
                            onValueChange = { otherChargesText = it },
                            label = { Text(strings.otherCharges) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = otherChargesNote,
                            onValueChange = { otherChargesNote = it },
                            label = { Text(if (isMarathi) "खर्च तपशील (वाहतूक/हमाली)" else "Charge Note (Transport/Loading)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = advanceText,
                            onValueChange = { advanceText = it },
                            label = { Text(strings.advancePayment) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = advanceMethod == method,
                                    onClick = { advanceMethod = method },
                                    label = { Text(method.name) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(strings.notes) },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Preview Summary Card
            item {
                Surface(
                    color = RoyalBlue100,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1-Day Rental Estimate:", fontWeight = FontWeight.Medium)
                            Text(RentalCalculator.formatInr(estimatedDailyTotal), fontWeight = FontWeight.Bold, color = RoyalBlue900)
                        }
                        val adv = advanceText.toDoubleOrNull() ?: 0.0
                        val oth = otherChargesText.toDoubleOrNull() ?: 0.0
                        if (oth > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(strings.otherCharges)
                                Text(RentalCalculator.formatInr(oth))
                            }
                        }
                        if (adv > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(strings.advancePayment)
                                Text("- ${RentalCalculator.formatInr(adv)}")
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item {
                    Text(errorMsg!!, color = DangerRed, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Bottom CTA
        Surface(shadowElevation = 6.dp, color = PureWhite, modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val cust = selectedCustomer
                    val oth = otherChargesText.toDoubleOrNull() ?: 0.0
                    val adv = advanceText.toDoubleOrNull() ?: 0.0
                    when {
                        cust == null -> errorMsg = "Please select a customer"
                        draftLines.isEmpty() -> errorMsg = "Please add at least one material"
                        draftLines.any { (it.qtyText.toLongOrNull() ?: 0L) <= 0L } -> errorMsg = "Quantity must be greater than 0"
                        draftLines.any { (it.qtyText.toLongOrNull() ?: 0L) > it.material.availableQty } -> errorMsg = "Cannot rent more than available stock"
                        draftLines.any { (it.rateText.toDoubleOrNull() ?: -1.0) < 0.0 } -> errorMsg = "Enter valid rental rate"
                        oth < 0.0 || adv < 0.0 -> errorMsg = "Amounts cannot be negative"
                        else -> {
                            onSubmit(
                                cust,
                                startDateIso,
                                draftLines.map {
                                    GmRepository.DraftRentalItem(
                                        materialId = it.material.id,
                                        quantity = it.qtyText.toLong(),
                                        dailyRate = it.rateText.toDouble()
                                    )
                                },
                                oth,
                                otherChargesNote,
                                adv,
                                advanceMethod,
                                notes,
                                submissionKey
                            )
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .testTag("generate_bill_button")
            ) {
                Text(if (isBusy) strings.loading else strings.generateBill, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showCustomerPicker) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text(strings.selectCustomer, fontWeight = FontWeight.Bold) },
            text = {
                if (data.customers.isEmpty()) {
                    Text(if (isMarathi) "प्रथम 'ग्राहक' टॅबमध्ये ग्राहक जोडा." else "Add a customer in the Parties tab first.")
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(data.customers.size) { i ->
                            val c = data.customers[i]
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCustomer = c
                                        showCustomerPicker = false
                                        errorMsg = null
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(c.name, fontWeight = FontWeight.Bold)
                                    Text(c.mobile, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCustomerPicker = false }) { Text(strings.close) } }
        )
    }

    if (showMaterialPicker) {
        val availableMats = data.materials.filter { it.availableQty > 0L && draftLines.none { dl -> dl.material.id == it.id } }
        AlertDialog(
            onDismissRequest = { showMaterialPicker = false },
            title = { Text(strings.addLineItem, fontWeight = FontWeight.Bold) },
            text = {
                if (availableMats.isEmpty()) {
                    Text(if (isMarathi) "उपलब्ध स्टॉक असलेले कोणतेही साहित्य नाही." else "No materials with available stock remaining.")
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableMats.size) { i ->
                            val m = availableMats[i]
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draftLines.add(DraftLineUi(m, "1", RentalCalculator.formatNumber(m.dailyRate)))
                                        showMaterialPicker = false
                                        errorMsg = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(m.name, fontWeight = FontWeight.Bold)
                                        Text("Avail: ${m.availableQty} ${m.unit}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("${RentalCalculator.formatInr(m.dailyRate)}/d", fontWeight = FontWeight.Bold, color = RoyalBlue900)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMaterialPicker = false }) { Text(strings.close) } }
        )
    }
}
