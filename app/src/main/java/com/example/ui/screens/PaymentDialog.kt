package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AppStrings
import com.example.domain.PaymentMethod
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.ui.components.IsoDatePickerField
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import java.util.UUID

@Composable
fun RecordPaymentDialog(
    rental: Rental,
    strings: AppStrings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        amount: Double,
        method: PaymentMethod,
        dateIso: String,
        referenceNo: String,
        notes: String,
        idempotencyKey: String
    ) -> Unit
) {
    val today = remember { RentalCalculator.todayIso() }
    val summary = remember(rental, today) { RentalCalculator.summarizeRental(rental, today) }
    var amountText by remember {
        mutableStateOf(
            if (summary.outstandingBalance > 0) RentalCalculator.formatNumber(summary.outstandingBalance) else ""
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var paymentDate by remember { mutableStateOf(today) }
    var referenceNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val idempotencyKey = remember { UUID.randomUUID().toString().replace("-", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.addPayment, fontWeight = FontWeight.Bold)
                Text(
                    "${rental.billNumber} • ${rental.customerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${strings.balanceDue}: ${RentalCalculator.formatInr(summary.outstandingBalance)}",
                    fontWeight = FontWeight.Bold,
                    color = if (summary.outstandingBalance > 0) DangerRed else SuccessGreen
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("${strings.amount} (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = {
                                Text(
                                    when (m) {
                                        PaymentMethod.CASH -> strings.cash
                                        PaymentMethod.UPI -> strings.upi
                                        PaymentMethod.BANK -> strings.bank
                                    }
                                )
                            }
                        )
                    }
                }
                IsoDatePickerField(
                    label = strings.date,
                    dateIso = paymentDate,
                    onDateSelected = { paymentDate = it }
                )
                if (method != PaymentMethod.CASH) {
                    OutlinedTextField(
                        value = referenceNo,
                        onValueChange = { referenceNo = it },
                        label = { Text(strings.referenceNo) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) errorMsg = "Enter amount greater than 0"
                    else onSubmit(amt, method, paymentDate, referenceNo, notes, idempotencyKey)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                modifier = Modifier.testTag("save_payment_button")
            ) {
                Text(if (isBusy) strings.loading else strings.savePayment)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
