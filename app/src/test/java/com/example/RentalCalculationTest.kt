package com.example

import com.example.domain.BusinessSettings
import com.example.domain.Customer
import com.example.domain.Material
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.RentalLineItem
import com.example.domain.RentalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RentalCalculationTest {

    @Test
    fun `return day is ALWAYS included in rental days`() {
        // User's exact example: Delivery 1 December, Return 5 December -> 5 days
        assertEquals(5L, RentalCalculator.daysBetweenInclusive("2026-12-01", "2026-12-05"))
        // Same-day delivery & return -> 1 day
        assertEquals(1L, RentalCalculator.daysBetweenInclusive("2026-12-01", "2026-12-01"))
        // Across year boundary: 30 Dec to 2 Jan -> 4 days (30, 31, 1, 2)
        assertEquals(4L, RentalCalculator.daysBetweenInclusive("2026-12-30", "2027-01-02"))
    }

    @Test
    fun `line rent uses inclusive days times rate times quantity`() {
        // 5 days * Rs 25 * 40 sheets = Rs 5,000
        assertEquals(5000.0, RentalCalculator.calculateLineRent(5L, 25.0, 40L), 0.001)
    }

    @Test
    fun `partial return matches user example and keeps bill open`() {
        // User's example: 100 plywood (@20), 50 plates (@10), 30 props (@15)
        val rental = Rental(
            id = "r1",
            billNumber = "GM-0001",
            customerId = "c1",
            customerName = "Ramesh Patil",
            startDateIso = "2026-12-01",
            status = RentalStatus.ACTIVE.name,
            items = listOf(
                RentalLineItem("ply", "Plywood Sheet", "Sheet", 20.0, rentedQty = 100),
                RentalLineItem("plt", "Plate", "Pcs", 10.0, rentedQty = 50),
                RentalLineItem("prp", "Prop", "Pcs", 15.0, rentedQty = 30)
            )
        )

        // Return 40 plywood and 20 plates on 5 December (5 days inclusive)
        val preview = RentalCalculator.computePartialReturn(
            rental = rental,
            returnDateIso = "2026-12-05",
            requests = listOf(
                RentalCalculator.ReturnCalculationItem(rental.items[0], returnGoodQty = 40, damagedQty = 0, missingQty = 0),
                RentalCalculator.ReturnCalculationItem(rental.items[1], returnGoodQty = 20, damagedQty = 0, missingQty = 0)
            )
        )

        assertEquals(5L, preview.daysCharged)
        // Plywood: 5 * 20 * 40 = 4000, Plates: 5 * 10 * 20 = 1000 -> total 5000
        assertEquals(5000.0, preview.returnedRentAmount, 0.001)
        // Bill MUST stay PARTIAL_RETURN, never COMPLETED
        assertEquals(RentalStatus.PARTIAL_RETURN, preview.newStatus)
        // Pending quantities continue running
        assertEquals(60L, preview.updatedRentalItems[0].pendingQty())
        assertEquals(30L, preview.updatedRentalItems[1].pendingQty())
        assertEquals(30L, preview.updatedRentalItems[2].pendingQty())

        // Verify live bill balance as of 10 December (10 days inclusive)
        val updatedRental = rental.copy(
            status = preview.newStatus.name,
            items = preview.updatedRentalItems,
            settledReturnRent = preview.returnedRentAmount,
            otherCharges = 500.0,
            totalDamageCharges = 200.0,
            totalPaid = 3000.0
        )
        val summary = RentalCalculator.summarizeRental(updatedRental, asOfDateIso = "2026-12-10")
        assertEquals(10L, summary.daysRunning)
        // Remaining rent for 10 days:
        // Plywood: 10 * 20 * 60 = 12000
        // Plates: 10 * 10 * 30 = 3000
        // Props: 10 * 15 * 30 = 4500 -> activePendingRent = 19500
        assertEquals(19500.0, summary.activePendingRent, 0.001)
        assertEquals(24500.0, summary.totalRent, 0.001)
        // Grand total = 24500 + 500 + 200 = 25200; Outstanding = 25200 - 3000 = 22200
        assertEquals(25200.0, summary.grandTotal, 0.001)
        assertEquals(22200.0, summary.outstandingBalance, 0.001)
    }

    @Test
    fun `full return of remaining quantities marks bill COMPLETED`() {
        val rental = Rental(
            id = "r2",
            billNumber = "GM-0002",
            startDateIso = "2026-12-01",
            status = RentalStatus.PARTIAL_RETURN.name,
            items = listOf(
                RentalLineItem("ply", "Plywood", "Sheet", 25.0, rentedQty = 10, returnedQty = 4)
            ),
            settledReturnRent = 500.0
        )
        val preview = RentalCalculator.computePartialReturn(
            rental = rental,
            returnDateIso = "2026-12-04",
            requests = listOf(
                RentalCalculator.ReturnCalculationItem(rental.items[0], returnGoodQty = 4, damagedQty = 1, missingQty = 1)
            )
        )
        assertEquals(4L, preview.daysCharged)
        assertEquals(RentalStatus.COMPLETED, preview.newStatus)
        assertEquals(0L, preview.updatedRentalItems[0].pendingQty())
        // 4 days * 25 * 6 = 600
        assertEquals(600.0, preview.returnedRentAmount, 0.001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `returning more than pending quantity throws error`() {
        val rental = Rental(
            id = "r3",
            billNumber = "GM-0003",
            startDateIso = "2026-12-01",
            items = listOf(RentalLineItem("ply", "Plywood", "Sheet", 20.0, rentedQty = 10, returnedQty = 6))
        )
        RentalCalculator.computePartialReturn(
            rental = rental,
            returnDateIso = "2026-12-05",
            requests = listOf(
                RentalCalculator.ReturnCalculationItem(rental.items[0], returnGoodQty = 5, damagedQty = 0, missingQty = 0)
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `return date before delivery date throws error`() {
        val rental = Rental(
            id = "r4",
            billNumber = "GM-0004",
            startDateIso = "2026-12-10",
            items = listOf(RentalLineItem("ply", "Plywood", "Sheet", 20.0, rentedQty = 5))
        )
        RentalCalculator.computePartialReturn(
            rental = rental,
            returnDateIso = "2026-12-09",
            requests = listOf(
                RentalCalculator.ReturnCalculationItem(rental.items[0], returnGoodQty = 5, damagedQty = 0, missingQty = 0)
            )
        )
    }

    @Test
    fun `historical rate snapshot is preserved even if master material rate changes`() {
        val oldBillItem = RentalLineItem("ply", "Plywood", "Sheet", dailyRate = 18.0, rentedQty = 10)
        val rental = Rental(
            id = "r5",
            billNumber = "GM-0005",
            startDateIso = "2026-12-01",
            items = listOf(oldBillItem)
        )
        val updatedMasterMaterial = Material(id = "ply", name = "Plywood", dailyRate = 30.0)
        val summary = RentalCalculator.summarizeRental(rental, asOfDateIso = "2026-12-05")
        assertTrue(updatedMasterMaterial.dailyRate > oldBillItem.dailyRate)
        // Must still bill at Rs 18 * 5 days * 10 = Rs 900, NOT Rs 30!
        assertEquals(900.0, summary.activePendingRent, 0.001)
    }
}
