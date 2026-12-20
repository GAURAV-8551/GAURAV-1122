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
import com.example.domain.RentalLineItem
import com.example.domain.RentalStatus
import com.example.domain.ReturnRecord
import com.example.domain.StockAdjustment
import com.example.domain.TransactionLog
import com.example.domain.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : GmDataSource {
    override val isCloudBacked: Boolean = true

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun col(uid: String, name: String): CollectionReference = userDoc(uid).collection(name)

    private inline fun <reified T> observeCollection(
        userId: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        val path = "users/$userId/$collectionName"
        emitAll(
            col(userId, collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeSettings(userId: String): Flow<BusinessSettings> = flow {
        val docRef = col(userId, "settings").document("business")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BusinessSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: BusinessSettings(userId = userId)
                    } else {
                        BusinessSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId && firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    override fun observeCustomers(userId: String): Flow<List<Customer>> =
        observeCollection(userId, "customers")

    override fun observeMaterials(userId: String): Flow<List<Material>> =
        observeCollection(userId, "materials")

    override fun observeRentals(userId: String): Flow<List<Rental>> =
        observeCollection(userId, "rentals")

    override fun observeReturns(userId: String): Flow<List<ReturnRecord>> =
        observeCollection(userId, "return_records")

    override fun observePayments(userId: String): Flow<List<Payment>> =
        observeCollection(userId, "payments")

    override fun observeStockAdjustments(userId: String): Flow<List<StockAdjustment>> =
        observeCollection(userId, "stock_adjustments")

    override fun observeExpenses(userId: String): Flow<List<Expense>> =
        observeCollection(userId, "expenses")

    override fun observeTransactions(userId: String): Flow<List<TransactionLog>> =
        observeCollection(userId, "transactions")

    override fun observeBackups(userId: String): Flow<List<CloudBackup>> =
        observeCollection(userId, "backups")

    private suspend fun <T> safeWrite(
        opType: OperationType,
        path: String,
        block: suspend (String) -> T
    ): Result<T> = try {
        val uid = requireUserId()
        Result.success(block(uid))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, opType, path)
        Result.failure(e)
    }

    override suspend fun saveSettings(settings: BusinessSettings): Result<Unit> =
        safeWrite(OperationType.WRITE, "settings/business") { uid ->
            val docRef = col(uid, "settings").document("business")
            val snap = docRef.get().await()
            val payload = mapOf(
                "userId" to uid,
                "businessName" to settings.businessName.trim().ifBlank { "GM ENTERPRISES" }.take(100),
                "ownerName" to settings.ownerName.trim().take(100),
                "phone" to settings.phone.trim().take(30),
                "address" to settings.address.trim().take(300),
                "gstNumber" to settings.gstNumber.trim().take(40),
                "defaultTerms" to settings.defaultTerms.trim().take(600),
                "lowStockThreshold" to settings.lowStockThreshold.coerceIn(0L, 100000L),
                "language" to settings.language,
                "billCounter" to (snap.getLong("billCounter") ?: settings.billCounter).coerceAtLeast(0L),
                "receiptCounter" to (snap.getLong("receiptCounter") ?: settings.receiptCounter).coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }

    override suspend fun updateLanguage(language: AppLanguage): Result<Unit> =
        safeWrite(OperationType.UPDATE, "settings/business") { uid ->
            val docRef = col(uid, "settings").document("business")
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "language" to language.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "businessName" to "GM ENTERPRISES",
                        "ownerName" to "",
                        "phone" to "",
                        "address" to "",
                        "gstNumber" to "",
                        "defaultTerms" to "1. Return day is included in rental days.\n2. Damaged or missing items are charged at replacement value.",
                        "lowStockThreshold" to 10L,
                        "language" to language.name,
                        "billCounter" to 0L,
                        "receiptCounter" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

    override suspend fun saveCustomer(customer: Customer): Result<Unit> =
        safeWrite(OperationType.WRITE, "customers") { uid ->
            val name = customer.name.trim()
            val mobile = customer.mobile.trim()
            require(name.isNotEmpty() && name.length <= 120) { "Enter a valid customer name" }
            require(mobile.length in 5..20) { "Enter a valid mobile number (min 5 digits)" }
            val address = customer.address.trim().take(300)
            val notes = customer.notes.trim().take(500)

            if (customer.id.isBlank()) {
                val docRef = col(uid, "customers").document()
                val txRef = col(uid, "transactions").document()
                val batch = db.batch()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "mobile" to mobile,
                        "address" to address,
                        "notes" to notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    txRef,
                    buildTxMap(
                        uid = uid,
                        type = TransactionType.CUSTOMER_ADDED,
                        title = "Customer Added: $name",
                        details = "Mobile: $mobile | $address",
                        customerName = name,
                        billNumber = "",
                        amount = 0.0
                    )
                )
                batch.commit().await()
            } else {
                col(uid, "customers").document(customer.id).update(
                    mapOf(
                        "name" to name,
                        "mobile" to mobile,
                        "address" to address,
                        "notes" to notes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

    override suspend fun saveMaterial(material: Material): Result<Unit> =
        safeWrite(OperationType.WRITE, "materials") { uid ->
            val name = material.name.trim()
            val category = material.category.trim().ifBlank { "General" }.take(60)
            val unit = material.unit.trim().ifBlank { "Pcs" }.take(30)
            require(name.isNotEmpty() && name.length <= 120) { "Enter a valid material name" }
            require(material.dailyRate >= 0.0) { "Rate cannot be negative" }
            require(material.totalQty >= 0L) { "Quantity cannot be negative" }

            if (material.id.isBlank()) {
                val docRef = col(uid, "materials").document()
                val txRef = col(uid, "transactions").document()
                val batch = db.batch()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "category" to category,
                        "unit" to unit,
                        "dailyRate" to RentalCalculator.roundMoney(material.dailyRate),
                        "totalQty" to material.totalQty,
                        "availableQty" to material.totalQty,
                        "rentedQty" to 0L,
                        "damagedQty" to 0L,
                        "missingQty" to 0L,
                        "lowStockAlert" to material.lowStockAlert.coerceAtLeast(0L),
                        "description" to material.description.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    txRef,
                    buildTxMap(
                        uid = uid,
                        type = TransactionType.MATERIAL_ADDED,
                        title = "Material Added: $name",
                        details = "Stock: ${material.totalQty} $unit @ ${RentalCalculator.formatInr(material.dailyRate)}/day",
                        customerName = "",
                        billNumber = "",
                        amount = 0.0
                    )
                )
                batch.commit().await()
            } else {
                // Historical rates inside old bills remain untouched because bills store dailyRate snapshots.
                val matRef = col(uid, "materials").document(material.id)
                val txRef = col(uid, "transactions").document()
                val batch = db.batch()
                batch.update(
                    matRef,
                    mapOf(
                        "name" to name,
                        "category" to category,
                        "unit" to unit,
                        "dailyRate" to RentalCalculator.roundMoney(material.dailyRate),
                        "lowStockAlert" to material.lowStockAlert.coerceAtLeast(0L),
                        "description" to material.description.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    txRef,
                    buildTxMap(
                        uid = uid,
                        type = TransactionType.STOCK_ADJUSTMENT,
                        title = "Material Updated: $name",
                        details = "Rate set to ${RentalCalculator.formatInr(material.dailyRate)}/$unit/day (old bills unaffected)",
                        customerName = "",
                        billNumber = "",
                        amount = 0.0
                    )
                )
                batch.commit().await()
            }
        }

    override suspend fun adjustMaterialStock(
        materialId: String,
        adjustmentType: AdjustmentType,
        quantity: Long,
        reason: String
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "materials/$materialId") { uid ->
        require(quantity > 0L) { "Adjustment quantity must be greater than 0" }
        val matRef = col(uid, "materials").document(materialId)
        val adjRef = col(uid, "stock_adjustments").document()
        val txRef = col(uid, "transactions").document()
        val today = RentalCalculator.todayIso()

        db.runTransaction { tx ->
            val snap = tx.get(matRef)
            check(snap.exists()) { "Material not found" }
            val name = snap.getString("name") ?: "Material"
            val total = snap.getLong("totalQty") ?: 0L
            val avail = snap.getLong("availableQty") ?: 0L
            val rented = snap.getLong("rentedQty") ?: 0L
            val damaged = snap.getLong("damagedQty") ?: 0L
            val missing = snap.getLong("missingQty") ?: 0L

            var newTotal = total
            var newAvail = avail
            var newDamaged = damaged
            var newMissing = missing

            when (adjustmentType) {
                AdjustmentType.ADD -> {
                    newTotal += quantity
                    newAvail += quantity
                }
                AdjustmentType.REMOVE -> {
                    require(quantity <= avail) { "Cannot remove $quantity; only $avail available" }
                    newTotal -= quantity
                    newAvail -= quantity
                }
                AdjustmentType.DAMAGE -> {
                    require(quantity <= avail) { "Cannot mark $quantity damaged; only $avail available" }
                    newAvail -= quantity
                    newDamaged += quantity
                }
                AdjustmentType.MISSING -> {
                    require(quantity <= avail) { "Cannot mark $quantity missing; only $avail available" }
                    newAvail -= quantity
                    newMissing += quantity
                }
                AdjustmentType.REPAIR -> {
                    require(quantity <= damaged) { "Cannot repair $quantity; only $damaged damaged" }
                    newDamaged -= quantity
                    newAvail += quantity
                }
                else -> error("Unsupported manual adjustment type")
            }

            tx.update(
                matRef,
                mapOf(
                    "totalQty" to newTotal,
                    "availableQty" to newAvail,
                    "rentedQty" to rented,
                    "damagedQty" to newDamaged,
                    "missingQty" to newMissing,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                adjRef,
                mapOf(
                    "userId" to uid,
                    "materialId" to materialId,
                    "materialName" to name,
                    "adjustmentType" to adjustmentType.name,
                    "quantity" to quantity,
                    "previousAvailable" to avail,
                    "newAvailable" to newAvail,
                    "reason" to reason.trim().take(300),
                    "referenceBillNumber" to "",
                    "dateIso" to today,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                txRef,
                buildTxMap(
                    uid = uid,
                    type = TransactionType.STOCK_ADJUSTMENT,
                    title = "Stock ${adjustmentType.name}: $name",
                    details = "Qty: $quantity | Available: $avail → $newAvail | ${reason.trim()}",
                    customerName = "",
                    billNumber = "",
                    amount = 0.0,
                    dateIso = today
                )
            )
        }.await()
    }

    data class DraftRentalItem(
        val materialId: String,
        val quantity: Long,
        val dailyRate: Double
    )

    override suspend fun createRentalBill(
        customer: Customer,
        startDateIso: String,
        draftItems: List<DraftRentalItem>,
        otherCharges: Double,
        otherChargesNote: String,
        advanceAmount: Double,
        advanceMethod: PaymentMethod,
        notes: String,
        idempotencyKey: String
    ): Result<String> = safeWrite(OperationType.CREATE, "rentals") { uid ->
        require(draftItems.isNotEmpty()) { "Add at least one material" }
        require(draftItems.all { it.quantity > 0L && it.dailyRate >= 0.0 }) { "Invalid quantity or rate" }
        require(otherCharges >= 0.0 && advanceAmount >= 0.0) { "Charges and payments cannot be negative" }

        val merged = draftItems.groupBy { it.materialId }.map { (matId, list) ->
            DraftRentalItem(
                materialId = matId,
                quantity = list.sumOf { it.quantity },
                dailyRate = list.last().dailyRate
            )
        }
        require(merged.size <= 50) { "Maximum 50 distinct materials per bill" }

        val settingsRef = col(uid, "settings").document("business")
        val rentalRef = col(uid, "rentals").document("rent_${idempotencyKey.take(24)}")
        val txLogRef = col(uid, "transactions").document()
        val payRef = if (advanceAmount > 0.0) col(uid, "payments").document("adv_${idempotencyKey.take(24)}") else null
        val payTxRef = if (advanceAmount > 0.0) col(uid, "transactions").document() else null
        val today = RentalCalculator.todayIso()

        val billNo = db.runTransaction { tx ->
            // READ PHASE (ALL reads before ANY writes!)
            val settingsSnap = tx.get(settingsRef)
            val existingRental = tx.get(rentalRef)
            if (existingRental.exists()) {
                throw IllegalStateException("Duplicate bill submission prevented")
            }
            val matSnaps = merged.associate { it.materialId to tx.get(col(uid, "materials").document(it.materialId)) }

            val prevBillCounter = settingsSnap.getLong("billCounter") ?: 0L
            val nextBillCounter = prevBillCounter + 1L
            val billNumber = RentalCalculator.buildBillNumber(nextBillCounter)

            var nextReceiptCounter = settingsSnap.getLong("receiptCounter") ?: 0L
            val receiptNumber = if (advanceAmount > 0.0) {
                nextReceiptCounter += 1L
                RentalCalculator.buildReceiptNumber(nextReceiptCounter)
            } else ""

            val lineItems = mutableListOf<RentalLineItem>()
            val matUpdates = mutableListOf<Pair<String, Map<String, Any>>>()
            val adjWrites = mutableListOf<Map<String, Any>>()

            for (draft in merged) {
                val snap = matSnaps[draft.materialId] ?: error("Material not found")
                check(snap.exists()) { "Material no longer exists" }
                val matName = snap.getString("name") ?: "Material"
                val unit = snap.getString("unit") ?: "Pcs"
                val avail = snap.getLong("availableQty") ?: 0L
                val rented = snap.getLong("rentedQty") ?: 0L
                require(draft.quantity <= avail) {
                    "Insufficient stock for $matName (Available: $avail, Requested: ${draft.quantity})"
                }
                val newAvail = avail - draft.quantity
                val newRented = rented + draft.quantity

                lineItems += RentalLineItem(
                    materialId = draft.materialId,
                    materialName = matName,
                    unit = unit,
                    dailyRate = RentalCalculator.roundMoney(draft.dailyRate),
                    rentedQty = draft.quantity
                )
                matUpdates += draft.materialId to mapOf(
                    "availableQty" to newAvail,
                    "rentedQty" to newRented,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                adjWrites += mapOf(
                    "userId" to uid,
                    "materialId" to draft.materialId,
                    "materialName" to matName,
                    "adjustmentType" to AdjustmentType.RENT_OUT.name,
                    "quantity" to draft.quantity,
                    "previousAvailable" to avail,
                    "newAvailable" to newAvail,
                    "reason" to "Rented to ${customer.name}",
                    "referenceBillNumber" to billNumber,
                    "dateIso" to startDateIso,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            }

            // WRITE PHASE
            if (settingsSnap.exists()) {
                tx.update(
                    settingsRef,
                    mapOf(
                        "billCounter" to nextBillCounter,
                        "receiptCounter" to nextReceiptCounter,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                tx.set(
                    settingsRef,
                    mapOf(
                        "userId" to uid,
                        "businessName" to "GM ENTERPRISES",
                        "ownerName" to "",
                        "phone" to "",
                        "address" to "",
                        "gstNumber" to "",
                        "defaultTerms" to "1. Return day is included in rental days.\n2. Damaged or missing items are charged at replacement value.",
                        "lowStockThreshold" to 10L,
                        "language" to AppLanguage.ENGLISH.name,
                        "billCounter" to nextBillCounter,
                        "receiptCounter" to nextReceiptCounter,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            matUpdates.forEach { (matId, upd) ->
                tx.update(col(uid, "materials").document(matId), upd)
            }
            adjWrites.forEach { adj ->
                tx.set(col(uid, "stock_adjustments").document(), adj)
            }

            tx.set(
                rentalRef,
                mapOf(
                    "userId" to uid,
                    "billNumber" to billNumber,
                    "customerId" to customer.id,
                    "customerName" to customer.name,
                    "customerMobile" to customer.mobile,
                    "startDateIso" to startDateIso,
                    "status" to RentalStatus.ACTIVE.name,
                    "items" to lineItems.map { it.toMap() },
                    "otherCharges" to RentalCalculator.roundMoney(otherCharges),
                    "otherChargesNote" to otherChargesNote.trim().take(200),
                    "settledReturnRent" to 0.0,
                    "totalDamageCharges" to 0.0,
                    "totalPaid" to RentalCalculator.roundMoney(advanceAmount),
                    "notes" to notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val summaryText = lineItems.joinToString(", ") { "${it.materialName} (${it.rentedQty})" }
            tx.set(
                txLogRef,
                buildTxMap(
                    uid = uid,
                    type = TransactionType.RENTAL_CREATED,
                    title = "Rental Bill $billNumber",
                    details = "$summaryText • Start: $startDateIso",
                    customerName = customer.name,
                    billNumber = billNumber,
                    amount = RentalCalculator.roundMoney(otherCharges),
                    dateIso = startDateIso
                )
            )

            if (advanceAmount > 0.0 && payRef != null && payTxRef != null) {
                val safeKey = "adv_${idempotencyKey}".take(100)
                tx.set(
                    payRef,
                    mapOf(
                        "userId" to uid,
                        "rentalId" to rentalRef.id,
                        "billNumber" to billNumber,
                        "customerId" to customer.id,
                        "customerName" to customer.name,
                        "receiptNumber" to receiptNumber,
                        "amount" to RentalCalculator.roundMoney(advanceAmount),
                        "method" to advanceMethod.name,
                        "referenceNo" to "",
                        "paymentDateIso" to startDateIso,
                        "idempotencyKey" to safeKey,
                        "notes" to "Advance payment on bill creation",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    payTxRef,
                    buildTxMap(
                        uid = uid,
                        type = TransactionType.PAYMENT,
                        title = "Advance Payment $receiptNumber",
                        details = "${advanceMethod.name} received for $billNumber",
                        customerName = customer.name,
                        billNumber = billNumber,
                        amount = RentalCalculator.roundMoney(advanceAmount),
                        dateIso = today
                    )
                )
            }
            billNumber
        }.await()

        billNo
    }

    override suspend fun recordPartialReturn(
        rentalId: String,
        returnDateIso: String,
        requests: List<RentalCalculator.ReturnCalculationItem>,
        damageCharges: Double,
        notes: String
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "rentals/$rentalId") { uid ->
        require(damageCharges >= 0.0) { "Damage charges cannot be negative" }
        val rentalRef = col(uid, "rentals").document(rentalId)
        val returnRef = col(uid, "return_records").document()
        val txLogRef = col(uid, "transactions").document()

        val activeRequests = requests.filter { it.totalReturningQty > 0L }
        require(activeRequests.isNotEmpty()) { "Enter at least one quantity to return" }

        db.runTransaction { tx ->
            // READ PHASE
            val rentalSnap = tx.get(rentalRef)
            check(rentalSnap.exists()) { "Rental bill not found" }
            val currentRental = rentalSnap.toObject(Rental::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Could not read rental bill")

            val matSnaps = activeRequests.associate { req ->
                req.item.materialId to tx.get(col(uid, "materials").document(req.item.materialId))
            }

            // Compute exact inclusive return days & rent using historical snapshot dailyRate
            val preview = RentalCalculator.computePartialReturn(currentRental, returnDateIso, activeRequests)
            val newSettledRent = RentalCalculator.roundMoney(currentRental.settledReturnRent + preview.returnedRentAmount)
            val newDamageTotal = RentalCalculator.roundMoney(currentRental.totalDamageCharges + damageCharges)

            // WRITE PHASE
            for (retLine in preview.returnLineItems) {
                val mSnap = matSnaps[retLine.materialId]
                if (mSnap != null && mSnap.exists()) {
                    val avail = mSnap.getLong("availableQty") ?: 0L
                    val rented = mSnap.getLong("rentedQty") ?: 0L
                    val damaged = mSnap.getLong("damagedQty") ?: 0L
                    val missing = mSnap.getLong("missingQty") ?: 0L

                    val newAvail = avail + retLine.returnedGoodQty
                    val newRented = (rented - retLine.totalQty()).coerceAtLeast(0L)
                    val newDamaged = damaged + retLine.damagedQty
                    val newMissing = missing + retLine.missingQty

                    tx.update(
                        col(uid, "materials").document(retLine.materialId),
                        mapOf(
                            "availableQty" to newAvail,
                            "rentedQty" to newRented,
                            "damagedQty" to newDamaged,
                            "missingQty" to newMissing,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        col(uid, "stock_adjustments").document(),
                        mapOf(
                            "userId" to uid,
                            "materialId" to retLine.materialId,
                            "materialName" to retLine.materialName,
                            "adjustmentType" to AdjustmentType.RETURN_IN.name,
                            "quantity" to retLine.totalQty(),
                            "previousAvailable" to avail,
                            "newAvailable" to newAvail,
                            "reason" to "Returned (Good: ${retLine.returnedGoodQty}, Dmg: ${retLine.damagedQty}, Miss: ${retLine.missingQty})",
                            "referenceBillNumber" to currentRental.billNumber,
                            "dateIso" to returnDateIso,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            tx.update(
                rentalRef,
                mapOf(
                    "status" to preview.newStatus.name,
                    "items" to preview.updatedRentalItems.map { it.toMap() },
                    "settledReturnRent" to newSettledRent,
                    "totalDamageCharges" to newDamageTotal,
                    "lastReturnDateIso" to returnDateIso,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            tx.set(
                returnRef,
                mapOf(
                    "userId" to uid,
                    "rentalId" to rentalId,
                    "billNumber" to currentRental.billNumber,
                    "customerId" to currentRental.customerId,
                    "customerName" to currentRental.customerName,
                    "returnDateIso" to returnDateIso,
                    "daysCharged" to preview.daysCharged,
                    "returnedRentAmount" to preview.returnedRentAmount,
                    "damageCharges" to RentalCalculator.roundMoney(damageCharges),
                    "items" to preview.returnLineItems.map { it.toMap() },
                    "notes" to notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val txType = if (preview.newStatus == RentalStatus.COMPLETED) {
                TransactionType.FULL_RETURN
            } else {
                TransactionType.PARTIAL_RETURN
            }
            val retSummary = preview.returnLineItems.joinToString(", ") { "${it.materialName} (${it.totalQty()})" }
            tx.set(
                txLogRef,
                buildTxMap(
                    uid = uid,
                    type = txType,
                    title = "${if (txType == TransactionType.FULL_RETURN) "Full" else "Partial"} Return ${currentRental.billNumber}",
                    details = "$retSummary • ${preview.daysCharged}d incl. return day",
                    customerName = currentRental.customerName,
                    billNumber = currentRental.billNumber,
                    amount = RentalCalculator.roundMoney(preview.returnedRentAmount + damageCharges),
                    dateIso = returnDateIso
                )
            )
        }.await()
    }

    override suspend fun recordPayment(
        rentalId: String,
        amount: Double,
        method: PaymentMethod,
        paymentDateIso: String,
        referenceNo: String,
        notes: String,
        idempotencyKey: String
    ): Result<String> = safeWrite(OperationType.CREATE, "payments") { uid ->
        require(amount > 0.0) { "Payment amount must be greater than zero" }
        val safeKey = idempotencyKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(100)
        require(safeKey.length >= 8) { "Invalid payment key" }

        val settingsRef = col(uid, "settings").document("business")
        val rentalRef = col(uid, "rentals").document(rentalId)
        val payRef = col(uid, "payments").document("pay_$safeKey")
        val txLogRef = col(uid, "transactions").document()

        db.runTransaction { tx ->
            // READ PHASE
            val existingPay = tx.get(payRef)
            if (existingPay.exists()) {
                throw IllegalStateException("Duplicate payment prevented")
            }
            val settingsSnap = tx.get(settingsRef)
            val rentalSnap = tx.get(rentalRef)
            check(rentalSnap.exists()) { "Rental bill not found" }

            val billNumber = rentalSnap.getString("billNumber") ?: ""
            val customerId = rentalSnap.getString("customerId") ?: ""
            val customerName = rentalSnap.getString("customerName") ?: ""
            val prevPaid = rentalSnap.getDouble("totalPaid") ?: 0.0
            val newPaid = RentalCalculator.roundMoney(prevPaid + amount)

            val prevRcp = settingsSnap.getLong("receiptCounter") ?: 0L
            val nextRcp = prevRcp + 1L
            val receiptNumber = RentalCalculator.buildReceiptNumber(nextRcp)

            // WRITE PHASE
            if (settingsSnap.exists()) {
                tx.update(
                    settingsRef,
                    mapOf(
                        "receiptCounter" to nextRcp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            tx.update(
                rentalRef,
                mapOf(
                    "totalPaid" to newPaid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                payRef,
                mapOf(
                    "userId" to uid,
                    "rentalId" to rentalId,
                    "billNumber" to billNumber,
                    "customerId" to customerId,
                    "customerName" to customerName,
                    "receiptNumber" to receiptNumber,
                    "amount" to RentalCalculator.roundMoney(amount),
                    "method" to method.name,
                    "referenceNo" to referenceNo.trim().take(80),
                    "paymentDateIso" to paymentDateIso,
                    "idempotencyKey" to safeKey,
                    "notes" to notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                txLogRef,
                buildTxMap(
                    uid = uid,
                    type = TransactionType.PAYMENT,
                    title = "Payment $receiptNumber ($billNumber)",
                    details = "${method.name}${if (referenceNo.isNotBlank()) " • Ref: $referenceNo" else ""}",
                    customerName = customerName,
                    billNumber = billNumber,
                    amount = RentalCalculator.roundMoney(amount),
                    dateIso = paymentDateIso
                )
            )
            receiptNumber
        }.await()
    }

    override suspend fun updateRentalChargesAndNotes(
        rentalId: String,
        otherCharges: Double,
        otherChargesNote: String,
        notes: String
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "rentals/$rentalId") { uid ->
        require(otherCharges >= 0.0) { "Charges cannot be negative" }
        val rentalRef = col(uid, "rentals").document(rentalId)
        val txRef = col(uid, "transactions").document()
        db.runTransaction { tx ->
            val snap = tx.get(rentalRef)
            check(snap.exists()) { "Rental not found" }
            val billNumber = snap.getString("billNumber") ?: ""
            val customerName = snap.getString("customerName") ?: ""
            val oldCharges = snap.getDouble("otherCharges") ?: 0.0

            tx.update(
                rentalRef,
                mapOf(
                    "otherCharges" to RentalCalculator.roundMoney(otherCharges),
                    "otherChargesNote" to otherChargesNote.trim().take(200),
                    "notes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                txRef,
                buildTxMap(
                    uid = uid,
                    type = TransactionType.BILL_MODIFIED,
                    title = "Bill Updated $billNumber",
                    details = "Other charges: ${RentalCalculator.formatInr(oldCharges)} → ${RentalCalculator.formatInr(otherCharges)}",
                    customerName = customerName,
                    billNumber = billNumber,
                    amount = RentalCalculator.roundMoney(otherCharges)
                )
            )
        }.await()
    }

    override suspend fun addExpense(
        title: String,
        category: String,
        amount: Double,
        dateIso: String,
        notes: String
    ): Result<Unit> = safeWrite(OperationType.CREATE, "expenses") { uid ->
        require(title.isNotBlank()) { "Enter expense title" }
        require(amount > 0.0) { "Expense amount must be positive" }
        val expRef = col(uid, "expenses").document()
        val txRef = col(uid, "transactions").document()
        val batch = db.batch()
        batch.set(
            expRef,
            mapOf(
                "userId" to uid,
                "title" to title.trim().take(120),
                "category" to category.trim().ifBlank { "General" }.take(60),
                "amount" to RentalCalculator.roundMoney(amount),
                "expenseDateIso" to dateIso,
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            txRef,
            buildTxMap(
                uid = uid,
                type = TransactionType.EXPENSE,
                title = "Expense: ${title.trim()}",
                details = category.trim().ifBlank { "General" },
                customerName = "",
                billNumber = "",
                amount = RentalCalculator.roundMoney(amount),
                dateIso = dateIso
            )
        )
        batch.commit().await()
    }

    override suspend fun saveCloudBackup(label: String, bundle: BackupBundle): Result<Unit> =
        safeWrite(OperationType.CREATE, "backups") { uid ->
            val json = BackupManager.serializeToJson(bundle)
            val docRef = col(uid, "backups").document()
            val txRef = col(uid, "transactions").document()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "label" to label.trim().ifBlank { "Cloud Backup" }.take(120),
                "customerCount" to bundle.customers.size.toLong(),
                "materialCount" to bundle.materials.size.toLong(),
                "rentalCount" to bundle.rentals.size.toLong(),
                "paymentCount" to bundle.payments.size.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            // Keep safely under Firestore's 1MB document cap
            if (json.toByteArray(Charsets.UTF_8).size <= 850_000) {
                payload["payloadJson"] = json
            }
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.set(
                txRef,
                buildTxMap(
                    uid = uid,
                    type = TransactionType.BACKUP,
                    title = "Cloud Backup Created",
                    details = "${bundle.customers.size} customers, ${bundle.materials.size} materials, ${bundle.rentals.size} bills",
                    customerName = "",
                    billNumber = "",
                    amount = 0.0
                )
            )
            batch.commit().await()
        }

    override suspend fun restoreFromBackupBundle(bundle: BackupBundle): Result<Unit> =
        safeWrite(OperationType.WRITE, "restore") { uid ->
            // Write settings, customers, materials, rentals, returns, payments, expenses in chunked batches
            val operations = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            operations += col(uid, "settings").document("business") to mapOf(
                "userId" to uid,
                "businessName" to bundle.settings.businessName.ifBlank { "GM ENTERPRISES" }.take(100),
                "ownerName" to bundle.settings.ownerName.take(100),
                "phone" to bundle.settings.phone.take(30),
                "address" to bundle.settings.address.take(300),
                "gstNumber" to bundle.settings.gstNumber.take(40),
                "defaultTerms" to bundle.settings.defaultTerms.take(600),
                "lowStockThreshold" to bundle.settings.lowStockThreshold.coerceAtLeast(0L),
                "language" to bundle.settings.resolvedLanguage().name,
                "billCounter" to bundle.settings.billCounter.coerceAtLeast(0L),
                "receiptCounter" to bundle.settings.receiptCounter.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            bundle.customers.forEach { c ->
                val id = c.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                operations += col(uid, "customers").document(id) to mapOf(
                    "userId" to uid,
                    "name" to c.name.ifBlank { "Customer" }.take(120),
                    "mobile" to c.mobile.ifBlank { "00000" }.take(20),
                    "address" to c.address.take(300),
                    "notes" to c.notes.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            bundle.materials.forEach { m ->
                val id = m.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                operations += col(uid, "materials").document(id) to mapOf(
                    "userId" to uid,
                    "name" to m.name.ifBlank { "Material" }.take(120),
                    "category" to m.category.ifBlank { "General" }.take(60),
                    "unit" to m.unit.ifBlank { "Pcs" }.take(30),
                    "dailyRate" to m.dailyRate.coerceAtLeast(0.0),
                    "totalQty" to m.totalQty.coerceAtLeast(0L),
                    "availableQty" to m.availableQty.coerceAtLeast(0L),
                    "rentedQty" to m.rentedQty.coerceAtLeast(0L),
                    "damagedQty" to m.damagedQty.coerceAtLeast(0L),
                    "missingQty" to m.missingQty.coerceAtLeast(0L),
                    "lowStockAlert" to m.lowStockAlert.coerceAtLeast(0L),
                    "description" to m.description.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            bundle.rentals.forEach { r ->
                val id = r.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                val map = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "billNumber" to r.billNumber.ifBlank { "GM-RESTORED" }.take(40),
                    "customerId" to r.customerId.ifBlank { "unknown" }.take(120),
                    "customerName" to r.customerName.ifBlank { "Customer" }.take(120),
                    "customerMobile" to r.customerMobile.take(20),
                    "startDateIso" to r.startDateIso.ifBlank { RentalCalculator.todayIso() },
                    "status" to r.resolvedStatus().name,
                    "items" to r.items.take(50).map { it.toMap() },
                    "otherCharges" to r.otherCharges.coerceAtLeast(0.0),
                    "otherChargesNote" to r.otherChargesNote.take(200),
                    "settledReturnRent" to r.settledReturnRent.coerceAtLeast(0.0),
                    "totalDamageCharges" to r.totalDamageCharges.coerceAtLeast(0.0),
                    "totalPaid" to r.totalPaid.coerceAtLeast(0.0),
                    "notes" to r.notes.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (r.lastReturnDateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                    map["lastReturnDateIso"] = r.lastReturnDateIso
                }
                operations += col(uid, "rentals").document(id) to map
            }

            // Use set only on non-existing documents for immutable records to avoid rule denial on updates
            bundle.returns.forEach { ret ->
                val id = ret.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                val ref = col(uid, "return_records").document(id)
                if (!ref.get().await().exists() && ret.items.isNotEmpty()) {
                    operations += ref to mapOf(
                        "userId" to uid,
                        "rentalId" to ret.rentalId.ifBlank { "unknown" }.take(120),
                        "billNumber" to ret.billNumber.ifBlank { "GM-RESTORED" }.take(40),
                        "customerId" to ret.customerId.ifBlank { "unknown" }.take(120),
                        "customerName" to ret.customerName.ifBlank { "Customer" }.take(120),
                        "returnDateIso" to ret.returnDateIso.ifBlank { RentalCalculator.todayIso() },
                        "daysCharged" to ret.daysCharged.coerceAtLeast(1L),
                        "returnedRentAmount" to ret.returnedRentAmount.coerceAtLeast(0.0),
                        "damageCharges" to ret.damageCharges.coerceAtLeast(0.0),
                        "items" to ret.items.take(50).map { it.toMap() },
                        "notes" to ret.notes.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            bundle.payments.forEach { p ->
                val id = p.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                val ref = col(uid, "payments").document(id)
                if (!ref.get().await().exists() && p.amount > 0.0) {
                    operations += ref to mapOf(
                        "userId" to uid,
                        "rentalId" to p.rentalId.ifBlank { "unknown" }.take(120),
                        "billNumber" to p.billNumber.ifBlank { "GM-RESTORED" }.take(40),
                        "customerId" to p.customerId.ifBlank { "unknown" }.take(120),
                        "customerName" to p.customerName.ifBlank { "Customer" }.take(120),
                        "receiptNumber" to p.receiptNumber.ifBlank { "RCP-RESTORED" }.take(40),
                        "amount" to p.amount,
                        "method" to p.resolvedMethod().name,
                        "referenceNo" to p.referenceNo.take(80),
                        "paymentDateIso" to p.paymentDateIso.ifBlank { RentalCalculator.todayIso() },
                        "idempotencyKey" to p.idempotencyKey.ifBlank { "restored_${id}" }.take(100),
                        "notes" to p.notes.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            bundle.expenses.forEach { e ->
                val id = e.id.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) } ?: UUID.randomUUID().toString()
                val ref = col(uid, "expenses").document(id)
                if (!ref.get().await().exists() && e.amount > 0.0) {
                    operations += ref to mapOf(
                        "userId" to uid,
                        "title" to e.title.ifBlank { "Expense" }.take(120),
                        "category" to e.category.ifBlank { "General" }.take(60),
                        "amount" to e.amount,
                        "expenseDateIso" to e.expenseDateIso.ifBlank { RentalCalculator.todayIso() },
                        "notes" to e.notes.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.set(ref, map) }
                batch.commit().await()
            }

            col(uid, "transactions").document().set(
                buildTxMap(
                    uid = uid,
                    type = TransactionType.BACKUP,
                    title = "Backup Restored",
                    details = "Restored ${bundle.customers.size} customers, ${bundle.materials.size} materials, ${bundle.rentals.size} bills",
                    customerName = "",
                    billNumber = "",
                    amount = 0.0
                )
            ).await()
        }

    private fun buildTxMap(
        uid: String,
        type: TransactionType,
        title: String,
        details: String,
        customerName: String,
        billNumber: String,
        amount: Double,
        dateIso: String = RentalCalculator.todayIso()
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "type" to type.name,
        "title" to title.take(160),
        "details" to details.take(600),
        "customerName" to customerName.take(120),
        "billNumber" to billNumber.take(40),
        "amount" to amount.coerceAtLeast(0.0),
        "dateIso" to dateIso,
        "createdAt" to FieldValue.serverTimestamp()
    )
}
