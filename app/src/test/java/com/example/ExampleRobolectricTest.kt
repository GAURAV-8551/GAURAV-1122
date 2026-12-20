package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupBundle
import com.example.data.BackupManager
import com.example.data.GmRepository
import com.example.data.LocalGmRepository
import com.example.domain.BusinessSettings
import com.example.domain.Customer
import com.example.domain.Material
import com.example.domain.Payment
import com.example.domain.PaymentMethod
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.RentalLineItem
import com.example.domain.RentalStatus
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches GM Enterprises`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("GM Enterprises", context.getString(R.string.app_name))
    }

    @Test
    fun `backup json export and restore roundtrip preserves business records`() {
        val original = BackupBundle(
            settings = BusinessSettings(businessName = "GM ENTERPRISES", phone = "9822001122", billCounter = 5, receiptCounter = 3),
            customers = listOf(Customer(id = "c1", name = "Suresh Patil", mobile = "9822001122", address = "Pune")),
            materials = listOf(Material(id = "m1", name = "Plywood Sheet", category = "Plywood", dailyRate = 25.0, totalQty = 100, availableQty = 60, rentedQty = 40)),
            rentals = listOf(
                Rental(
                    id = "r1",
                    billNumber = "GM-0001",
                    customerId = "c1",
                    customerName = "Suresh Patil",
                    startDateIso = "2026-12-01",
                    items = listOf(RentalLineItem("m1", "Plywood Sheet", "Sheet", 25.0, rentedQty = 40))
                )
            ),
            returns = emptyList(),
            payments = listOf(
                Payment(id = "p1", rentalId = "r1", billNumber = "GM-0001", customerId = "c1", customerName = "Suresh Patil", receiptNumber = "RCP-0001", amount = 1000.0, method = "UPI", paymentDateIso = "2026-12-05", idempotencyKey = "pay_key_12345")
            ),
            stockAdjustments = emptyList(),
            expenses = emptyList(),
            transactions = emptyList()
        )

        val json = BackupManager.serializeToJson(original)
        val restored = BackupManager.parseFromJson(json)

        assertEquals("GM ENTERPRISES", restored.settings.businessName)
        assertEquals(5L, restored.settings.billCounter)
        assertEquals(1, restored.customers.size)
        assertEquals("Suresh Patil", restored.customers[0].name)
        assertEquals(1, restored.materials.size)
        assertEquals(60L, restored.materials[0].availableQty)
        assertEquals(1, restored.rentals.size)
        assertEquals(25.0, restored.rentals[0].items[0].dailyRate, 0.001)
        assertEquals(1, restored.payments.size)
        assertEquals(1000.0, restored.payments[0].amount, 0.001)
    }

    @Test
    fun `local repository persists rental and partial return across restarts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalGmRepository(context)

        assertTrue(repo.saveCustomer(Customer(name = "Ramesh Deshmukh", mobile = "9876543210", address = "Satara")).isSuccess)
        assertTrue(repo.saveMaterial(Material(name = "Plywood Sheet", category = "Plywood", unit = "Sheet", dailyRate = 10.0, totalQty = 100)).isSuccess)

        val customer = repo.observeCustomers("local").first().single()
        val material = repo.observeMaterials("local").first().single()

        val billRes = repo.createRentalBill(
            customer = customer,
            startDateIso = "2026-12-01",
            draftItems = listOf(GmRepository.DraftRentalItem(material.id, 100, 10.0)),
            otherCharges = 0.0,
            otherChargesNote = "",
            advanceAmount = 500.0,
            advanceMethod = PaymentMethod.CASH,
            notes = "",
            idempotencyKey = "offline_key_0001"
        )
        assertTrue(billRes.isSuccess)

        val rental = repo.observeRentals("local").first().single()
        val retRes = repo.recordPartialReturn(
            rentalId = rental.id,
            returnDateIso = "2026-12-05",
            requests = listOf(
                RentalCalculator.ReturnCalculationItem(
                    item = rental.items.single(),
                    returnGoodQty = 40,
                    damagedQty = 0,
                    missingQty = 0
                )
            ),
            damageCharges = 0.0,
            notes = "Partial return"
        )
        assertTrue(retRes.isSuccess)

        // Recreate repository instance to confirm persistence from disk
        val reloaded = LocalGmRepository(context)
        assertTrue(reloaded.hasRecords())
        val reloadedRental = reloaded.observeRentals("local").first().single()
        val reloadedMat = reloaded.observeMaterials("local").first().single()

        assertEquals(RentalStatus.PARTIAL_RETURN, reloadedRental.resolvedStatus())
        // 40 sheets * 10/day * 5 inclusive days (Dec 1..5) = 2000.0
        assertEquals(2000.0, reloadedRental.settledReturnRent, 0.001)
        assertEquals(40L, reloadedMat.availableQty)
        assertEquals(60L, reloadedMat.rentedQty)
    }

    @get:org.junit.Rule
    val composeTestRule = androidx.compose.ui.test.junit4.createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches and navigates across all tabs`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_rentals").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_parties").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_stock").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_more").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_dashboard").performClick()
        composeTestRule.waitForIdle()
    }
}

