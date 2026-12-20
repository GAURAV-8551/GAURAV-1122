package com.example.data

import android.content.Context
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
import com.example.domain.RentalLineItem
import com.example.domain.RentalStatus
import com.example.domain.ReturnRecord
import com.example.domain.StockAdjustment
import com.example.domain.TransactionLog
import com.example.domain.TransactionType
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Permanent on-device repository allowing full GM Enterprises usage BEFORE Google Sign-In.
 * All data is stored durably in internal storage (filesDir/gm_local_db.json) and can be
 * uploaded/synced to Firebase Firestore anytime the user signs in with Google later.
 */
class LocalGmRepository(private val context: Context) : GmDataSource {

    override val isCloudBacked: Boolean = false

    private val mutex = Mutex()
    private val dbFile = File(context.applicationContext.filesDir, "gm_local_db.json")
    private val state = MutableStateFlow(loadInitialBundle())

    private fun loadInitialBundle(): BackupBundle = try {
        if (dbFile.exists()) {
            val json = dbFile.readText(Charsets.UTF_8)
            if (json.isNotBlank()) BackupManager.parseFromJson(json) else emptyBundle()
        } else {
            emptyBundle()
        }
    } catch (_: Exception) {
        emptyBundle()
    }

    private fun emptyBundle() = BackupBundle(
        settings = BusinessSettings(userId = "local"),
        customers = emptyList(),
        materials = emptyList(),
        rentals = emptyList(),
        returns = emptyList(),
        payments = emptyList(),
        stockAdjustments = emptyList(),
        expenses = emptyList(),
        transactions = emptyList()
    )

    private suspend fun <T> mutate(block: (BackupBundle) -> Pair<BackupBundle, T>): Result<T> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val (updated, result) = block(state.value)
                    val json = BackupManager.serializeToJson(updated)
                    val tmp = File(dbFile.parentFile, "gm_local_db.json.tmp")
                    tmp.writeText(json, Charsets.UTF_8)
                    if (!tmp.renameTo(dbFile)) {
                        dbFile.writeText(json, Charsets.UTF_8)
                    }
                    state.value = updated
                    Result.success(result)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    fun currentBundle(): BackupBundle = state.value

    fun hasRecords(): Boolean {
        val b = state.value
        return b.customers.isNotEmpty() || b.materials.isNotEmpty() || b.rentals.isNotEmpty() || b.payments.isNotEmpty()
    }

    override fun observeSettings(userId: String): Flow<BusinessSettings> = state.map { it.settings }
    override fun observeCustomers(userId: String): Flow<List<Customer>> = state.map { it.customers }
    override fun observeMaterials(userId: String): Flow<List<Material>> = state.map { it.materials }
    override fun observeRentals(userId: String): Flow<List<Rental>> = state.map { it.rentals }
    override fun observeReturns(userId: String): Flow<List<ReturnRecord>> = state.map { it.returns }
    override fun observePayments(userId: String): Flow<List<Payment>> = state.map { it.payments }
    override fun observeStockAdjustments(userId: String): Flow<List<StockAdjustment>> = state.map { it.stockAdjustments }
    override fun observeExpenses(userId: String): Flow<List<Expense>> = state.map { it.expenses }
    override fun observeTransactions(userId: String): Flow<List<TransactionLog>> = state.map { it.transactions }
    override fun observeBackups(userId: String): Flow<List<CloudBackup>> = state.map { emptyList() }

    private fun newTx(
        type: TransactionType,
        title: String,
        details: String,
        customerName: String = "",
        billNumber: String = "",
        amount: Double = 0.0,
        dateIso: String = RentalCalculator.todayIso()
    ) = TransactionLog(
        id = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}",
        userId = "local",
        type = type.name,
        title = title.take(160),
        details = details.take(600),
        customerName = customerName.take(120),
        billNumber = billNumber.take(40),
        amount = amount.coerceAtLeast(0.0),
        dateIso = dateIso,
        createdAt = Timestamp.now()
    )

    override suspend fun saveSettings(settings: BusinessSettings): Result<Unit> = mutate { b ->
        val updated = settings.copy(
            id = "business",
            userId = "local",
            businessName = settings.businessName.trim().ifBlank { "GM ENTERPRISES" }.take(100),
            billCounter = b.settings.billCounter.coerceAtLeast(settings.billCounter),
            receiptCounter = b.settings.receiptCounter.coerceAtLeast(settings.receiptCounter),
            updatedAt = Timestamp.now()
        )
        b.copy(settings = updated) to Unit
    }

    override suspend fun updateLanguage(language: AppLanguage): Result<Unit> = mutate { b ->
        b.copy(settings = b.settings.copy(language = language.name, updatedAt = Timestamp.now())) to Unit
    }

    override suspend fun saveCustomer(customer: Customer): Result<Unit> = mutate { b ->
        val name = customer.name.trim()
        val mobile = customer.mobile.trim()
        require(name.isNotEmpty() && name.length <= 120) { "Enter a valid customer name" }
        require(mobile.length in 5..20) { "Enter a valid mobile number (min 5 digits)" }
        val address = customer.address.trim().take(300)
        val notes = customer.notes.trim().take(500)

        if (customer.id.isBlank()) {
            val saved = Customer(
                id = "cust_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = "local",
                name = name,
                mobile = mobile,
                address = address,
                notes = notes,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            val tx = newTx(
                TransactionType.CUSTOMER_ADDED,
                "Customer Added: $name",
                "Mobile: $mobile | $address",
                customerName = name
            )
            b.copy(customers = b.customers + saved, transactions = listOf(tx) + b.transactions) to Unit
        } else {
            val updatedList = b.customers.map {
                if (it.id == customer.id) it.copy(name = name, mobile = mobile, address = address, notes = notes, updatedAt = Timestamp.now())
                else it
            }
            b.copy(customers = updatedList) to Unit
        }
    }

    override suspend fun saveMaterial(material: Material): Result<Unit> = mutate { b ->
        val name = material.name.trim()
        val category = material.category.trim().ifBlank { "General" }.take(60)
        val unit = material.unit.trim().ifBlank { "Pcs" }.take(30)
        require(name.isNotEmpty() && name.length <= 120) { "Enter a valid material name" }
        require(material.dailyRate >= 0.0) { "Rate cannot be negative" }
        require(material.totalQty >= 0L) { "Quantity cannot be negative" }

        if (material.id.isBlank()) {
            val saved = Material(
                id = "mat_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = "local",
                name = name,
                category = category,
                unit = unit,
                dailyRate = RentalCalculator.roundMoney(material.dailyRate),
                totalQty = material.totalQty,
                availableQty = material.totalQty,
                rentedQty = 0L,
                damagedQty = 0L,
                missingQty = 0L,
                lowStockAlert = material.lowStockAlert.coerceAtLeast(0L),
                description = material.description.trim().take(500),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            val tx = newTx(
                TransactionType.MATERIAL_ADDED,
                "Material Added: $name",
                "Stock: ${material.totalQty} $unit @ ${RentalCalculator.formatInr(material.dailyRate)}/day"
            )
            b.copy(materials = b.materials + saved, transactions = listOf(tx) + b.transactions) to Unit
        } else {
            val updatedList = b.materials.map {
                if (it.id == material.id) it.copy(
                    name = name,
                    category = category,
                    unit = unit,
                    dailyRate = RentalCalculator.roundMoney(material.dailyRate),
                    lowStockAlert = material.lowStockAlert.coerceAtLeast(0L),
                    description = material.description.trim().take(500),
                    updatedAt = Timestamp.now()
                ) else it
            }
            val tx = newTx(
                TransactionType.STOCK_ADJUSTMENT,
                "Material Updated: $name",
                "Rate set to ${RentalCalculator.formatInr(material.dailyRate)}/$unit/day (old bills unaffected)"
            )
            b.copy(materials = updatedList, transactions = listOf(tx) + b.transactions) to Unit
        }
    }

    override suspend fun adjustMaterialStock(
        materialId: String,
        adjustmentType: AdjustmentType,
        quantity: Long,
        reason: String
    ): Result<Unit> = mutate { b ->
        require(quantity > 0L) { "Adjustment quantity must be greater than 0" }
        val mat = b.materials.firstOrNull { it.id == materialId } ?: error("Material not found")
        var newTotal = mat.totalQty
        var newAvail = mat.availableQty
        var newDamaged = mat.damagedQty
        var newMissing = mat.missingQty

        when (adjustmentType) {
            AdjustmentType.ADD -> { newTotal += quantity; newAvail += quantity }
            AdjustmentType.REMOVE -> {
                require(quantity <= mat.availableQty) { "Cannot remove $quantity; only ${mat.availableQty} available" }
                newTotal -= quantity; newAvail -= quantity
            }
            AdjustmentType.DAMAGE -> {
                require(quantity <= mat.availableQty) { "Cannot mark $quantity damaged; only ${mat.availableQty} available" }
                newAvail -= quantity; newDamaged += quantity
            }
            AdjustmentType.MISSING -> {
                require(quantity <= mat.availableQty) { "Cannot mark $quantity missing; only ${mat.availableQty} available" }
                newAvail -= quantity; newMissing += quantity
            }
            AdjustmentType.REPAIR -> {
                require(quantity <= mat.damagedQty) { "Cannot repair $quantity; only ${mat.damagedQty} damaged" }
                newDamaged -= quantity; newAvail += quantity
            }
            else -> error("Unsupported adjustment type")
        }

        val today = RentalCalculator.todayIso()
        val updatedMats = b.materials.map {
            if (it.id == materialId) it.copy(
                totalQty = newTotal,
                availableQty = newAvail,
                damagedQty = newDamaged,
                missingQty = newMissing,
                updatedAt = Timestamp.now()
            ) else it
        }
        val adj = StockAdjustment(
            id = "adj_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = "local",
            materialId = materialId,
            materialName = mat.name,
            adjustmentType = adjustmentType.name,
            quantity = quantity,
            previousAvailable = mat.availableQty,
            newAvailable = newAvail,
            reason = reason.trim().take(300),
            dateIso = today,
            createdAt = Timestamp.now()
        )
        val tx = newTx(
            TransactionType.STOCK_ADJUSTMENT,
            "Stock ${adjustmentType.name}: ${mat.name}",
            "Qty: $quantity | Available: ${mat.availableQty} → $newAvail | ${reason.trim()}",
            dateIso = today
        )
        b.copy(
            materials = updatedMats,
            stockAdjustments = listOf(adj) + b.stockAdjustments,
            transactions = listOf(tx) + b.transactions
        ) to Unit
    }

    override suspend fun createRentalBill(
        customer: Customer,
        startDateIso: String,
        draftItems: List<GmRepository.DraftRentalItem>,
        otherCharges: Double,
        otherChargesNote: String,
        advanceAmount: Double,
        advanceMethod: PaymentMethod,
        notes: String,
        idempotencyKey: String
    ): Result<String> = mutate { b ->
        require(draftItems.isNotEmpty()) { "Add at least one material" }
        val rentalId = "rent_${idempotencyKey.take(24)}"
        if (b.rentals.any { it.id == rentalId }) {
            throw IllegalStateException("Duplicate bill submission prevented")
        }

        val merged = draftItems.groupBy { it.materialId }.map { (matId, list) ->
            GmRepository.DraftRentalItem(matId, list.sumOf { it.quantity }, list.last().dailyRate)
        }
        val nextBillCounter = b.settings.billCounter + 1L
        val billNumber = RentalCalculator.buildBillNumber(nextBillCounter)
        var nextRcpCounter = b.settings.receiptCounter
        val today = RentalCalculator.todayIso()

        val matMap = b.materials.associateBy { it.id }.toMutableMap()
        val lineItems = mutableListOf<RentalLineItem>()
        val newAdjustments = mutableListOf<StockAdjustment>()

        for (draft in merged) {
            val mat = matMap[draft.materialId] ?: error("Material not found")
            require(draft.quantity > 0L && draft.quantity <= mat.availableQty) {
                "Insufficient stock for ${mat.name} (Available: ${mat.availableQty})"
            }
            val newAvail = mat.availableQty - draft.quantity
            matMap[mat.id] = mat.copy(availableQty = newAvail, rentedQty = mat.rentedQty + draft.quantity, updatedAt = Timestamp.now())
            lineItems += RentalLineItem(
                materialId = mat.id,
                materialName = mat.name,
                unit = mat.unit,
                dailyRate = RentalCalculator.roundMoney(draft.dailyRate),
                rentedQty = draft.quantity
            )
            newAdjustments += StockAdjustment(
                id = "adj_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = "local",
                materialId = mat.id,
                materialName = mat.name,
                adjustmentType = AdjustmentType.RENT_OUT.name,
                quantity = draft.quantity,
                previousAvailable = mat.availableQty,
                newAvailable = newAvail,
                reason = "Rented to ${customer.name}",
                referenceBillNumber = billNumber,
                dateIso = startDateIso,
                createdAt = Timestamp.now()
            )
        }

        val rental = Rental(
            id = rentalId,
            userId = "local",
            billNumber = billNumber,
            customerId = customer.id,
            customerName = customer.name,
            customerMobile = customer.mobile,
            startDateIso = startDateIso,
            status = RentalStatus.ACTIVE.name,
            items = lineItems,
            otherCharges = RentalCalculator.roundMoney(otherCharges),
            otherChargesNote = otherChargesNote.trim().take(200),
            settledReturnRent = 0.0,
            totalDamageCharges = 0.0,
            totalPaid = RentalCalculator.roundMoney(advanceAmount),
            notes = notes.trim().take(500),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        val newPayments = mutableListOf<Payment>()
        val newTxs = mutableListOf(
            newTx(
                TransactionType.RENTAL_CREATED,
                "Rental Bill $billNumber",
                "${lineItems.joinToString(", ") { "${it.materialName} (${it.rentedQty})" }} • Start: $startDateIso",
                customerName = customer.name,
                billNumber = billNumber,
                amount = RentalCalculator.roundMoney(otherCharges),
                dateIso = startDateIso
            )
        )

        if (advanceAmount > 0.0) {
            nextRcpCounter += 1L
            val rcp = RentalCalculator.buildReceiptNumber(nextRcpCounter)
            newPayments += Payment(
                id = "adv_${idempotencyKey.take(24)}",
                userId = "local",
                rentalId = rentalId,
                billNumber = billNumber,
                customerId = customer.id,
                customerName = customer.name,
                receiptNumber = rcp,
                amount = RentalCalculator.roundMoney(advanceAmount),
                method = advanceMethod.name,
                paymentDateIso = startDateIso,
                idempotencyKey = "adv_${idempotencyKey}".take(100),
                notes = "Advance payment on bill creation",
                createdAt = Timestamp.now()
            )
            newTxs += newTx(
                TransactionType.PAYMENT,
                "Advance Payment $rcp",
                "${advanceMethod.name} received for $billNumber",
                customerName = customer.name,
                billNumber = billNumber,
                amount = RentalCalculator.roundMoney(advanceAmount),
                dateIso = today
            )
        }

        b.copy(
            settings = b.settings.copy(billCounter = nextBillCounter, receiptCounter = nextRcpCounter, updatedAt = Timestamp.now()),
            materials = matMap.values.toList(),
            rentals = listOf(rental) + b.rentals,
            payments = newPayments + b.payments,
            stockAdjustments = newAdjustments + b.stockAdjustments,
            transactions = newTxs + b.transactions
        ) to billNumber
    }

    override suspend fun recordPartialReturn(
        rentalId: String,
        returnDateIso: String,
        requests: List<RentalCalculator.ReturnCalculationItem>,
        damageCharges: Double,
        notes: String
    ): Result<Unit> = mutate { b ->
        require(damageCharges >= 0.0) { "Damage charges cannot be negative" }
        val rental = b.rentals.firstOrNull { it.id == rentalId } ?: error("Rental bill not found")
        val preview = RentalCalculator.computePartialReturn(rental, returnDateIso, requests)

        val matMap = b.materials.associateBy { it.id }.toMutableMap()
        val newAdjustments = mutableListOf<StockAdjustment>()
        for (retLine in preview.returnLineItems) {
            val mat = matMap[retLine.materialId]
            if (mat != null) {
                val newAvail = mat.availableQty + retLine.returnedGoodQty
                val newRented = (mat.rentedQty - retLine.totalQty()).coerceAtLeast(0L)
                matMap[mat.id] = mat.copy(
                    availableQty = newAvail,
                    rentedQty = newRented,
                    damagedQty = mat.damagedQty + retLine.damagedQty,
                    missingQty = mat.missingQty + retLine.missingQty,
                    updatedAt = Timestamp.now()
                )
                newAdjustments += StockAdjustment(
                    id = "adj_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    userId = "local",
                    materialId = mat.id,
                    materialName = mat.name,
                    adjustmentType = AdjustmentType.RETURN_IN.name,
                    quantity = retLine.totalQty(),
                    previousAvailable = mat.availableQty,
                    newAvailable = newAvail,
                    reason = "Returned (Good: ${retLine.returnedGoodQty}, Dmg: ${retLine.damagedQty}, Miss: ${retLine.missingQty})",
                    referenceBillNumber = rental.billNumber,
                    dateIso = returnDateIso,
                    createdAt = Timestamp.now()
                )
            }
        }

        val updatedRental = rental.copy(
            status = preview.newStatus.name,
            items = preview.updatedRentalItems,
            settledReturnRent = RentalCalculator.roundMoney(rental.settledReturnRent + preview.returnedRentAmount),
            totalDamageCharges = RentalCalculator.roundMoney(rental.totalDamageCharges + damageCharges),
            lastReturnDateIso = returnDateIso,
            updatedAt = Timestamp.now()
        )
        val returnRecord = ReturnRecord(
            id = "ret_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = "local",
            rentalId = rentalId,
            billNumber = rental.billNumber,
            customerId = rental.customerId,
            customerName = rental.customerName,
            returnDateIso = returnDateIso,
            daysCharged = preview.daysCharged,
            returnedRentAmount = preview.returnedRentAmount,
            damageCharges = RentalCalculator.roundMoney(damageCharges),
            items = preview.returnLineItems,
            notes = notes.trim().take(500),
            createdAt = Timestamp.now()
        )
        val txType = if (preview.newStatus == RentalStatus.COMPLETED) TransactionType.FULL_RETURN else TransactionType.PARTIAL_RETURN
        val tx = newTx(
            txType,
            "${if (txType == TransactionType.FULL_RETURN) "Full" else "Partial"} Return ${rental.billNumber}",
            "${preview.returnLineItems.joinToString(", ") { "${it.materialName} (${it.totalQty()})" }} • ${preview.daysCharged}d incl. return day",
            customerName = rental.customerName,
            billNumber = rental.billNumber,
            amount = RentalCalculator.roundMoney(preview.returnedRentAmount + damageCharges),
            dateIso = returnDateIso
        )

        b.copy(
            materials = matMap.values.toList(),
            rentals = b.rentals.map { if (it.id == rentalId) updatedRental else it },
            returns = listOf(returnRecord) + b.returns,
            stockAdjustments = newAdjustments + b.stockAdjustments,
            transactions = listOf(tx) + b.transactions
        ) to Unit
    }

    override suspend fun recordPayment(
        rentalId: String,
        amount: Double,
        method: PaymentMethod,
        paymentDateIso: String,
        referenceNo: String,
        notes: String,
        idempotencyKey: String
    ): Result<String> = mutate { b ->
        require(amount > 0.0) { "Payment amount must be greater than zero" }
        val safeKey = idempotencyKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(100)
        if (b.payments.any { it.idempotencyKey == safeKey }) {
            throw IllegalStateException("Duplicate payment prevented")
        }
        val rental = b.rentals.firstOrNull { it.id == rentalId } ?: error("Rental bill not found")
        val nextRcp = b.settings.receiptCounter + 1L
        val rcp = RentalCalculator.buildReceiptNumber(nextRcp)

        val payment = Payment(
            id = "pay_$safeKey",
            userId = "local",
            rentalId = rentalId,
            billNumber = rental.billNumber,
            customerId = rental.customerId,
            customerName = rental.customerName,
            receiptNumber = rcp,
            amount = RentalCalculator.roundMoney(amount),
            method = method.name,
            referenceNo = referenceNo.trim().take(80),
            paymentDateIso = paymentDateIso,
            idempotencyKey = safeKey,
            notes = notes.trim().take(500),
            createdAt = Timestamp.now()
        )
        val updatedRental = rental.copy(
            totalPaid = RentalCalculator.roundMoney(rental.totalPaid + amount),
            updatedAt = Timestamp.now()
        )
        val tx = newTx(
            TransactionType.PAYMENT,
            "Payment $rcp (${rental.billNumber})",
            "${method.name}${if (referenceNo.isNotBlank()) " • Ref: $referenceNo" else ""}",
            customerName = rental.customerName,
            billNumber = rental.billNumber,
            amount = RentalCalculator.roundMoney(amount),
            dateIso = paymentDateIso
        )

        b.copy(
            settings = b.settings.copy(receiptCounter = nextRcp, updatedAt = Timestamp.now()),
            rentals = b.rentals.map { if (it.id == rentalId) updatedRental else it },
            payments = listOf(payment) + b.payments,
            transactions = listOf(tx) + b.transactions
        ) to rcp
    }

    override suspend fun updateRentalChargesAndNotes(
        rentalId: String,
        otherCharges: Double,
        otherChargesNote: String,
        notes: String
    ): Result<Unit> = mutate { b ->
        require(otherCharges >= 0.0) { "Charges cannot be negative" }
        val rental = b.rentals.firstOrNull { it.id == rentalId } ?: error("Rental not found")
        val updatedRental = rental.copy(
            otherCharges = RentalCalculator.roundMoney(otherCharges),
            otherChargesNote = otherChargesNote.trim().take(200),
            notes = notes.trim().take(500),
            updatedAt = Timestamp.now()
        )
        val tx = newTx(
            TransactionType.BILL_MODIFIED,
            "Bill Updated ${rental.billNumber}",
            "Other charges: ${RentalCalculator.formatInr(rental.otherCharges)} → ${RentalCalculator.formatInr(otherCharges)}",
            customerName = rental.customerName,
            billNumber = rental.billNumber,
            amount = RentalCalculator.roundMoney(otherCharges)
        )
        b.copy(
            rentals = b.rentals.map { if (it.id == rentalId) updatedRental else it },
            transactions = listOf(tx) + b.transactions
        ) to Unit
    }

    override suspend fun addExpense(
        title: String,
        category: String,
        amount: Double,
        dateIso: String,
        notes: String
    ): Result<Unit> = mutate { b ->
        require(title.isNotBlank()) { "Enter expense title" }
        require(amount > 0.0) { "Expense amount must be positive" }
        val exp = Expense(
            id = "exp_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = "local",
            title = title.trim().take(120),
            category = category.trim().ifBlank { "General" }.take(60),
            amount = RentalCalculator.roundMoney(amount),
            expenseDateIso = dateIso,
            notes = notes.trim().take(500),
            createdAt = Timestamp.now()
        )
        val tx = newTx(
            TransactionType.EXPENSE,
            "Expense: ${title.trim()}",
            category.trim().ifBlank { "General" },
            amount = RentalCalculator.roundMoney(amount),
            dateIso = dateIso
        )
        b.copy(
            expenses = listOf(exp) + b.expenses,
            transactions = listOf(tx) + b.transactions
        ) to Unit
    }

    override suspend fun saveCloudBackup(label: String, bundle: BackupBundle): Result<Unit> =
        Result.failure(IllegalStateException("Sign in with Google first to save a cloud backup."))

    override suspend fun restoreFromBackupBundle(bundle: BackupBundle): Result<Unit> = mutate { _ ->
        val tx = newTx(
            TransactionType.BACKUP,
            "Backup Restored",
            "Restored ${bundle.customers.size} customers, ${bundle.materials.size} materials, ${bundle.rentals.size} bills"
        )
        bundle.copy(transactions = listOf(tx) + bundle.transactions) to Unit
    }
}
