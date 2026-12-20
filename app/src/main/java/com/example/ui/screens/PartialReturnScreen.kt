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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.domain.AppStrings
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.RentalLineItem
import com.example.ui.components.IsoDatePickerField
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900

private data class ReturnDraftUi(
    val item: RentalLineItem,
    val goodText: String = "",
    val damagedText: String = "",
    val missingText: String = ""
)

@Composable
fun PartialReturnScreen(
    rental: Rental,
    strings: AppStrings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        returnDateIso: String,
        requests: List<RentalCalculator.ReturnCalculationItem>,
        damageCharges: Double,
        notes: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var returnDateIso by remember { mutableStateOf(RentalCalculator.todayIso()) }
    var damageChargesText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pendingItems = remember(rental.id, rental.items) { rental.items.filter { it.pendingQty() > 0L } }
    val drafts = remember(pendingItems) {
        mutableStateListOf(*pendingItems.map { ReturnDraftUi(it) }.toTypedArray())
    }

    val daysInclusive = remember(rental.startDateIso, returnDateIso) {
        RentalCalculator.daysBetweenInclusive(rental.startDateIso, returnDateIso)
    }

    val previewRent = drafts.sumOf { d ->
        val total = (d.goodText.toLongOrNull() ?: 0L) + (d.damagedText.toLongOrNull() ?: 0L) + (d.missingText.toLongOrNull() ?: 0L)
        RentalCalculator.calculateLineRent(daysInclusive, d.item.dailyRate, total)
    }
    val dmgCharges = damageChargesText.toDoubleOrNull() ?: 0.0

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
            Column {
                Text(strings.partialReturnTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PureWhite)
                Text("${rental.billNumber} • ${rental.customerName}", style = MaterialTheme.typography.bodySmall, color = RoyalBlue100)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                IsoDatePickerField(
                    label = strings.returnDate,
                    dateIso = returnDateIso,
                    onDateSelected = {
                        returnDateIso = it
                        errorMsg = null
                    },
                    testTag = "return_date_picker"
                )
            }

            item {
                Surface(
                    color = Gold100,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Start: ${RentalCalculator.formatDisplayDate(rental.startDateIso)} → Return: ${RentalCalculator.formatDisplayDate(returnDateIso)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gold700,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${strings.rentalDays}: $daysInclusive days (${strings.inclusiveDayRule})",
                            style = MaterialTheme.typography.bodySmall,
                            color = Gold700
                        )
                    }
                }
            }

            itemsIndexed(drafts) { index, draft ->
                val pending = draft.item.pendingQty()
                val good = draft.goodText.toLongOrNull() ?: 0L
                val dmg = draft.damagedText.toLongOrNull() ?: 0L
                val miss = draft.missingText.toLongOrNull() ?: 0L
                val sum = good + dmg + miss
                val over = sum > pending
                val lineRent = RentalCalculator.calculateLineRent(daysInclusive, draft.item.dailyRate, sum)

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (over) DangerRed else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(draft.item.materialName, fontWeight = FontWeight.Bold)
                                Text("Pending: $pending ${draft.item.unit} • Rate: ${RentalCalculator.formatInr(draft.item.dailyRate)}/d", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (sum > 0 && !over) {
                                Text(RentalCalculator.formatInr(lineRent), fontWeight = FontWeight.Bold, color = RoyalBlue900)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.goodText,
                                onValueChange = { if (it.all(Char::isDigit)) drafts[index] = draft.copy(goodText = it) },
                                label = { Text(strings.goodQty) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.damagedText,
                                onValueChange = { if (it.all(Char::isDigit)) drafts[index] = draft.copy(damagedText = it) },
                                label = { Text(strings.damagedQty) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.missingText,
                                onValueChange = { if (it.all(Char::isDigit)) drafts[index] = draft.copy(missingText = it) },
                                label = { Text(strings.missingQty) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (sum > 0 && !over) {
                            Text(
                                "$daysInclusive days × ${RentalCalculator.formatInr(draft.item.dailyRate)} × $sum = ${RentalCalculator.formatInr(lineRent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalBlue900,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        if (over) {
                            Text("Total returning ($sum) exceeds pending ($pending)!", color = DangerRed, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = damageChargesText,
                    onValueChange = { damageChargesText = it },
                    label = { Text(strings.damageCharges) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Surface(
                    color = RoyalBlue100,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Returned Items Rent ($daysInclusive d):")
                            Text(RentalCalculator.formatInr(previewRent), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.damageCharges)
                            Text(RentalCalculator.formatInr(dmgCharges))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Settled Now:", fontWeight = FontWeight.Bold, color = RoyalBlue900)
                            Text(RentalCalculator.formatInr(previewRent + dmgCharges), fontWeight = FontWeight.Bold, color = RoyalBlue900)
                        }
                    }
                }
            }

            if (errorMsg != null) {
                item { Text(errorMsg!!, color = DangerRed, fontWeight = FontWeight.SemiBold) }
            }
        }

        Surface(shadowElevation = 6.dp, color = PureWhite, modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val reqs = drafts.map {
                        RentalCalculator.ReturnCalculationItem(
                            item = it.item,
                            returnGoodQty = it.goodText.toLongOrNull() ?: 0L,
                            damagedQty = it.damagedText.toLongOrNull() ?: 0L,
                            missingQty = it.missingText.toLongOrNull() ?: 0L
                        )
                    }.filter { it.totalReturningQty > 0L }

                    val startEpoch = RentalCalculator.epochDayFromIso(rental.startDateIso)
                    val retEpoch = RentalCalculator.epochDayFromIso(returnDateIso)

                    when {
                        retEpoch < startEpoch -> errorMsg = "Return date cannot be before ${rental.startDateIso}"
                        reqs.isEmpty() -> errorMsg = "Enter at least one quantity to return"
                        reqs.any { it.totalReturningQty > it.item.pendingQty() } -> errorMsg = "Return quantity exceeds pending stock"
                        else -> onSubmit(returnDateIso, reqs, dmgCharges.coerceAtLeast(0.0), notes)
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp)
                    .testTag("submit_return_button")
            ) {
                Text(if (isBusy) strings.loading else strings.submitReturn, fontWeight = FontWeight.Bold)
            }
        }
    }
}
