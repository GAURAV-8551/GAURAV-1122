package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupBundle
import com.example.data.BackupManager
import com.example.data.GmDataSource
import com.example.data.GmRepository
import com.example.data.LocalGmRepository
import com.example.data.PreferencesManager
import com.example.domain.AdjustmentType
import com.example.domain.AppLanguage
import com.example.domain.BusinessSettings
import com.example.domain.CloudBackup
import com.example.domain.Customer
import com.example.domain.Expense
import com.example.domain.Material
import com.example.domain.Payment
import com.example.domain.PaymentMethod
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.ReturnRecord
import com.example.domain.StockAdjustment
import com.example.domain.TransactionLog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GmAppData(
    val settings: BusinessSettings = BusinessSettings(),
    val customers: List<Customer> = emptyList(),
    val materials: List<Material> = emptyList(),
    val rentals: List<Rental> = emptyList(),
    val returns: List<ReturnRecord> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val stockAdjustments: List<StockAdjustment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val transactions: List<TransactionLog> = emptyList(),
    val backups: List<CloudBackup> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
) {
    fun toBackupBundle(): BackupBundle = BackupBundle(
        settings = settings,
        customers = customers,
        materials = materials,
        rentals = rentals,
        returns = returns,
        payments = payments,
        stockAdjustments = stockAdjustments,
        expenses = expenses,
        transactions = transactions
    )
}

class GmViewModel(
    private val repository: GmDataSource,
    private val prefs: PreferencesManager,
    private val currentUserId: String,
    private val localRepo: LocalGmRepository? = null
) : ViewModel() {

    val isCloudBacked: Boolean = repository.isCloudBacked

    private val _hasLocalRecordsToUpload = MutableStateFlow(
        repository.isCloudBacked && (localRepo?.hasRecords() == true)
    )
    val hasLocalRecordsToUpload: StateFlow<Boolean> = _hasLocalRecordsToUpload.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    val language: StateFlow<AppLanguage> = prefs.languageFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        AppLanguage.ENGLISH
    )

    val autoBackupEnabled: StateFlow<Boolean> = prefs.autoBackupEnabledFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        true
    )

    val pinEnabled: StateFlow<Boolean> = prefs.pinEnabledFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        false
    )

    val pinHash: StateFlow<String> = prefs.pinHashFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        ""
    )

    val lastAutoBackupTime: StateFlow<String> = prefs.lastAutoBackupTimeFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        ""
    )

    private fun <T> Flow<T>.unwrapFirestoreErrors(fallback: T, tag: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Stream error in $tag", root)
            _errorBanner.value = root.message ?: "Sync error in $tag"
            emit(fallback)
        }

    private val partA = combine(
        repository.observeSettings(currentUserId).unwrapFirestoreErrors(BusinessSettings(userId = currentUserId), "settings"),
        repository.observeCustomers(currentUserId).unwrapFirestoreErrors(emptyList(), "customers"),
        repository.observeMaterials(currentUserId).unwrapFirestoreErrors(emptyList(), "materials"),
        repository.observeRentals(currentUserId).unwrapFirestoreErrors(emptyList(), "rentals"),
        repository.observeReturns(currentUserId).unwrapFirestoreErrors(emptyList(), "returns")
    ) { settings, customers, materials, rentals, returns ->
        PartA(
            settings = settings,
            customers = customers.sortedBy { it.name.lowercase() },
            materials = materials.sortedBy { it.name.lowercase() },
            rentals = rentals.sortedByDescending { it.billNumber },
            returns = returns.sortedByDescending { it.returnDateIso }
        )
    }

    private val partB = combine(
        repository.observePayments(currentUserId).unwrapFirestoreErrors(emptyList(), "payments"),
        repository.observeStockAdjustments(currentUserId).unwrapFirestoreErrors(emptyList(), "stock_adjustments"),
        repository.observeExpenses(currentUserId).unwrapFirestoreErrors(emptyList(), "expenses"),
        repository.observeTransactions(currentUserId).unwrapFirestoreErrors(emptyList(), "transactions"),
        repository.observeBackups(currentUserId).unwrapFirestoreErrors(emptyList(), "backups")
    ) { payments, adjustments, expenses, txs, backups ->
        PartB(
            payments = payments.sortedByDescending { it.paymentDateIso },
            adjustments = adjustments.sortedByDescending { it.createdAt?.seconds ?: 0L },
            expenses = expenses.sortedByDescending { it.expenseDateIso },
            transactions = txs.sortedByDescending { it.createdAt?.seconds ?: 0L },
            backups = backups.sortedByDescending { it.createdAt?.seconds ?: 0L }
        )
    }

    val appData: StateFlow<GmAppData> = combine(partA, partB) { a, b ->
        GmAppData(
            settings = a.settings,
            customers = a.customers,
            materials = a.materials,
            rentals = a.rentals,
            returns = a.returns,
            payments = b.payments,
            stockAdjustments = b.adjustments,
            expenses = b.expenses,
            transactions = b.transactions,
            backups = b.backups,
            isLoading = false,
            errorMessage = _errorBanner.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = GmAppData(isLoading = true)
    )

    private data class PartA(
        val settings: BusinessSettings,
        val customers: List<Customer>,
        val materials: List<Material>,
        val rentals: List<Rental>,
        val returns: List<ReturnRecord>
    )

    private data class PartB(
        val payments: List<Payment>,
        val adjustments: List<StockAdjustment>,
        val expenses: List<Expense>,
        val transactions: List<TransactionLog>,
        val backups: List<CloudBackup>
    )

    fun clearToast() { _toastMessage.value = null }
    fun clearError() { _errorBanner.value = null }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.ENGLISH) AppLanguage.MARATHI else AppLanguage.ENGLISH
        setLanguage(next)
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(lang)
            repository.updateLanguage(lang)
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoBackupEnabled(enabled) }
    }

    fun setAdminPin(pin: String) {
        viewModelScope.launch {
            prefs.setAdminPin(pin)
            _toastMessage.value = if (language.value == AppLanguage.MARATHI) "अ‍ॅडमिन पिन लॉक सुरू झाले" else "Admin PIN lock enabled"
        }
    }

    fun disableAdminPin() {
        viewModelScope.launch {
            prefs.clearAdminPin()
            _toastMessage.value = if (language.value == AppLanguage.MARATHI) "अ‍ॅडमिन पिन लॉक बंद झाले" else "Admin PIN lock disabled"
        }
    }

    fun verifyPin(pin: String): Boolean = prefs.verifyPin(pin, pinHash.value)

    private fun runMutation(
        successMessage: String,
        contextForAutoBackup: Context? = null,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<*>
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = block()
                res.onSuccess {
                    _toastMessage.value = successMessage
                    if (contextForAutoBackup != null && autoBackupEnabled.value) {
                        saveLocalBackupQuietly(contextForAutoBackup)
                    }
                    onSuccess()
                }.onFailure { err ->
                    _errorBanner.value = err.message ?: "Operation failed"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun saveLocalBackupQuietly(context: Context) {
        try {
            val json = BackupManager.serializeToJson(appData.value.toBackupBundle())
            val stamp = BackupManager.saveAutoLocalBackup(context, json)
            prefs.setLastAutoBackupTime(stamp)
        } catch (e: Exception) {
            Log.w(TAG, "Auto local backup failed", e)
        }
    }

    fun saveSettings(settings: BusinessSettings, onSuccess: () -> Unit = {}) {
        runMutation("Business profile saved", onSuccess = onSuccess) {
            repository.saveSettings(settings)
        }
    }

    fun saveCustomer(context: Context, customer: Customer, onSuccess: () -> Unit = {}) {
        runMutation(
            successMessage = if (customer.id.isBlank()) "Customer added" else "Customer updated",
            contextForAutoBackup = context,
            onSuccess = onSuccess
        ) { repository.saveCustomer(customer) }
    }

    fun saveMaterial(context: Context, material: Material, onSuccess: () -> Unit = {}) {
        runMutation(
            successMessage = if (material.id.isBlank()) "Material added" else "Material updated",
            contextForAutoBackup = context,
            onSuccess = onSuccess
        ) { repository.saveMaterial(material) }
    }

    fun adjustStock(
        context: Context,
        materialId: String,
        type: AdjustmentType,
        qty: Long,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Stock adjusted", contextForAutoBackup = context, onSuccess = onSuccess) {
            repository.adjustMaterialStock(materialId, type, qty, reason)
        }
    }

    fun createRental(
        context: Context,
        customer: Customer,
        startDateIso: String,
        items: List<GmRepository.DraftRentalItem>,
        otherCharges: Double,
        otherChargesNote: String,
        advanceAmount: Double,
        advanceMethod: PaymentMethod,
        notes: String,
        idempotencyKey: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = repository.createRentalBill(
                    customer, startDateIso, items, otherCharges, otherChargesNote,
                    advanceAmount, advanceMethod, notes, idempotencyKey
                )
                res.onSuccess { billNo ->
                    _toastMessage.value = "Bill $billNo created"
                    if (autoBackupEnabled.value) saveLocalBackupQuietly(context)
                    onSuccess(billNo)
                }.onFailure { err ->
                    _errorBanner.value = err.message ?: "Failed to create rental bill"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun recordReturn(
        context: Context,
        rentalId: String,
        returnDateIso: String,
        requests: List<RentalCalculator.ReturnCalculationItem>,
        damageCharges: Double,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        runMutation(
            successMessage = "Return saved & stock updated",
            contextForAutoBackup = context,
            onSuccess = onSuccess
        ) {
            repository.recordPartialReturn(rentalId, returnDateIso, requests, damageCharges, notes)
        }
    }

    fun recordPayment(
        context: Context,
        rentalId: String,
        amount: Double,
        method: PaymentMethod,
        dateIso: String,
        referenceNo: String,
        notes: String,
        idempotencyKey: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = repository.recordPayment(rentalId, amount, method, dateIso, referenceNo, notes, idempotencyKey)
                res.onSuccess { rcp ->
                    _toastMessage.value = "Payment recorded ($rcp)"
                    if (autoBackupEnabled.value) saveLocalBackupQuietly(context)
                    onSuccess(rcp)
                }.onFailure { err ->
                    _errorBanner.value = err.message ?: "Payment failed"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateCharges(
        context: Context,
        rentalId: String,
        otherCharges: Double,
        otherChargesNote: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Bill updated", contextForAutoBackup = context, onSuccess = onSuccess) {
            repository.updateRentalChargesAndNotes(rentalId, otherCharges, otherChargesNote, notes)
        }
    }

    fun addExpense(
        context: Context,
        title: String,
        category: String,
        amount: Double,
        dateIso: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        runMutation("Expense recorded", contextForAutoBackup = context, onSuccess = onSuccess) {
            repository.addExpense(title, category, amount, dateIso, notes)
        }
    }

    fun triggerLocalBackup(context: Context) {
        viewModelScope.launch {
            try {
                val json = BackupManager.serializeToJson(appData.value.toBackupBundle())
                val stamp = BackupManager.saveAutoLocalBackup(context, json)
                prefs.setLastAutoBackupTime(stamp)
                _toastMessage.value = "Local backup saved ($stamp)"
            } catch (e: Exception) {
                _errorBanner.value = e.message ?: "Local backup failed"
            }
        }
    }

    fun triggerCloudBackup(label: String) {
        runMutation("Cloud backup saved") {
            repository.saveCloudBackup(label, appData.value.toBackupBundle())
        }
    }

    fun restoreFromJson(json: String, onSuccess: () -> Unit = {}) {
        runMutation("Backup restored successfully", onSuccess = onSuccess) {
            val bundle = BackupManager.parseFromJson(json)
            repository.restoreFromBackupBundle(bundle)
        }
    }

    fun uploadLocalDataToCloud(onSuccess: () -> Unit = {}) {
        val local = localRepo ?: return
        if (!repository.isCloudBacked || !local.hasRecords()) return
        runMutation(
            successMessage = if (language.value == AppLanguage.MARATHI) {
                "स्थानिक डेटा क्लाउडवर सेव्ह झाला!"
            } else {
                "Local data uploaded to cloud!"
            },
            onSuccess = {
                _hasLocalRecordsToUpload.value = false
                onSuccess()
            }
        ) {
            repository.restoreFromBackupBundle(local.currentBundle())
        }
    }

    private companion object {
        const val TAG = "GmViewModel"
    }
}
