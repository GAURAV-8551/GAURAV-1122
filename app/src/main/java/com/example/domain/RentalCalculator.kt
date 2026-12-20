package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

/**
 * Core Business Calculation Engine for GM Enterprises.
 *
 * CRITICAL RENTAL RULES:
 * 1. Return date MUST be included in rental days.
 *    Example: Delivery 2026-12-01, Return 2026-12-05 -> 5 days (inclusive).
 * 2. Partial returns calculate rent ONLY on returned quantities up to their return date.
 * 3. Remaining pending quantities continue generating rent through [asOfDateIso] (inclusive).
 * 4. Historical dailyRate stored on each RentalLineItem is ALWAYS used (never overwritten by rate changes).
 * 5. Outstanding Balance = (Settled Return Rent + Active Pending Rent + Other Charges + Damage Charges) - Total Paid.
 */
object RentalCalculator {

    private val isoRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Calendar.getInstance().time)
    }

    fun formatDisplayDate(isoDate: String): String {
        if (!isoRegex.matches(isoDate)) return isoDate
        val parts = isoDate.split("-")
        val months = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val y = parts[0]
        val m = parts[1].toIntOrNull()?.coerceIn(1, 12) ?: 1
        val d = parts[2]
        return "$d ${months[m - 1]} $y"
    }

    fun epochDayFromIso(isoDate: String): Long {
        require(isoRegex.matches(isoDate)) { "Invalid ISO date: $isoDate" }
        val parts = isoDate.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val day = parts[2].toInt()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    fun isoFromMillis(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Inclusive rental days between start date and end/return date.
     * Example: 2026-12-01 to 2026-12-05 -> 5 days.
     * Same-day delivery and return -> 1 day.
     */
    fun daysBetweenInclusive(startDateIso: String, endDateIso: String): Long {
        if (!isoRegex.matches(startDateIso) || !isoRegex.matches(endDateIso)) return 1L
        val start = epochDayFromIso(startDateIso)
        val end = epochDayFromIso(endDateIso)
        val diff = end - start + 1L
        return if (diff < 1L) 1L else diff
    }

    /**
     * Returns true if [dateIso] is within the last [daysInclusive] days ending on [todayIso].
     */
    fun isWithinLastDays(dateIso: String, todayIso: String, daysInclusive: Long): Boolean {
        if (!isoRegex.matches(dateIso) || !isoRegex.matches(todayIso)) return false
        val diff = epochDayFromIso(todayIso) - epochDayFromIso(dateIso)
        return diff in 0 until daysInclusive
    }

    fun isSameMonth(dateIso: String, todayIso: String): Boolean =
        dateIso.length >= 7 && todayIso.length >= 7 && dateIso.substring(0, 7) == todayIso.substring(0, 7)

    fun isSameYear(dateIso: String, todayIso: String): Boolean =
        dateIso.length >= 4 && todayIso.length >= 4 && dateIso.substring(0, 4) == todayIso.substring(0, 4)

    fun roundMoney(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun calculateLineRent(daysInclusive: Long, dailyRate: Double, quantity: Long): Double {
        if (quantity <= 0L || dailyRate <= 0.0) return 0.0
        val safeDays = daysInclusive.coerceAtLeast(1L)
        return roundMoney(safeDays * dailyRate * quantity)
    }

    data class RentalSummary(
        val daysRunning: Long,
        val settledReturnRent: Double,
        val activePendingRent: Double,
        val totalRent: Double,
        val otherCharges: Double,
        val damageCharges: Double,
        val grandTotal: Double,
        val totalPaid: Double,
        val outstandingBalance: Double,
        val totalRentedQty: Long,
        val totalReturnedQty: Long,
        val totalPendingQty: Long
    )

    /**
     * Computes live, exact bill totals for any rental as of [asOfDateIso].
     * For COMPLETED bills, activePendingRent is 0 and settledReturnRent equals the full historical rent.
     */
    fun summarizeRental(rental: Rental, asOfDateIso: String = todayIso()): RentalSummary {
        val totalRented = rental.items.sumOf { it.rentedQty }
        val totalReturned = rental.items.sumOf { it.totalAccountedQty() }
        val totalPending = rental.items.sumOf { it.pendingQty() }

        val effectiveEndDate = when {
            rental.resolvedStatus() == RentalStatus.COMPLETED && rental.lastReturnDateIso.isNotBlank() -> rental.lastReturnDateIso
            else -> asOfDateIso
        }
        val daysRunning = if (rental.startDateIso.isNotBlank()) {
            daysBetweenInclusive(rental.startDateIso, effectiveEndDate)
        } else 1L

        val activePendingRent = roundMoney(
            rental.items.sumOf { item ->
                val pending = item.pendingQty()
                if (pending > 0L) calculateLineRent(daysRunning, item.dailyRate, pending) else 0.0
            }
        )

        val totalRent = roundMoney(rental.settledReturnRent + activePendingRent)
        val grandTotal = roundMoney(totalRent + rental.otherCharges + rental.totalDamageCharges)
        val balance = roundMoney(grandTotal - rental.totalPaid)

        return RentalSummary(
            daysRunning = daysRunning,
            settledReturnRent = roundMoney(rental.settledReturnRent),
            activePendingRent = activePendingRent,
            totalRent = totalRent,
            otherCharges = roundMoney(rental.otherCharges),
            damageCharges = roundMoney(rental.totalDamageCharges),
            grandTotal = grandTotal,
            totalPaid = roundMoney(rental.totalPaid),
            outstandingBalance = balance,
            totalRentedQty = totalRented,
            totalReturnedQty = totalReturned,
            totalPendingQty = totalPending
        )
    }

    data class ReturnCalculationItem(
        val item: RentalLineItem,
        val returnGoodQty: Long,
        val damagedQty: Long,
        val missingQty: Long
    ) {
        val totalReturningQty: Long get() = returnGoodQty + damagedQty + missingQty
    }

    data class ReturnPreview(
        val daysCharged: Long,
        val returnLineItems: List<ReturnLineItem>,
        val updatedRentalItems: List<RentalLineItem>,
        val returnedRentAmount: Double,
        val newStatus: RentalStatus
    )

    /**
     * Validates and computes a partial or full material return transaction.
     * Throws IllegalArgumentException if any quantity exceeds pending quantity or is negative.
     */
    fun computePartialReturn(
        rental: Rental,
        returnDateIso: String,
        requests: List<ReturnCalculationItem>
    ): ReturnPreview {
        require(isoRegex.matches(returnDateIso)) { "Invalid return date" }
        val startEpoch = epochDayFromIso(rental.startDateIso)
        val returnEpoch = epochDayFromIso(returnDateIso)
        require(returnEpoch >= startEpoch) { "Return date cannot be before delivery date (${rental.startDateIso})" }

        val daysCharged = daysBetweenInclusive(rental.startDateIso, returnDateIso)
        val requestByMatId = requests.associateBy { it.item.materialId }

        val returnLines = mutableListOf<ReturnLineItem>()
        val updatedItems = rental.items.map { existing ->
            val req = requestByMatId[existing.materialId]
            if (req == null || req.totalReturningQty == 0L) {
                existing
            } else {
                require(req.returnGoodQty >= 0 && req.damagedQty >= 0 && req.missingQty >= 0) {
                    "Return quantities cannot be negative"
                }
                val pending = existing.pendingQty()
                require(req.totalReturningQty <= pending) {
                    "Cannot return ${req.totalReturningQty} of ${existing.materialName}; only $pending pending"
                }
                val lineRent = calculateLineRent(daysCharged, existing.dailyRate, req.totalReturningQty)
                returnLines += ReturnLineItem(
                    materialId = existing.materialId,
                    materialName = existing.materialName,
                    dailyRate = existing.dailyRate,
                    returnedGoodQty = req.returnGoodQty,
                    damagedQty = req.damagedQty,
                    missingQty = req.missingQty,
                    lineRent = lineRent
                )
                existing.copy(
                    returnedQty = existing.returnedQty + req.returnGoodQty,
                    damagedReturnedQty = existing.damagedReturnedQty + req.damagedQty,
                    missingReturnedQty = existing.missingReturnedQty + req.missingQty
                )
            }
        }

        require(returnLines.isNotEmpty()) { "Enter at least one material quantity to return" }

        val totalPendingAfter = updatedItems.sumOf { it.pendingQty() }
        val totalReturnedAfter = updatedItems.sumOf { it.totalAccountedQty() }
        val newStatus = when {
            totalPendingAfter == 0L -> RentalStatus.COMPLETED
            totalReturnedAfter > 0L -> RentalStatus.PARTIAL_RETURN
            else -> RentalStatus.ACTIVE
        }
        val returnedRentTotal = roundMoney(returnLines.sumOf { it.lineRent })

        return ReturnPreview(
            daysCharged = daysCharged,
            returnLineItems = returnLines,
            updatedRentalItems = updatedItems,
            returnedRentAmount = returnedRentTotal,
            newStatus = newStatus
        )
    }

    fun formatInr(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return formatter.format(roundMoney(amount))
    }

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
    }

    fun buildBillNumber(counter: Long): String = "GM-${counter.toString().padStart(4, '0')}"
    fun buildReceiptNumber(counter: Long): String = "RCP-${counter.toString().padStart(4, '0')}"
}
