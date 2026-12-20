package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GmRepository
import com.example.data.LocalGmRepository
import com.example.data.PreferencesManager
import com.example.domain.AppLanguage
import com.example.domain.Rental
import com.example.domain.stringsFor
import com.example.ui.GmViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutGoogle
import com.example.ui.components.AdminPinLockOverlay
import com.example.ui.screens.BackupSettingsScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MaterialsScreen
import com.example.ui.screens.MoreMenuScreen
import com.example.ui.screens.NewRentalScreen
import com.example.ui.screens.PartialReturnScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.RecordPaymentDialog
import com.example.ui.screens.RentalDetailScreen
import com.example.ui.screens.RentalsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.theme.GMEnterprisesTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import android.util.Log

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GMEnterprisesTheme {
                GmRootApp()
            }
        }
    }
}

private enum class MainTab { DASHBOARD, RENTALS, PARTIES, STOCK, MORE }

private sealed interface SubRoute {
    data object None : SubRoute
    data object NewRental : SubRoute
    data class RentalDetail(val rentalId: String) : SubRoute
    data class PartialReturn(val rentalId: String) : SubRoute
    data object Payments : SubRoute
    data object Reports : SubRoute
    data object Transactions : SubRoute
    data object BackupSettings : SubRoute
}

@Composable
private fun GmRootApp() {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesManager(context.applicationContext) }
    val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val scope = rememberCoroutineScope()

    val firebaseAuth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            Firebase.auth
        }.onFailure { err ->
            Log.w("GmRootApp", "FirebaseAuth unavailable at startup; running offline", err)
        }.getOrNull()
    }

    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
    var showSignInScreen by remember { mutableStateOf(false) }
    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    showSignInScreen = false
                }
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (showSignInScreen && user == null) {
        AuthScreen(
            language = language,
            onToggleLanguage = {
                val next = if (language == AppLanguage.ENGLISH) AppLanguage.MARATHI else AppLanguage.ENGLISH
                scope.launch { prefs.setLanguage(next) }
            },
            onAuthSuccess = {
                currentUser = firebaseAuth?.currentUser
                showSignInScreen = false
            },
            onSkip = { showSignInScreen = false }
        )
    } else {
        val sessionKey = user?.uid ?: "local"
        key(sessionKey) {
            GmMainApp(
                currentUserId = user?.uid,
                userEmail = user?.email ?: "",
                onOpenSignIn = { showSignInScreen = true }
            )
        }
    }
}

@Composable
private fun GmMainApp(
    currentUserId: String?,
    userEmail: String,
    onOpenSignIn: () -> Unit
) {
    val isSignedIn = currentUserId != null
    val sessionKey = currentUserId ?: "local"
    val vm: GmViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val localRepo = LocalGmRepository(app.applicationContext)
                val repo = if (currentUserId != null) {
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    GmRepository(db)
                } else {
                    localRepo
                }
                GmViewModel(
                    repository = repo,
                    prefs = PreferencesManager(app.applicationContext),
                    currentUserId = sessionKey,
                    localRepo = localRepo
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by vm.appData.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val errorBanner by vm.errorBanner.collectAsStateWithLifecycle()
    val autoBackupEnabled by vm.autoBackupEnabled.collectAsStateWithLifecycle()
    val lastAutoBackupTime by vm.lastAutoBackupTime.collectAsStateWithLifecycle()
    val pinEnabled by vm.pinEnabled.collectAsStateWithLifecycle()
    val hasLocalRecordsToUpload by vm.hasLocalRecordsToUpload.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    var openAddMaterialFlag by remember { mutableStateOf(false) }
    var paymentTargetRental by remember { mutableStateOf<Rental?>(null) }
    var unlockedThisSession by remember { mutableStateOf(false) }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }
    LaunchedEffect(errorBanner) {
        errorBanner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearError()
        }
    }

    if (pinEnabled && !unlockedThisSession) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            AdminPinLockOverlay(
                isMarathi = language == AppLanguage.MARATHI,
                onVerify = { vm.verifyPin(it) },
                onUnlocked = { unlockedThisSession = true }
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        val navItems = listOf(
            Triple(MainTab.DASHBOARD, strings.navDashboard, Icons.Filled.Home to Icons.Outlined.Home),
            Triple(MainTab.RENTALS, strings.navRentals, Icons.Filled.ReceiptLong to Icons.Outlined.ReceiptLong),
            Triple(MainTab.PARTIES, strings.navParties, Icons.Filled.Groups to Icons.Outlined.Groups),
            Triple(MainTab.STOCK, strings.navStock, Icons.Filled.Inventory2 to Icons.Outlined.Inventory2),
            Triple(MainTab.MORE, strings.navMore, Icons.Filled.Menu to Icons.Outlined.Menu)
        )

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded && subRoute == SubRoute.None) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 8.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    subRoute = SubRoute.None
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RoyalBlue900,
                                    selectedTextColor = RoyalBlue900,
                                    indicatorColor = RoyalBlue100
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && subRoute == SubRoute.None) {
                    NavigationRail(containerColor = PureWhite) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    subRoute = SubRoute.None
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (data.isLoading) {
                        CircularProgressIndicator(
                            color = RoyalBlue900,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        when (val route = subRoute) {
                            SubRoute.None -> when (currentTab) {
                                MainTab.DASHBOARD -> DashboardScreen(
                                    data = data,
                                    strings = strings,
                                    isSignedIn = isSignedIn,
                                    onSignInClick = onOpenSignIn,
                                    onToggleLanguage = { vm.toggleLanguage() },
                                    onNewRental = { subRoute = SubRoute.NewRental },
                                    onOpenRentals = { currentTab = MainTab.RENTALS },
                                    onOpenCustomers = { currentTab = MainTab.PARTIES },
                                    onOpenStock = { currentTab = MainTab.STOCK },
                                    onOpenPayments = { subRoute = SubRoute.Payments },
                                    onOpenTransactions = { subRoute = SubRoute.Transactions },
                                    onAddMaterial = {
                                        openAddMaterialFlag = true
                                        currentTab = MainTab.STOCK
                                    },
                                    onOpenReturn = { id ->
                                        currentTab = MainTab.RENTALS
                                        subRoute = SubRoute.PartialReturn(id)
                                    },
                                    onQuickPay = { rental -> paymentTargetRental = rental },
                                    onOpenRentalDetail = { id ->
                                        currentTab = MainTab.RENTALS
                                        subRoute = SubRoute.RentalDetail(id)
                                    }
                                )
                                MainTab.RENTALS -> RentalsScreen(
                                    data = data,
                                    strings = strings,
                                    onNewRental = { subRoute = SubRoute.NewRental },
                                    onOpenDetail = { id -> subRoute = SubRoute.RentalDetail(id) },
                                    onOpenReturn = { id -> subRoute = SubRoute.PartialReturn(id) },
                                    onQuickPay = { rental -> paymentTargetRental = rental }
                                )
                                MainTab.PARTIES -> CustomersScreen(
                                    data = data,
                                    strings = strings,
                                    onSaveCustomer = { cust, done -> vm.saveCustomer(context, cust, done) },
                                    onOpenRental = { id ->
                                        currentTab = MainTab.RENTALS
                                        subRoute = SubRoute.RentalDetail(id)
                                    }
                                )
                                MainTab.STOCK -> MaterialsScreen(
                                    data = data,
                                    strings = strings,
                                    openAddOnStart = openAddMaterialFlag,
                                    onConsumeOpenAdd = { openAddMaterialFlag = false },
                                    onSaveMaterial = { mat, done -> vm.saveMaterial(context, mat, done) },
                                    onAdjustStock = { id, type, qty, reason, done ->
                                        vm.adjustStock(context, id, type, qty, reason, done)
                                    }
                                )
                                MainTab.MORE -> MoreMenuScreen(
                                    data = data,
                                    strings = strings,
                                    onToggleLanguage = { vm.toggleLanguage() },
                                    onOpenPayments = { subRoute = SubRoute.Payments },
                                    onOpenReports = { subRoute = SubRoute.Reports },
                                    onOpenTransactions = { subRoute = SubRoute.Transactions },
                                    onOpenBackupSettings = { subRoute = SubRoute.BackupSettings }
                                )
                            }
                            SubRoute.NewRental -> NewRentalScreen(
                                data = data,
                                strings = strings,
                                isBusy = isBusy,
                                onBack = { subRoute = SubRoute.None },
                                onSubmit = { cust, start, items, other, otherNote, adv, advMethod, notes, key ->
                                    vm.createRental(
                                        context, cust, start, items, other, otherNote, adv, advMethod, notes, key
                                    ) {
                                        currentTab = MainTab.RENTALS
                                        subRoute = SubRoute.None
                                    }
                                }
                            )
                            is SubRoute.RentalDetail -> {
                                val rental = data.rentals.firstOrNull { it.id == route.rentalId }
                                if (rental != null) {
                                    RentalDetailScreen(
                                        rental = rental,
                                        data = data,
                                        strings = strings,
                                        onBack = { subRoute = SubRoute.None },
                                        onOpenReturn = { subRoute = SubRoute.PartialReturn(rental.id) },
                                        onRecordPayment = { paymentTargetRental = rental },
                                        onUpdateCharges = { oth, note, notes, done ->
                                            vm.updateCharges(context, rental.id, oth, note, notes, done)
                                        }
                                    )
                                } else {
                                    LaunchedEffect(route) { subRoute = SubRoute.None }
                                }
                            }
                            is SubRoute.PartialReturn -> {
                                val rental = data.rentals.firstOrNull { it.id == route.rentalId }
                                if (rental != null) {
                                    PartialReturnScreen(
                                        rental = rental,
                                        strings = strings,
                                        isBusy = isBusy,
                                        onBack = { subRoute = SubRoute.RentalDetail(rental.id) },
                                        onSubmit = { retDate, reqs, dmg, notes ->
                                            vm.recordReturn(context, rental.id, retDate, reqs, dmg, notes) {
                                                subRoute = SubRoute.RentalDetail(rental.id)
                                            }
                                        }
                                    )
                                } else {
                                    LaunchedEffect(route) { subRoute = SubRoute.None }
                                }
                            }
                            SubRoute.Payments -> PaymentsScreen(
                                data = data,
                                strings = strings,
                                onBack = { subRoute = SubRoute.None },
                                onPickRentalForPayment = { r -> paymentTargetRental = r }
                            )
                            SubRoute.Reports -> ReportsScreen(
                                data = data,
                                strings = strings,
                                onBack = { subRoute = SubRoute.None },
                                onAddExpense = { title, cat, amt, dateIso, notes, done ->
                                    vm.addExpense(context, title, cat, amt, dateIso, notes, done)
                                }
                            )
                            SubRoute.Transactions -> TransactionHistoryScreen(
                                data = data,
                                strings = strings,
                                onBack = { subRoute = SubRoute.None }
                            )
                            SubRoute.BackupSettings -> BackupSettingsScreen(
                                data = data,
                                strings = strings,
                                isSignedIn = isSignedIn,
                                userEmail = userEmail,
                                hasLocalRecordsToUpload = hasLocalRecordsToUpload,
                                autoBackupEnabled = autoBackupEnabled,
                                lastAutoBackupTime = lastAutoBackupTime,
                                pinEnabled = pinEnabled,
                                onBack = { subRoute = SubRoute.None },
                                onToggleLanguage = { vm.toggleLanguage() },
                                onSaveSettings = { vm.saveSettings(it) },
                                onToggleAutoBackup = { vm.setAutoBackupEnabled(it) },
                                onSaveLocalBackupNow = { vm.triggerLocalBackup(context) },
                                onSaveCloudBackup = { vm.triggerCloudBackup(it) },
                                onRestoreJson = { vm.restoreFromJson(it) },
                                onSetPin = { vm.setAdminPin(it) },
                                onDisablePin = { vm.disableAdminPin() },
                                onSignInClick = onOpenSignIn,
                                onUploadLocalToCloud = { vm.uploadLocalDataToCloud() },
                                onSignOut = {
                                    signOutGoogle(context = context, scope = scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    paymentTargetRental?.let { target ->
        val freshRental = data.rentals.firstOrNull { it.id == target.id } ?: target
        RecordPaymentDialog(
            rental = freshRental,
            strings = strings,
            isBusy = isBusy,
            onDismiss = { paymentTargetRental = null },
            onSubmit = { amt, method, dateIso, refNo, notes, key ->
                vm.recordPayment(context, freshRental.id, amt, method, dateIso, refNo, notes, key) {
                    paymentTargetRental = null
                }
            }
        )
    }
}
