package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage { ENGLISH, MARATHI }

enum class RentalStatus { ACTIVE, PARTIAL_RETURN, COMPLETED }

enum class PaymentMethod { CASH, UPI, BANK }

enum class AdjustmentType { ADD, REMOVE, DAMAGE, MISSING, REPAIR, RENT_OUT, RETURN_IN }

enum class TransactionType {
    RENTAL_CREATED,
    PARTIAL_RETURN,
    FULL_RETURN,
    PAYMENT,
    STOCK_ADJUSTMENT,
    BILL_MODIFIED,
    EXPENSE,
    CUSTOMER_ADDED,
    MATERIAL_ADDED,
    BACKUP
}

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "business",
    val userId: String = "",
    val businessName: String = "GM ENTERPRISES",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val gstNumber: String = "",
    val defaultTerms: String = "1. Return day is included in rental days.\n2. Damaged or missing items are charged at replacement value.",
    val lowStockThreshold: Long = 10L,
    val language: String = AppLanguage.ENGLISH.name,
    val billCounter: Long = 0L,
    val receiptCounter: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedLanguage(): AppLanguage =
        AppLanguage.entries.firstOrNull { it.name == language } ?: AppLanguage.ENGLISH
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val mobile: String = "",
    val address: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Material(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "",
    val unit: String = "Pcs",
    val dailyRate: Double = 0.0,
    val totalQty: Long = 0L,
    val availableQty: Long = 0L,
    val rentedQty: Long = 0L,
    val damagedQty: Long = 0L,
    val missingQty: Long = 0L,
    val lowStockAlert: Long = 10L,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun lowStock(): Boolean = availableQty <= lowStockAlert
}

@Keep
@IgnoreExtraProperties
data class RentalLineItem(
    val materialId: String = "",
    val materialName: String = "",
    val unit: String = "Pcs",
    val dailyRate: Double = 0.0,
    val rentedQty: Long = 0L,
    val returnedQty: Long = 0L,
    val damagedReturnedQty: Long = 0L,
    val missingReturnedQty: Long = 0L
) {
    fun totalAccountedQty(): Long = returnedQty + damagedReturnedQty + missingReturnedQty
    fun pendingQty(): Long = (rentedQty - totalAccountedQty()).coerceAtLeast(0L)

    fun toMap(): Map<String, Any> = mapOf(
        "materialId" to materialId,
        "materialName" to materialName,
        "unit" to unit,
        "dailyRate" to dailyRate,
        "rentedQty" to rentedQty,
        "returnedQty" to returnedQty,
        "damagedReturnedQty" to damagedReturnedQty,
        "missingReturnedQty" to missingReturnedQty
    )
}

@Keep
@IgnoreExtraProperties
data class Rental(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val startDateIso: String = "",
    val status: String = RentalStatus.ACTIVE.name,
    val items: List<RentalLineItem> = emptyList(),
    val otherCharges: Double = 0.0,
    val otherChargesNote: String = "",
    val settledReturnRent: Double = 0.0,
    val totalDamageCharges: Double = 0.0,
    val totalPaid: Double = 0.0,
    val lastReturnDateIso: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): RentalStatus =
        RentalStatus.entries.firstOrNull { it.name == status } ?: RentalStatus.ACTIVE
}

@Keep
@IgnoreExtraProperties
data class ReturnLineItem(
    val materialId: String = "",
    val materialName: String = "",
    val dailyRate: Double = 0.0,
    val returnedGoodQty: Long = 0L,
    val damagedQty: Long = 0L,
    val missingQty: Long = 0L,
    val lineRent: Double = 0.0
) {
    fun totalQty(): Long = returnedGoodQty + damagedQty + missingQty

    fun toMap(): Map<String, Any> = mapOf(
        "materialId" to materialId,
        "materialName" to materialName,
        "dailyRate" to dailyRate,
        "returnedGoodQty" to returnedGoodQty,
        "damagedQty" to damagedQty,
        "missingQty" to missingQty,
        "lineRent" to lineRent
    )
}

@Keep
@IgnoreExtraProperties
data class ReturnRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rentalId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val returnDateIso: String = "",
    val daysCharged: Long = 1L,
    val returnedRentAmount: Double = 0.0,
    val damageCharges: Double = 0.0,
    val items: List<ReturnLineItem> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rentalId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val receiptNumber: String = "",
    val amount: Double = 0.0,
    val method: String = PaymentMethod.CASH.name,
    val referenceNo: String = "",
    val paymentDateIso: String = "",
    val idempotencyKey: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedMethod(): PaymentMethod =
        PaymentMethod.entries.firstOrNull { it.name == method } ?: PaymentMethod.CASH
}

@Keep
@IgnoreExtraProperties
data class StockAdjustment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val materialId: String = "",
    val materialName: String = "",
    val adjustmentType: String = AdjustmentType.ADD.name,
    val quantity: Long = 0L,
    val previousAvailable: Long = 0L,
    val newAvailable: Long = 0L,
    val reason: String = "",
    val referenceBillNumber: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): AdjustmentType =
        AdjustmentType.entries.firstOrNull { it.name == adjustmentType } ?: AdjustmentType.ADD
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "",
    val amount: Double = 0.0,
    val expenseDateIso: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.RENTAL_CREATED.name,
    val title: String = "",
    val details: String = "",
    val customerName: String = "",
    val billNumber: String = "",
    val amount: Double = 0.0,
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType =
        TransactionType.entries.firstOrNull { it.name == type } ?: TransactionType.RENTAL_CREATED
}

@Keep
@IgnoreExtraProperties
data class CloudBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val customerCount: Long = 0L,
    val materialCount: Long = 0L,
    val rentalCount: Long = 0L,
    val paymentCount: Long = 0L,
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
