package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AppStrings
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.SectionTitle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold500
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun ReportsScreen(
    data: GmAppData,
    strings: AppStrings,
    onBack: () -> Unit,
    onAddExpense: (title: String, category: String, amount: Double, dateIso: String, notes: String, onDone: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableStateOf("INCOME") }
    var showExpenseDialog by remember { mutableStateOf(false) }
    val today = remember { RentalCalculator.todayIso() }

    val dailyIncome = remember(data.payments, today) { data.payments.filter { it.paymentDateIso == today }.sumOf { it.amount } }
    val weeklyIncome = remember(data.payments, today) { data.payments.filter { RentalCalculator.isWithinLastDays(it.paymentDateIso, today, 7) }.sumOf { it.amount } }
    val monthlyIncome = remember(data.payments, today) { data.payments.filter { RentalCalculator.isSameMonth(it.paymentDateIso, today) }.sumOf { it.amount } }
    val yearlyIncome = remember(data.payments, today) { data.payments.filter { RentalCalculator.isSameYear(it.paymentDateIso, today) }.sumOf { it.amount } }
    val totalExpenses = remember(data.expenses) { data.expenses.sumOf { it.amount } }
    val allIncome = remember(data.payments) { data.payments.sumOf { it.amount } }
    val netProfit = RentalCalculator.roundMoney(allIncome - totalExpenses)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
            Text(strings.reportsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite, modifier = Modifier.weight(1f))
            IconButton(onClick = { showExpenseDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = strings.addExpense, tint = Gold500)
            }
        }

        val tabs = listOf(
            "INCOME" to strings.incomeReport,
            "CUSTOMERS" to strings.customerReport,
            "MATERIALS" to strings.materialReport,
            "PENDING" to strings.pendingReport,
            "STOCK" to strings.stockReport,
            "RETURNS" to strings.returnHistory,
            "PROFIT" to strings.profitExpense
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { (key, label) ->
                FilterChip(
                    selected = tab == key,
                    onClick = { tab = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoyalBlue900,
                        selectedLabelColor = PureWhite
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            when (tab) {
                "INCOME" -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(strings.incomeReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                IncomeBarChart(
                                    values = listOf(dailyIncome, weeklyIncome, monthlyIncome, yearlyIncome),
                                    labels = listOf(strings.daily, strings.weekly, strings.monthly, strings.yearly)
                                )
                            }
                        }
                    }
                    item {
                        ReportRowCard(strings.daily, RentalCalculator.formatInr(dailyIncome), SuccessGreen)
                    }
                    item {
                        ReportRowCard(strings.weekly, RentalCalculator.formatInr(weeklyIncome), RoyalBlue900)
                    }
                    item {
                        ReportRowCard(strings.monthly, RentalCalculator.formatInr(monthlyIncome), RoyalBlue900)
                    }
                    item {
                        ReportRowCard(strings.yearly, RentalCalculator.formatInr(yearlyIncome), SuccessGreen)
                    }
                }
                "CUSTOMERS" -> {
                    items(data.customers, key = { it.id }) { cust ->
                        val bills = data.rentals.filter { it.customerId == cust.id }
                        val sums = bills.map { RentalCalculator.summarizeRental(it, today) }
                        val totalRent = sums.sumOf { it.grandTotal }
                        val paid = sums.sumOf { it.totalPaid }
                        val due = sums.sumOf { it.outstandingBalance }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("${cust.name} (${bills.size} bills)", fontWeight = FontWeight.Bold)
                                Text(cust.mobile, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Rent: ${RentalCalculator.formatInr(totalRent)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Paid: ${RentalCalculator.formatInr(paid)}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                    Text("Due: ${RentalCalculator.formatInr(due)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (due > 0) DangerRed else SuccessGreen)
                                }
                            }
                        }
                    }
                }
                "MATERIALS" -> {
                    items(data.materials, key = { it.id }) { mat ->
                        val totalRentedHistory = data.rentals.sumOf { r -> r.items.filter { it.materialId == mat.id }.sumOf { it.rentedQty } }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(mat.name, fontWeight = FontWeight.Bold)
                                    Text("${RentalCalculator.formatInr(mat.dailyRate)}/d", color = RoyalBlue900, fontWeight = FontWeight.SemiBold)
                                }
                                Text("Total rented historically: $totalRentedHistory ${mat.unit}", style = MaterialTheme.typography.bodySmall)
                                Text("Current: Avail ${mat.availableQty} | Out ${mat.rentedQty} | Dmg ${mat.damagedQty} | Miss ${mat.missingQty}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                "PENDING" -> {
                    val pendingList = data.rentals.map { it to RentalCalculator.summarizeRental(it, today) }
                        .filter { it.second.outstandingBalance > 0.01 }
                        .sortedByDescending { it.second.outstandingBalance }
                    items(pendingList, key = { it.first.id }) { (r, s) ->
                        ReportRowCard(
                            title = "${r.billNumber} • ${r.customerName}",
                            value = RentalCalculator.formatInr(s.outstandingBalance),
                            valueColor = DangerRed,
                            subtitle = "Total: ${RentalCalculator.formatInr(s.grandTotal)} | Paid: ${RentalCalculator.formatInr(s.totalPaid)}"
                        )
                    }
                }
                "STOCK" -> {
                    items(data.materials, key = { it.id }) { mat ->
                        ReportRowCard(
                            title = mat.name,
                            value = "${mat.availableQty}/${mat.totalQty}",
                            valueColor = if (mat.lowStock()) DangerRed else SuccessGreen,
                            subtitle = "Rented: ${mat.rentedQty} • Damaged: ${mat.damagedQty} • Missing: ${mat.missingQty}"
                        )
                    }
                }
                "RETURNS" -> {
                    items(data.returns, key = { it.id }) { ret ->
                        ReportRowCard(
                            title = "${ret.billNumber} • ${ret.customerName}",
                            value = RentalCalculator.formatInr(ret.returnedRentAmount + ret.damageCharges),
                            valueColor = WarningAmber,
                            subtitle = "${RentalCalculator.formatDisplayDate(ret.returnDateIso)} • ${ret.daysCharged} days • ${ret.items.joinToString { "${it.materialName}(${it.totalQty()})" }}"
                        )
                    }
                }
                "PROFIT" -> {
                    item {
                        OutlinedButton(onClick = { showExpenseDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addExpense)
                        }
                    }
                    item { ReportRowCard("Total Collected Income", RentalCalculator.formatInr(allIncome), SuccessGreen) }
                    item { ReportRowCard(strings.totalExpenses, RentalCalculator.formatInr(totalExpenses), DangerRed) }
                    item { ReportRowCard(strings.netProfit, RentalCalculator.formatInr(netProfit), if (netProfit >= 0) SuccessGreen else DangerRed) }
                    item { SectionTitle("Expenses (${data.expenses.size})") }
                    items(data.expenses, key = { it.id }) { exp ->
                        ReportRowCard(
                            title = exp.title,
                            value = RentalCalculator.formatInr(exp.amount),
                            valueColor = DangerRed,
                            subtitle = "${exp.category} • ${RentalCalculator.formatDisplayDate(exp.expenseDateIso)}"
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showExpenseDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Transport") }
        var amountText by remember { mutableStateOf("") }
        var dateIso by remember { mutableStateOf(today) }
        var notes by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text(strings.addExpense, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(strings.category) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it; err = null }, label = { Text(strings.amount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    IsoDatePickerField(label = strings.date, dateIso = dateIso, onDateSelected = { dateIso = it })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(strings.notes) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        when {
                            title.isBlank() -> err = "Enter title"
                            amt <= 0 -> err = "Enter amount > 0"
                            else -> onAddExpense(title, category, amt, dateIso, notes) { showExpenseDialog = false }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun IncomeBarChart(values: List<Double>, labels: List<String>) {
    val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = values.size.coerceAtLeast(1)
            val gap = size.width / (count * 3f)
            val barW = (size.width - gap * (count + 1)) / count
            values.forEachIndexed { idx, v ->
                val ratio = (v / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = maxOf(6f, size.height * ratio)
                val left = gap + idx * (barW + gap)
                val top = size.height - barH
                drawRoundRect(
                    color = RoyalBlue100,
                    topLeft = Offset(left, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = if (idx == 0) Gold500 else RoyalBlue900,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            labels.forEachIndexed { idx, label ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    Text(RentalCalculator.formatInr(values[idx]), style = MaterialTheme.typography.labelSmall, color = RoyalBlue900)
                }
            }
        }
    }
}

@Composable
private fun ReportRowCard(
    title: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    subtitle: String? = null
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(value, fontWeight = FontWeight.Bold, color = valueColor, style = MaterialTheme.typography.titleSmall)
        }
    }
}
