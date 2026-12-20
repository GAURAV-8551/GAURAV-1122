package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PdfBillGenerator
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.RentalStatus
import com.example.ui.GmAppData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientScreenHeader
import com.example.ui.components.RentalStatusBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.Gold200
import com.example.ui.theme.Gold700
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue50
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.Slate200
import com.example.ui.theme.SuccessGreen

@Composable
fun RentalsScreen(
    data: GmAppData,
    strings: AppStrings,
    onNewRental: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenReturn: (String) -> Unit,
    onQuickPay: (Rental) -> Unit
) {
    val context = LocalContext.current
    val isMarathi = strings.language == AppLanguage.MARATHI
    var filter by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    val today = remember { RentalCalculator.todayIso() }

    val filtered = remember(data.rentals, filter, query) {
        data.rentals.filter { r ->
            val matchesFilter = when (filter) {
                "ACTIVE" -> r.resolvedStatus() == RentalStatus.ACTIVE
                "PARTIAL" -> r.resolvedStatus() == RentalStatus.PARTIAL_RETURN
                "COMPLETED" -> r.resolvedStatus() == RentalStatus.COMPLETED
                else -> true
            }
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                r.billNumber.lowercase().contains(q) ||
                r.customerName.lowercase().contains(q) ||
                r.customerMobile.contains(q)
            matchesFilter && matchesQuery
        }
    }

    val activeCount = remember(data.rentals) { data.rentals.count { it.resolvedStatus() != RentalStatus.COMPLETED } }
    val totalDue = remember(data.rentals, today) {
        data.rentals.sumOf { RentalCalculator.summarizeRental(it, today).outstandingBalance.coerceAtLeast(0.0) }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewRental,
                icon = { Icon(Icons.Default.Add, contentDescription = strings.newRental) },
                text = { Text(if (isMarathi) "नवीन बिल" else "New Bill", fontWeight = FontWeight.Bold) },
                containerColor = RoyalBlue900,
                contentColor = PureWhite,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("new_rental_fab")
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
                    Column {
                        Text(
                            text = "${strings.rentalsTitle} (${data.rentals.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = if (isMarathi) {
                                "सुरू: $activeCount • येणे बाकी: ${RentalCalculator.formatInr(totalDue)}"
                            } else {
                                "Active: $activeCount • Total Due: ${RentalCalculator.formatInr(totalDue)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold200
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isMarathi) "बिल क्र., नाव किंवा मोबाईल शोधा..." else "Search bill no, name or mobile...") },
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
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    "ALL" to strings.allBills,
                    "ACTIVE" to strings.activeOnly,
                    "PARTIAL" to strings.partialOnly,
                    "COMPLETED" to strings.completedOnly
                )
                items(tabs) { (key, label) ->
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
                    icon = Icons.Default.ReceiptLong,
                    title = strings.noDataYet,
                    subtitle = if (isMarathi) "नवीन भाडे बिल तयार करण्यासाठी '+ नवीन बिल' दाबा." else "Tap '+ New Bill' to generate your first rental bill.",
                    actionLabel = strings.newRental,
                    onAction = onNewRental,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { rental ->
                        val summary = remember(rental, today) { RentalCalculator.summarizeRental(rental, today) }
                        val totalRented = remember(rental) { rental.items.sumOf { it.rentedQty }.coerceAtLeast(1L) }
                        val returnedQty = remember(rental) { rental.items.sumOf { it.totalAccountedQty() } }
                        val returnProgress = (returnedQty.toFloat() / totalRented.toFloat()).coerceIn(0f, 1f)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDetail(rental.id) },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rental.customerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rental.billNumber} • ${RentalCalculator.formatDisplayDate(rental.startDateIso)} • ${summary.daysRunning}d",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RentalStatusBadge(rental.resolvedStatus(), isMarathi)
                                }

                                Spacer(Modifier.height(10.dp))

                                // Visual Return Progress
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = rental.items.joinToString(", ") { "${it.materialName} (${it.pendingQty()})" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isMarathi) "परत: $returnedQty/$totalRented" else "Returned: $returnedQty/$totalRented",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (returnProgress >= 1f) SuccessGreen else RoyalBlue900
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { returnProgress },
                                    color = if (returnProgress >= 1f) SuccessGreen else RoyalBlue900,
                                    trackColor = Slate200,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50.dp))
                                )

                                Spacer(Modifier.height(10.dp))

                                // Clean Tonal Summary Box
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
                                        Column {
                                            Text(strings.grandTotal, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(RentalCalculator.formatInr(summary.grandTotal), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(strings.totalPaid, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(RentalCalculator.formatInr(summary.totalPaid), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = SuccessGreen)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(strings.balanceDue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                RentalCalculator.formatInr(summary.outstandingBalance),
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (summary.outstandingBalance > 0) DangerRed else SuccessGreen
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (summary.totalPendingQty > 0) {
                                        OutlinedButton(
                                            onClick = { onOpenReturn(rental.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isMarathi) "परत" else "Return", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onQuickPay(rental) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isMarathi) "पेमेंट" else "Pay", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(
                                        onClick = {
                                            val pdf = PdfBillGenerator.generateRentalBillPdf(
                                                context,
                                                data.settings,
                                                rental,
                                                data.returns.filter { it.rentalId == rental.id },
                                                data.payments.filter { it.rentalId == rental.id },
                                                today
                                            )
                                            PdfBillGenerator.sharePdf(context, pdf, "GM Enterprises Bill ${rental.billNumber}")
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(com.example.ui.theme.Gold100),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = strings.pdfBill, tint = Gold700, modifier = Modifier.size(20.dp))
                                        }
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
