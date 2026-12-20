package com.example.data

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
import kotlinx.coroutines.flow.Flow

interface GmDataSource {
    val isCloudBacked: Boolean

    fun observeSettings(userId: String): Flow<BusinessSettings>
    fun observeCustomers(userId: String): Flow<List<Customer>>
    fun observeMaterials(userId: String): Flow<List<Material>>
    fun observeRentals(userId: String): Flow<List<Rental>>
    fun observeReturns(userId: String): Flow<List<ReturnRecord>>
    fun observePayments(userId: String): Flow<List<Payment>>
    fun observeStockAdjustments(userId: String): Flow<List<StockAdjustment>>
    fun observeExpenses(userId: String): Flow<List<Expense>>
    fun observeTransactions(userId: String): Flow<List<TransactionLog>>
    fun observeBackups(userId: String): Flow<List<CloudBackup>>

    suspend fun saveSettings(settings: BusinessSettings): Result<Unit>
    suspend fun updateLanguage(language: AppLanguage): Result<Unit>
    suspend fun saveCustomer(customer: Customer): Result<Unit>
    suspend fun saveMaterial(material: Material): Result<Unit>
    suspend fun adjustMaterialStock(
        materialId: String,
        adjustmentType: AdjustmentType,
        quantity: Long,
        reason: String
    ): Result<Unit>
    suspend fun createRentalBill(
        customer: Customer,
        startDateIso: String,
        draftItems: List<GmRepository.DraftRentalItem>,
        otherCharges: Double,
        otherChargesNote: String,
        advanceAmount: Double,
        advanceMethod: PaymentMethod,
        notes: String,
        idempotencyKey: String
    ): Result<String>
    suspend fun recordPartialReturn(
        rentalId: String,
        returnDateIso: String,
        requests: List<RentalCalculator.ReturnCalculationItem>,
        damageCharges: Double,
        notes: String
    ): Result<Unit>
    suspend fun recordPayment(
        rentalId: String,
        amount: Double,
        method: PaymentMethod,
        paymentDateIso: String,
        referenceNo: String,
        notes: String,
        idempotencyKey: String
    ): Result<String>
    suspend fun updateRentalChargesAndNotes(
        rentalId: String,
        otherCharges: Double,
        otherChargesNote: String,
        notes: String
    ): Result<Unit>
    suspend fun addExpense(
        title: String,
        category: String,
        amount: Double,
        dateIso: String,
        notes: String
    ): Result<Unit>
    suspend fun saveCloudBackup(label: String, bundle: BackupBundle): Result<Unit>
    suspend fun restoreFromBackupBundle(bundle: BackupBundle): Result<Unit>
}
