package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Customer
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientScreenHeader
import com.example.ui.components.RentalStatusBadge
import com.example.ui.components.SectionTitle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold200
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue50
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenBg

@Composable
fun CustomersScreen(
    data: GmAppData,
    strings: AppStrings,
    onSaveCustomer: (Customer, () -> Unit) -> Unit,
    onOpenRental: (String) -> Unit
) {
    val context = LocalContext.current
    val isMarathi = strings.language == AppLanguage.MARATHI
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }

    val selectedCustomer = selectedCustomerId?.let { id -> data.customers.firstOrNull { it.id == id } }
    if (selectedCustomer != null) {
        BackHandler { selectedCustomerId = null }
        CustomerDetailScreen(
            customer = selectedCustomer,
            data = data,
            strings = strings,
            onBack = { selectedCustomerId = null },
            onEdit = {
                editingCustomer = selectedCustomer
                showForm = true
            },
            onOpenRental = onOpenRental
        )
    } else {
        val today = remember { RentalCalculator.todayIso() }
        val customerRows = remember(data.customers, data.rentals, today) {
            data.customers.map { cust ->
                val custRentals = data.rentals.filter { it.customerId == cust.id }
                val summaries = custRentals.map { RentalCalculator.summarizeRental(it, today) }
                CustomerSummaryRow(
                    customer = cust,
                    billCount = custRentals.size,
                    totalRent = summaries.sumOf { it.grandTotal },
                    totalPaid = summaries.sumOf { it.totalPaid },
                    balance = summaries.sumOf { it.outstandingBalance }
                )
            }
        }
        val totalDueCount = remember(customerRows) { customerRows.count { it.balance > 0.01 } }

        val filtered = remember(customerRows, query, filter) {
            customerRows.filter { row ->
                val matchesFilter = filter == "ALL" || row.balance > 0.01
                val q = query.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    row.customer.name.lowercase().contains(q) ||
                    row.customer.mobile.contains(q) ||
                    row.customer.address.lowercase().contains(q)
                matchesFilter && matchesQuery
            }
        }

        Scaffold(
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingCustomer = null
                        showForm = true
                    },
                    icon = { Icon(Icons.Default.PersonAdd, contentDescription = strings.addCustomer) },
                    text = { Text(if (isMarathi) "ग्राहक जोडा" else "Add Customer", fontWeight = FontWeight.Bold) },
                    containerColor = RoyalBlue900,
                    contentColor = PureWhite,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("add_customer_fab")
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
                    Text(
                        text = "${strings.customersTitle} (${data.customers.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = if (isMarathi) "बाकी असलेले ग्राहक: $totalDueCount" else "With pending balance: $totalDueCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold200
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.searchCustomersHint) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.search, tint = RoyalBlue900) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedBorderColor = PureWhite,
                            unfocusedBorderColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_customer_input")
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        "ALL" to strings.allBills,
                        "DUE" to (if (isMarathi) "बाकी असलेले ($totalDueCount)" else "Balance Due ($totalDueCount)")
                    )
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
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
                        icon = Icons.Default.Groups,
                        title = strings.noDataYet,
                        subtitle = if (isMarathi) "नवीन ग्राहक जोडण्यासाठी '+ ग्राहक जोडा' दाबा." else "Tap '+ Add Customer' to save your first customer.",
                        actionLabel = strings.addCustomer,
                        onAction = {
                            editingCustomer = null
                            showForm = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filtered, key = { it.customer.id }) { row ->
                            val customer = row.customer
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCustomerId = customer.id },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(RoyalBlue100),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = customer.name.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = RoyalBlue900
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = customer.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${customer.mobile}${if (row.billCount > 0) " • ${row.billCount} bills" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.mobile}")))
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(RoyalBlue50),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Call, contentDescription = "Call", tint = RoyalBlue900, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val msg = if (isMarathi) {
                                                    "GM ENTERPRISES\nग्राहक खाते: ${customer.name}\nएकूण भाडे: ${RentalCalculator.formatInr(row.totalRent)}\nजमा: ${RentalCalculator.formatInr(row.totalPaid)}\nबाकी: ${RentalCalculator.formatInr(row.balance)}"
                                                } else {
                                                    "GM ENTERPRISES\nCustomer Statement: ${customer.name}\nTotal Rent: ${RentalCalculator.formatInr(row.totalRent)}\nTotal Paid: ${RentalCalculator.formatInr(row.totalPaid)}\nBalance Due: ${RentalCalculator.formatInr(row.balance)}"
                                                }
                                                val cleanPhone = customer.mobile.filter { it.isDigit() }
                                                val wa = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
                                                try {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa?text=${Uri.encode(msg)}")))
                                                } catch (_: Exception) {
                                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, msg)
                                                    }, "Share Statement"))
                                                }
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(WhatsAppGreenBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = "WhatsApp", tint = WhatsAppGreen, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Surface(
                                        color = RoyalBlue50,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            MiniStat(strings.totalRent, RentalCalculator.formatInr(row.totalRent), MaterialTheme.colorScheme.onSurface)
                                            MiniStat(strings.totalPaid, RentalCalculator.formatInr(row.totalPaid), SuccessGreen)
                                            MiniStat(
                                                strings.balanceDue,
                                                RentalCalculator.formatInr(row.balance),
                                                if (row.balance > 0) DangerRed else SuccessGreen
                                            )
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
    }

    if (showForm) {
        CustomerFormDialog(
            existing = editingCustomer,
            strings = strings,
            onDismiss = { showForm = false },
            onSave = { customer ->
                onSaveCustomer(customer) { showForm = false }
            }
        )
    }
}

private data class CustomerSummaryRow(
    val customer: Customer,
    val billCount: Int,
    val totalRent: Double,
    val totalPaid: Double,
    val balance: Double
)

@Composable
private fun MiniStat(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun CustomerDetailScreen(
    customer: Customer,
    data: GmAppData,
    strings: AppStrings,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenRental: (String) -> Unit
) {
    val context = LocalContext.current
    val today = remember { RentalCalculator.todayIso() }
    val rentals = remember(data.rentals, customer.id) { data.rentals.filter { it.customerId == customer.id } }
    val payments = remember(data.payments, customer.id) { data.payments.filter { it.customerId == customer.id } }
    val summaries = remember(rentals, today) { rentals.map { it to RentalCalculator.summarizeRental(it, today) } }
    val totalRent = summaries.sumOf { it.second.grandTotal }
    val totalPaid = summaries.sumOf { it.second.totalPaid }
    val balance = summaries.sumOf { it.second.outstandingBalance }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GradientScreenHeader {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
                    Text(customer.mobile, style = MaterialTheme.typography.bodySmall, color = Gold200)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = PureWhite)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (customer.address.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = RoyalBlue900, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(customer.address, style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Surface(
                            color = RoyalBlue50,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            ) {
                                MiniStat(strings.totalRent, RentalCalculator.formatInr(totalRent), MaterialTheme.colorScheme.onSurface)
                                MiniStat(strings.totalPaid, RentalCalculator.formatInr(totalPaid), SuccessGreen)
                                MiniStat(strings.balanceDue, RentalCalculator.formatInr(balance), if (balance > 0) DangerRed else SuccessGreen)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.mobile}")))
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call")
                            }
                            Button(
                                onClick = {
                                    val msg = "GM ENTERPRISES\nCustomer Statement: ${customer.name}\nTotal Rent: ${RentalCalculator.formatInr(totalRent)}\nTotal Paid: ${RentalCalculator.formatInr(totalPaid)}\nBalance Due: ${RentalCalculator.formatInr(balance)}"
                                    val cleanPhone = customer.mobile.filter { it.isDigit() }
                                    val wa = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa?text=${Uri.encode(msg)}")))
                                    } catch (_: Exception) {
                                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, msg)
                                        }, "Share Statement"))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "WhatsApp", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.whatsapp)
                            }
                        }
                    }
                }
            }

            item { SectionTitle("${strings.rentalsTitle} (${rentals.size})") }
            if (summaries.isEmpty()) {
                item { Text(strings.noDataYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(summaries, key = { it.first.id }) { (rental, summary) ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRental(rental.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = RoyalBlue900, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(rental.billNumber, fontWeight = FontWeight.Bold)
                                }
                                RentalStatusBadge(rental.resolvedStatus(), strings.language == AppLanguage.MARATHI)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${RentalCalculator.formatDisplayDate(rental.startDateIso)} • ${summary.daysRunning}d • Pend: ${summary.totalPendingQty}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${strings.grandTotal}: ${RentalCalculator.formatInr(summary.grandTotal)}", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${strings.balanceDue}: ${RentalCalculator.formatInr(summary.outstandingBalance)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (summary.outstandingBalance > 0) DangerRed else SuccessGreen
                                )
                            }
                        }
                    }
                }
            }

            item { SectionTitle("${strings.paymentHistory} (${payments.size})") }
            items(payments, key = { it.id }) { pay ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${pay.receiptNumber} • ${pay.method}", fontWeight = FontWeight.SemiBold)
                            Text("${pay.billNumber} • ${RentalCalculator.formatDisplayDate(pay.paymentDateIso)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(RentalCalculator.formatInr(pay.amount), fontWeight = FontWeight.Bold, color = SuccessGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerFormDialog(
    existing: Customer?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobile ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addCustomer else strings.editCustomer, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(strings.customerName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { if (it.length <= 15) mobile = it; error = null },
                    label = { Text(strings.mobileNumber) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_mobile_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.address) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> error = "Enter customer name"
                        mobile.trim().length < 5 -> error = "Enter valid mobile number"
                        else -> onSave(
                            (existing ?: Customer()).copy(
                                name = name.trim(),
                                mobile = mobile.trim(),
                                address = address.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                modifier = Modifier.testTag("save_customer_button")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
