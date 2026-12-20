package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.RentalStatus
import com.example.domain.TransactionLog
import com.example.domain.TransactionType
import com.example.ui.GmAppData
import com.example.ui.components.EmptyStateView
import com.example.ui.components.KpiCard
import com.example.ui.components.RentalStatusBadge
import com.example.ui.components.SectionTitle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedBg
import com.example.ui.theme.Gold100
import com.example.ui.theme.Gold200
import com.example.ui.theme.Gold500
import com.example.ui.theme.Gold700
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue800
import com.example.ui.theme.RoyalBlue900
import com.example.ui.theme.RoyalBlue950
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenBg
import java.util.Calendar

@Composable
fun DashboardScreen(
    data: GmAppData,
    strings: AppStrings,
    isSignedIn: Boolean = false,
    onSignInClick: () -> Unit = {},
    onToggleLanguage: () -> Unit,
    onNewRental: () -> Unit,
    onOpenRentals: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenTransactions: () -> Unit,
    onAddMaterial: () -> Unit,
    onOpenReturn: ((String) -> Unit)? = null,
    onQuickPay: ((Rental) -> Unit)? = null,
    onOpenRentalDetail: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val isMarathi = strings.language == AppLanguage.MARATHI
    val today = remember { RentalCalculator.todayIso() }
    val greeting = remember(isMarathi) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> if (isMarathi) "शुभ सकाळ" else "Good Morning"
            hour < 17 -> if (isMarathi) "शुभ दुपार" else "Good Afternoon"
            else -> if (isMarathi) "शुभ संध्याकाळ" else "Good Evening"
        }
    }

    var showReturnPicker by remember { mutableStateOf(false) }
    var showPaymentPicker by remember { mutableStateOf(false) }

    val stats = remember(data, today) {
        val todayIncome = data.payments.filter { it.paymentDateIso == today }.sumOf { it.amount }
        val activeRentalsList = data.rentals.filter { it.resolvedStatus() != RentalStatus.COMPLETED }
        val returnedUnits = data.rentals.sumOf { r -> r.items.sumOf { it.totalAccountedQty() } }
        val summaryPairs = data.rentals.map { it to RentalCalculator.summarizeRental(it, today) }
        val pendingPairs = summaryPairs
            .filter { it.second.outstandingBalance > 0.01 }
            .sortedByDescending { it.second.outstandingBalance }
        val totalOutstanding = pendingPairs.sumOf { it.second.outstandingBalance.coerceAtLeast(0.0) }
        val availableStock = data.materials.sumOf { it.availableQty }
        val lowStockItems = data.materials.filter { it.lowStock() }
        val todayTxs = data.transactions.filter { it.dateIso == today }
        DashboardStats(
            todayIncome = todayIncome,
            totalCustomers = data.customers.size,
            activeRentals = activeRentalsList.size,
            activeRentalsList = activeRentalsList,
            returnedUnits = returnedUnits,
            pendingBills = pendingPairs.size,
            pendingPairs = pendingPairs,
            totalOutstanding = totalOutstanding,
            availableStock = availableStock,
            lowStockCount = lowStockItems.size,
            lowStockNames = lowStockItems.map { "${it.name} (${it.availableQty})" },
            todayTxs = todayTxs
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Executive Layered Hero Card
        item {
            Card(
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalBlue900),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner_1797767209680),
                        contentDescription = "GM Enterprises Banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.4f,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        RoyalBlue950.copy(alpha = 0.94f),
                                        RoyalBlue900.copy(alpha = 0.85f),
                                        RoyalBlue800.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp)
                    ) {
                        // Top Brand & Language Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.5.dp, Gold500.copy(alpha = 0.8f)),
                                    color = RoyalBlue950
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_gm_logo_1797767207691),
                                        contentDescription = "GM Logo",
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "$greeting!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold200
                                    )
                                    Text(
                                        text = data.settings.businessName.ifBlank { strings.appTitle },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = PureWhite.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Gold500.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_language_toggle")
                                    .clickable(onClick = onToggleLanguage)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Language,
                                        contentDescription = strings.changeLanguage,
                                        tint = Gold200,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isMarathi) "EN" else "मराठी",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // Today's Income + Optional Offline Sign-In Chip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "${strings.todayIncome} • ${RentalCalculator.formatDisplayDate(today)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold200.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = RentalCalculator.formatInr(stats.todayIncome),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                            }
                            if (!isSignedIn) {
                                Surface(
                                    color = PureWhite.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Gold500.copy(alpha = 0.75f)),
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dashboard_sign_in_chip")
                                        .clickable(onClick = onSignInClick)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.AccountCircle,
                                            contentDescription = strings.signInWithGoogle,
                                            tint = Gold200,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isMarathi) "ऑफलाइन • लॉगिन" else "Offline • Sign in",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Inline Business Pulse Strip
                        Surface(
                            color = PureWhite.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.16f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HeroMiniStat(
                                    label = strings.activeRentals,
                                    value = stats.activeRentals.toString(),
                                    onClick = onOpenRentals,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(PureWhite.copy(alpha = 0.2f))
                                )
                                HeroMiniStat(
                                    label = strings.pendingPayments,
                                    value = stats.pendingBills.toString(),
                                    onClick = onOpenPayments,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(PureWhite.copy(alpha = 0.2f))
                                )
                                HeroMiniStat(
                                    label = strings.availableStock,
                                    value = stats.availableStock.toString(),
                                    onClick = onOpenStock,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            // Gold shimmer underline
            Box(
                modifier = Modifier
                    .padding(horizontal = 36.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Gold500.copy(alpha = 0.0f), Gold500, Gold500.copy(alpha = 0.0f))
                        )
                    )
            )
        }

        // One-Tap Quick Actions Hub
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(title = if (isMarathi) "झटपट काम करा" else strings.quickActions)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Default.AddCircle,
                        label = if (isMarathi) "नवीन बिल" else strings.newRental,
                        bg = RoyalBlue900,
                        fg = PureWhite,
                        iconBg = PureWhite.copy(alpha = 0.16f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_new_rental"),
                        onClick = onNewRental
                    )
                    QuickActionTile(
                        icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                        label = if (isMarathi) "परत घ्या" else strings.recordReturn,
                        bg = PureWhite,
                        fg = WarningAmber,
                        iconBg = WarningAmberBg,
                        borderColor = WarningAmber.copy(alpha = 0.25f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_record_return"),
                        onClick = {
                            if (onOpenReturn != null && stats.activeRentalsList.isNotEmpty()) {
                                showReturnPicker = true
                            } else {
                                onOpenRentals()
                            }
                        }
                    )
                    QuickActionTile(
                        icon = Icons.Default.Payments,
                        label = if (isMarathi) "पेमेंट" else strings.addPayment,
                        bg = PureWhite,
                        fg = SuccessGreen,
                        iconBg = SuccessGreenBg,
                        borderColor = SuccessGreen.copy(alpha = 0.25f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_payment"),
                        onClick = {
                            if (onQuickPay != null && stats.pendingPairs.isNotEmpty()) {
                                showPaymentPicker = true
                            } else {
                                onOpenPayments()
                            }
                        }
                    )
                    QuickActionTile(
                        icon = Icons.Default.AddBox,
                        label = if (isMarathi) "साहित्य" else strings.addMaterial,
                        bg = PureWhite,
                        fg = Gold700,
                        iconBg = Gold100,
                        borderColor = Gold500.copy(alpha = 0.4f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_material"),
                        onClick = onAddMaterial
                    )
                }
            }
        }

        // Low-Stock Alert Banner
        if (stats.lowStockCount > 0) {
            item {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clickable(onClick = onOpenStock),
                    colors = CardDefaults.cardColors(containerColor = DangerRedBg),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DangerRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = strings.lowStockAlerts,
                                tint = DangerRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.lowStockAlerts} (${stats.lowStockCount})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                            Text(
                                text = stats.lowStockNames.take(3).joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Pending Balance Quick-Collect Strip (1-tap WhatsApp Reminder & Pay!)
        if (stats.pendingPairs.isNotEmpty()) {
            item {
                Column {
                    SectionTitle(
                        title = if (isMarathi) "येणे बाकी (${stats.pendingPairs.size})" else "Pending Collection (${stats.pendingPairs.size})",
                        actionText = strings.viewAll,
                        onAction = onOpenPayments,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(stats.pendingPairs.take(6), key = { it.first.id }) { (rental, summary) ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, Gold500.copy(alpha = 0.4f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .width(236.dp)
                                    .clickable {
                                        if (onOpenRentalDetail != null) onOpenRentalDetail(rental.id) else onOpenRentals()
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rental.customerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        RentalStatusBadge(rental.resolvedStatus(), isMarathi)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${rental.billNumber} • ${summary.daysRunning}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = RentalCalculator.formatInr(summary.outstandingBalance),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = DangerRed
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = WhatsAppGreenBg,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clickable {
                                                    val msg = if (isMarathi) {
                                                        "नमस्कार ${rental.customerName},\nGM ENTERPRISES\nबिल क्र.: ${rental.billNumber}\nबाकी रक्कम: ${RentalCalculator.formatInr(summary.outstandingBalance)}\nकृपया पेमेंट जमा करावे. धन्यवाद!"
                                                    } else {
                                                        "Hello ${rental.customerName},\nGM ENTERPRISES\nBill No: ${rental.billNumber}\nPending Balance: ${RentalCalculator.formatInr(summary.outstandingBalance)}\nKindly arrange the payment. Thank you!"
                                                    }
                                                    val cleanPhone = rental.customerMobile.filter { it.isDigit() }
                                                    val wa = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$wa?text=${Uri.encode(msg)}")))
                                                    } catch (_: Exception) {
                                                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, msg)
                                                        }, "Share Reminder"))
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = "WhatsApp", tint = WhatsAppGreen, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (isMarathi) "आठवण" else "Remind",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WhatsAppGreen,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Surface(
                                            color = RoyalBlue900,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .clickable {
                                                    if (onQuickPay != null) onQuickPay(rental) else onOpenPayments()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Payments, contentDescription = strings.addPayment, tint = PureWhite, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (isMarathi) "जमा करा" else "Pay",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PureWhite,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean 2x2 KPI Overview Grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.outstandingBalance,
                        value = RentalCalculator.formatInr(stats.totalOutstanding),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = DangerRed,
                        iconBgColor = DangerRedBg,
                        subtitle = if (stats.pendingBills > 0) "${stats.pendingBills} bills" else null,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPayments
                    )
                    KpiCard(
                        title = strings.totalCustomers,
                        value = stats.totalCustomers.toString(),
                        icon = Icons.Default.Groups,
                        accentColor = RoyalBlue900,
                        iconBgColor = RoyalBlue100,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCustomers
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = strings.returnedMaterials,
                        value = stats.returnedUnits.toString(),
                        icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                        accentColor = SuccessGreen,
                        iconBgColor = SuccessGreenBg,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRentals
                    )
                    KpiCard(
                        title = strings.availableStock,
                        value = stats.availableStock.toString(),
                        icon = Icons.Default.Inventory2,
                        accentColor = Gold700,
                        iconBgColor = Gold100,
                        subtitle = if (stats.lowStockCount > 0) "${stats.lowStockCount} low" else null,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenStock
                    )
                }
            }
        }

        // Today's Activity
        item {
            SectionTitle(
                title = "${strings.todayTransactions} (${stats.todayTxs.size})",
                actionText = strings.viewAll,
                onAction = onOpenTransactions,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (stats.todayTxs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    EmptyStateView(
                        icon = Icons.Default.TrendingUp,
                        title = strings.noTransactionsToday,
                        subtitle = if (isMarathi) "वरच्या '+ नवीन बिल' बटणावरून झटपट सुरुवात करा." else "Tap 'New Bill' above to record your first rental in seconds.",
                        actionLabel = strings.newRental,
                        onAction = onNewRental
                    )
                }
            }
        } else {
            items(stats.todayTxs.take(8), key = { it.id }) { tx ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    TransactionRowCard(tx = tx)
                }
            }
        }
    }

    // One-Tap Return Bill Picker Dialog
    if (showReturnPicker) {
        AlertDialog(
            onDismissRequest = { showReturnPicker = false },
            title = {
                Text(
                    if (isMarathi) "साहित्य परत करण्यासाठी बिल निवडा" else "Select Bill for Return",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stats.activeRentalsList, key = { it.id }) { r ->
                        val s = RentalCalculator.summarizeRental(r, today)
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showReturnPicker = false
                                    onOpenReturn?.invoke(r.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.billNumber} • ${r.customerName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (isMarathi) "बाकी साहित्य: ${s.totalPendingQty}" else "Pending qty: ${s.totalPendingQty}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                RentalStatusBadge(r.resolvedStatus(), isMarathi)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReturnPicker = false }) { Text(strings.close) } }
        )
    }

    // One-Tap Payment Bill Picker Dialog
    if (showPaymentPicker) {
        AlertDialog(
            onDismissRequest = { showPaymentPicker = false },
            title = {
                Text(
                    if (isMarathi) "पेमेंटसाठी बिल निवडा" else "Select Bill for Payment",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stats.pendingPairs, key = { it.first.id }) { (r, s) ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showPaymentPicker = false
                                    onQuickPay?.invoke(r)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.billNumber} • ${r.customerName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(RentalCalculator.formatDisplayDate(r.startDateIso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(RentalCalculator.formatInr(s.outstandingBalance), fontWeight = FontWeight.Bold, color = DangerRed)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPaymentPicker = false }) { Text(strings.close) } }
        )
    }
}

private data class DashboardStats(
    val todayIncome: Double,
    val totalCustomers: Int,
    val activeRentals: Int,
    val activeRentalsList: List<Rental>,
    val returnedUnits: Long,
    val pendingBills: Int,
    val pendingPairs: List<Pair<Rental, RentalCalculator.RentalSummary>>,
    val totalOutstanding: Double,
    val availableStock: Long,
    val lowStockCount: Int,
    val lowStockNames: List<String>,
    val todayTxs: List<TransactionLog>
)

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = PureWhite
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Gold200.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = borderColor?.let { BorderStroke(1.dp, it) },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (bg == RoyalBlue900) PureWhite else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionRowCard(tx: TransactionLog) {
    val (tint, bg) = when (tx.resolvedType()) {
        TransactionType.PAYMENT -> SuccessGreen to SuccessGreenBg
        TransactionType.RENTAL_CREATED -> InfoBlue to InfoBlueBg
        TransactionType.PARTIAL_RETURN, TransactionType.FULL_RETURN -> WarningAmber to WarningAmberBg
        TransactionType.EXPENSE -> DangerRed to DangerRedBg
        else -> RoyalBlue900 to RoyalBlue100
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (tx.resolvedType()) {
                        TransactionType.PAYMENT -> Icons.Default.Payments
                        TransactionType.PARTIAL_RETURN, TransactionType.FULL_RETURN -> Icons.AutoMirrored.Filled.AssignmentReturn
                        TransactionType.STOCK_ADJUSTMENT, TransactionType.MATERIAL_ADDED -> Icons.Default.Inventory2
                        else -> Icons.Default.ReceiptLong
                    },
                    contentDescription = tx.title,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (tx.customerName.isNotBlank()) append("${tx.customerName} • ")
                        append(tx.details)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = RentalCalculator.formatDisplayDate(tx.dateIso),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
            if (tx.amount > 0.0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = RentalCalculator.formatInr(tx.amount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
        }
    }
}
