package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PdfBillGenerator
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.ui.GmAppData
import com.example.ui.components.GoldAccentTag
import com.example.ui.components.RentalStatusBadge
import com.example.ui.components.SectionTitle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WhatsAppGreen

@Composable
fun RentalDetailScreen(
    rental: Rental,
    data: GmAppData,
    strings: AppStrings,
    onBack: () -> Unit,
    onOpenReturn: () -> Unit,
    onRecordPayment: () -> Unit,
    onUpdateCharges: (Double, String, String, () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isMarathi = strings.language == AppLanguage.MARATHI
    val today = remember { RentalCalculator.todayIso() }
    val summary = remember(rental, today) { RentalCalculator.summarizeRental(rental, today) }
    val returns = remember(data.returns, rental.id) { data.returns.filter { it.rentalId == rental.id }.sortedByDescending { it.returnDateIso } }
    val payments = remember(data.payments, rental.id) { data.payments.filter { it.rentalId == rental.id }.sortedByDescending { it.paymentDateIso } }
    var showEditCharges by remember { mutableStateOf(false) }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(rental.billNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PureWhite)
                Text(rental.customerName, style = MaterialTheme.typography.bodySmall, color = RoyalBlue100)
            }
            IconButton(onClick = { showEditCharges = true }) {
                Icon(Icons.Default.Edit, contentDescription = strings.modifyCharges, tint = PureWhite)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Bill Summary Hero
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RentalStatusBadge(rental.resolvedStatus(), isMarathi)
                            GoldAccentTag("${summary.daysRunning} ${if (isMarathi) "दिवस (परत दिवस धरून)" else "days (incl. return)"}")
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("${strings.startDate}: ${RentalCalculator.formatDisplayDate(rental.startDateIso)}", style = MaterialTheme.typography.bodyMedium)
                        Text("${strings.mobileNumber}: ${rental.customerMobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (rental.notes.isNotBlank()) {
                            Text("${strings.notes}: ${rental.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                        BillAmountRow(strings.settledRent, RentalCalculator.formatInr(summary.settledReturnRent))
                        BillAmountRow(strings.runningRent, RentalCalculator.formatInr(summary.activePendingRent))
                        if (summary.otherCharges > 0) {
                            BillAmountRow(strings.otherCharges, RentalCalculator.formatInr(summary.otherCharges))
                        }
                        if (summary.damageCharges > 0) {
                            BillAmountRow(strings.damageCharges, RentalCalculator.formatInr(summary.damageCharges))
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        BillAmountRow(strings.grandTotal, RentalCalculator.formatInr(summary.grandTotal), bold = true, valueColor = RoyalBlue900)
                        BillAmountRow(strings.totalPaid, "- ${RentalCalculator.formatInr(summary.totalPaid)}", valueColor = SuccessGreen)
                        BillAmountRow(
                            strings.balanceDue,
                            RentalCalculator.formatInr(summary.outstandingBalance),
                            bold = true,
                            valueColor = if (summary.outstandingBalance > 0) DangerRed else SuccessGreen
                        )
                    }
                }
            }

            // PDF / Print / WhatsApp Buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val pdf = PdfBillGenerator.generateRentalBillPdf(context, data.settings, rental, returns, payments, today)
                            PdfBillGenerator.sharePdf(context, pdf, "GM Enterprises Bill ${rental.billNumber}")
                        },
                        modifier = Modifier.weight(1f).testTag("share_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Gold700, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pdfBill, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val pdf = PdfBillGenerator.generateRentalBillPdf(context, data.settings, rental, returns, payments, today)
                            PdfBillGenerator.printPdfFile(context, pdf, "GM_${rental.billNumber}")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.print, maxLines = 1)
                    }
                    Button(
                        onClick = { PdfBillGenerator.shareWhatsAppBillSummary(context, data.settings, rental, today) },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WA", maxLines = 1)
                    }
                }
            }

            // Action Buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (summary.totalPendingQty > 0) {
                        Button(
                            onClick = onOpenReturn,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_partial_return_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.recordReturn)
                        }
                    }
                    Button(
                        onClick = onRecordPayment,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_payment_button")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addPayment)
                    }
                }
            }

            // Line Items
            item { SectionTitle("${strings.materialsTitle} (${rental.items.size})") }
            items(rental.items) { item ->
                val pending = item.pendingQty()
                val livePendingRent = if (pending > 0) RentalCalculator.calculateLineRent(summary.daysRunning, item.dailyRate, pending) else 0.0
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.materialName, fontWeight = FontWeight.Bold)
                            Text("${RentalCalculator.formatInr(item.dailyRate)}/${item.unit}/d", color = Gold700, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Rented: ${item.rentedQty}", style = MaterialTheme.typography.bodySmall)
                            Text("Returned: ${item.returnedQty}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                            Text("Dmg/Miss: ${item.damagedReturnedQty + item.missingReturnedQty}", style = MaterialTheme.typography.bodySmall, color = DangerRed)
                            Text("Pending: $pending", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (pending > 0) RoyalBlue900 else SuccessGreen)
                        }
                        if (pending > 0) {
                            Text(
                                text = "Running: ${summary.daysRunning}d × ${RentalCalculator.formatInr(item.dailyRate)} × $pending = ${RentalCalculator.formatInr(livePendingRent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalBlue900,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            // Return History
            item { SectionTitle("${strings.returnHistory} (${returns.size})") }
            if (returns.isEmpty()) {
                item { Text(strings.noDataYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(returns, key = { it.id }) { ret ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(RentalCalculator.formatDisplayDate(ret.returnDateIso), fontWeight = FontWeight.Bold)
                                Text(RentalCalculator.formatInr(ret.returnedRentAmount + ret.damageCharges), fontWeight = FontWeight.Bold, color = RoyalBlue900)
                            }
                            Text("Days charged (incl. return day): ${ret.daysCharged}", style = MaterialTheme.typography.labelSmall, color = Gold700)
                            ret.items.forEach { li ->
                                Text("• ${li.materialName}: Good ${li.returnedGoodQty}, Dmg ${li.damagedQty}, Miss ${li.missingQty} = ${RentalCalculator.formatInr(li.lineRent)}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (ret.damageCharges > 0) {
                                Text("Damage Charges: ${RentalCalculator.formatInr(ret.damageCharges)}", style = MaterialTheme.typography.bodySmall, color = DangerRed)
                            }
                        }
                    }
                }
            }

            // Payment History
            item { SectionTitle("${strings.paymentHistory} (${payments.size})") }
            if (payments.isEmpty()) {
                item { Text(strings.noDataYet, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(payments, key = { it.id }) { pay ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${pay.receiptNumber} • ${pay.method}", fontWeight = FontWeight.Bold)
                                Text("${RentalCalculator.formatDisplayDate(pay.paymentDateIso)}${if (pay.referenceNo.isNotBlank()) " • ${pay.referenceNo}" else ""}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(RentalCalculator.formatInr(pay.amount), fontWeight = FontWeight.Bold, color = SuccessGreen)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showEditCharges) {
        var otherText by remember { mutableStateOf(RentalCalculator.formatNumber(rental.otherCharges)) }
        var otherNote by remember { mutableStateOf(rental.otherChargesNote) }
        var notesText by remember { mutableStateOf(rental.notes) }
        AlertDialog(
            onDismissRequest = { showEditCharges = false },
            title = { Text(strings.modifyCharges, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = otherText,
                        onValueChange = { otherText = it },
                        label = { Text(strings.otherCharges) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = otherNote,
                        onValueChange = { otherNote = it },
                        label = { Text("Charge Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text(strings.notes) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = otherText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: rental.otherCharges
                        onUpdateCharges(amt, otherNote, notesText) { showEditCharges = false }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditCharges = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun BillAmountRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
