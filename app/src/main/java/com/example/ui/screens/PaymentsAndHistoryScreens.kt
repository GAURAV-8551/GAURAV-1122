package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.PaymentMethod
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.TransactionType
import com.example.ui.GmAppData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientScreenHeader
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold200
import com.example.ui.theme.Gold700
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenBg

@Composable
fun MoreMenuScreen(
    data: GmAppData,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenBackupSettings: () -> Unit
) {
    val isMarathi = strings.language == AppLanguage.MARATHI
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        GradientScreenHeader {
            Text(strings.navMore, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
            Text(data.settings.businessName.ifBlank { strings.appTitle }, style = MaterialTheme.typography.bodySmall, color = Gold200)
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MoreTile(
                    icon = Icons.Default.Payments,
                    title = strings.paymentsTitle,
                    subtitle = "${data.payments.size} receipts • Cash / UPI / Bank",
                    iconBg = SuccessGreenBg,
                    iconTint = SuccessGreen,
                    testTag = "more_payments_tile",
                    onClick = onOpenPayments
                )
            }
            item {
                MoreTile(
                    icon = Icons.Default.Assessment,
                    title = strings.reportsTitle,
                    subtitle = if (isMarathi) "दैनिक, साप्ताहिक, मासिक, नफा व खर्च" else "Income, Customer, Material, Pending & Profit",
                    iconBg = InfoBlueBg,
                    iconTint = InfoBlue,
                    testTag = "more_reports_tile",
                    onClick = onOpenReports
                )
            }
            item {
                MoreTile(
                    icon = Icons.Default.History,
                    title = strings.transactionsTitle,
                    subtitle = "${data.transactions.size} audit records",
                    iconBg = RoyalBlue100,
                    iconTint = RoyalBlue900,
                    testTag = "more_transactions_tile",
                    onClick = onOpenTransactions
                )
            }
            item {
                MoreTile(
                    icon = Icons.Default.Backup,
                    title = strings.backupSecurityTitle,
                    subtitle = if (isMarathi) "क्लाउड बॅकअप, रिस्टोअर, पिन लॉक व व्यवसाय माहिती" else "Cloud & Local Backup, Restore, PIN Lock & Profile",
                    iconBg = Gold100,
                    iconTint = Gold700,
                    testTag = "more_backup_tile",
                    onClick = onOpenBackupSettings
                )
            }
            item {
                MoreTile(
                    icon = Icons.Default.Language,
                    title = strings.changeLanguage,
                    subtitle = if (isMarathi) "सध्या: मराठी (English साठी टॅप करा)" else "Current: English (Tap for मराठी)",
                    iconBg = RoyalBlue100,
                    iconTint = RoyalBlue900,
                    testTag = "more_language_tile",
                    onClick = onToggleLanguage
                )
            }
        }
    }
}

@Composable
private fun MoreTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(iconBg, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PaymentsScreen(
    data: GmAppData,
    strings: AppStrings,
    onBack: () -> Unit,
    onPickRentalForPayment: (Rental) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var filter by remember { mutableStateOf("ALL") }
    var showPickBill by remember { mutableStateOf(false) }

    val filtered = remember(data.payments, filter) {
        if (filter == "ALL") data.payments else data.payments.filter { it.method == filter }
    }
    val totalFiltered = filtered.sumOf { it.amount }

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
                    Text(strings.paymentsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
                    Text("Total: ${RentalCalculator.formatInr(totalFiltered)}", style = MaterialTheme.typography.bodySmall, color = Gold200)
                }
                IconButton(onClick = { showPickBill = true }) {
                    Icon(Icons.Default.Add, contentDescription = strings.addPayment, tint = PureWhite)
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val opts = listOf("ALL" to strings.allBills) + PaymentMethod.entries.map { it.name to it.name }
            items(opts) { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoyalBlue900,
                        selectedLabelColor = PureWhite
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Payments,
                title = strings.noDataYet,
                actionLabel = strings.addPayment,
                onAction = { showPickBill = true },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { pay ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${pay.receiptNumber} • ${pay.customerName}", fontWeight = FontWeight.Bold)
                                Text("${pay.billNumber} • ${pay.method} • ${RentalCalculator.formatDisplayDate(pay.paymentDateIso)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (pay.referenceNo.isNotBlank()) {
                                    Text("Ref: ${pay.referenceNo}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(RentalCalculator.formatInr(pay.amount), fontWeight = FontWeight.Bold, color = SuccessGreen)
                            IconButton(
                                onClick = {
                                    val receiptText = "${data.settings.businessName.ifBlank { "GM ENTERPRISES" }}\nPAYMENT RECEIPT\nReceipt No: ${pay.receiptNumber}\nBill No: ${pay.billNumber}\nCustomer: ${pay.customerName}\nDate: ${RentalCalculator.formatDisplayDate(pay.paymentDateIso)}\nMode: ${pay.method}\nAmount: ${RentalCalculator.formatInr(pay.amount)}\nThank you!"
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, receiptText)
                                            },
                                            strings.paymentReceipt
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Receipt", tint = RoyalBlue900, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPickBill) {
        AlertDialog(
            onDismissRequest = { showPickBill = false },
            title = { Text("Select Rental Bill", fontWeight = FontWeight.Bold) },
            text = {
                if (data.rentals.isEmpty()) Text(strings.noDataYet)
                else {
                    LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(data.rentals, key = { it.id }) { r ->
                            val s = RentalCalculator.summarizeRental(r)
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showPickBill = false
                                    onPickRentalForPayment(r)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("${r.billNumber} • ${r.customerName}", fontWeight = FontWeight.Bold)
                                        Text(RentalCalculator.formatDisplayDate(r.startDateIso), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Due: ${RentalCalculator.formatInr(s.outstandingBalance)}", fontWeight = FontWeight.Bold, color = RoyalBlue900)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPickBill = false }) { Text(strings.close) } }
        )
    }
}

@Composable
fun TransactionHistoryScreen(
    data: GmAppData,
    strings: AppStrings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var typeFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(data.transactions, typeFilter) {
        if (typeFilter == "ALL") data.transactions else data.transactions.filter { it.type == typeFilter }
    }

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
                Text("${strings.transactionsTitle} (${data.transactions.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val opts = listOf("ALL" to "All") + TransactionType.entries.map { it.name to it.name.replace('_', ' ') }
            items(opts) { (key, label) ->
                FilterChip(
                    selected = typeFilter == key,
                    onClick = { typeFilter = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoyalBlue900,
                        selectedLabelColor = PureWhite
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(icon = Icons.Default.History, title = strings.noDataYet, modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRowCard(tx = tx)
                }
            }
        }
    }
}
