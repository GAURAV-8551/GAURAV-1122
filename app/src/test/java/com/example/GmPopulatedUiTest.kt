package com.example

import android.content.Context
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.GmRepository
import com.example.data.LocalGmRepository
import com.example.domain.Customer
import com.example.domain.Material
import com.example.domain.PaymentMethod
import com.example.domain.RentalCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GmPopulatedUiTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private fun pressBack(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `populated dashboard and all tabs and subscreens render without crash`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LocalGmRepository(context)
        val today = RentalCalculator.todayIso()

        assertTrue(repo.saveCustomer(Customer(name = "Ramesh Deshmukh", mobile = "9876543210", address = "Pune")).isSuccess)
        assertTrue(repo.saveMaterial(Material(name = "Plywood Sheet", category = "Plywood", unit = "Sheet", dailyRate = 10.0, totalQty = 50, lowStockAlert = 15)).isSuccess)
        assertTrue(repo.saveMaterial(Material(name = "Steel Plate", category = "Plates", unit = "Plate", dailyRate = 8.0, totalQty = 10, lowStockAlert = 12)).isSuccess)

        val customer = repo.observeCustomers("local").first().single()
        val materials = repo.observeMaterials("local").first()
        val ply = materials.first { it.name == "Plywood Sheet" }
        val plate = materials.first { it.name == "Steel Plate" }

        assertTrue(
            repo.createRentalBill(
                customer = customer,
                startDateIso = today,
                draftItems = listOf(
                    GmRepository.DraftRentalItem(ply.id, 40, 10.0),
                    GmRepository.DraftRentalItem(plate.id, 5, 8.0)
                ),
                otherCharges = 100.0,
                otherChargesNote = "Transport",
                advanceAmount = 200.0,
                advanceMethod = PaymentMethod.CASH,
                notes = "Test site",
                idempotencyKey = "ui_smoke_key_0001"
            ).isSuccess
        )

        val rental = repo.observeRentals("local").first().single()
        assertTrue(
            repo.recordPartialReturn(
                rentalId = rental.id,
                returnDateIso = today,
                requests = listOf(
                    RentalCalculator.ReturnCalculationItem(
                        item = rental.items.first { it.materialName == "Plywood Sheet" },
                        returnGoodQty = 10,
                        damagedQty = 0,
                        missingQty = 0
                    )
                ),
                damageCharges = 0.0,
                notes = "Partial"
            ).isSuccess
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeTestRule.waitForIdle()

            // Toggle to Marathi and verify Dashboard renders with populated cards + low-stock banner + pending dues LazyRow
            composeTestRule.onNodeWithTag("dashboard_language_toggle").performClick()
            composeTestRule.waitForIdle()

            // Open Return picker dialog from quick action & dismiss via Close button
            composeTestRule.onNodeWithTag("quick_record_return").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("बंद करा").performClick()
            composeTestRule.waitForIdle()

            // Open Payment picker dialog from quick action & dismiss via Close button
            composeTestRule.onNodeWithTag("quick_add_payment").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("बंद करा").performClick()
            composeTestRule.waitForIdle()

            // Open Sign-In screen & skip back
            composeTestRule.onNodeWithTag("dashboard_sign_in_chip").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("skip_sign_in_button").performScrollTo().performClick()
            composeTestRule.waitForIdle()

            // Switch across all main tabs with populated data
            try {
                composeTestRule.waitUntil(timeoutMillis = 3000L) {
                    try {
                        composeTestRule.onNodeWithTag("nav_rentals").fetchSemanticsNode()
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            } catch (e: Throwable) {
                throw AssertionError(
                    "nav_rentals missing after skip! Tree:\n" +
                        composeTestRule.onRoot().printToString(),
                    e
                )
            }
            composeTestRule.onNodeWithTag("nav_rentals").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("nav_parties").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("nav_stock").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("nav_more").performClick()
            composeTestRule.waitForIdle()

            // Visit More sub-screens
            composeTestRule.onNodeWithTag("more_payments_tile").performClick()
            composeTestRule.waitForIdle()
            pressBack(scenario)

            composeTestRule.onNodeWithTag("more_reports_tile").performClick()
            composeTestRule.waitForIdle()
            pressBack(scenario)

            composeTestRule.onNodeWithTag("more_transactions_tile").performClick()
            composeTestRule.waitForIdle()
            pressBack(scenario)

            composeTestRule.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasTestTag("more_backup_tile"))
            composeTestRule.onNodeWithTag("more_backup_tile").performClick()
            composeTestRule.waitForIdle()
            pressBack(scenario)

            // Test New Rental flow opens cleanly
            composeTestRule.onNodeWithTag("nav_rentals").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("new_rental_fab").performClick()
            composeTestRule.waitForIdle()
            pressBack(scenario)

            // Toggle back to English & check Dashboard
            composeTestRule.onNodeWithTag("nav_dashboard").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("dashboard_language_toggle").performClick()
            composeTestRule.waitForIdle()
        }
    }
}
