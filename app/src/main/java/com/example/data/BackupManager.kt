package com.example.data

import android.content.Context
import com.example.domain.BusinessSettings
import com.example.domain.Customer
import com.example.domain.Expense
import com.example.domain.Material
import com.example.domain.Payment
import com.example.domain.Rental
import com.example.domain.RentalLineItem
import com.example.domain.ReturnLineItem
import com.example.domain.ReturnRecord
import com.example.domain.StockAdjustment
import com.example.domain.TransactionLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupBundle(
    val settings: BusinessSettings,
    val customers: List<Customer>,
    val materials: List<Material>,
    val rentals: List<Rental>,
    val returns: List<ReturnRecord>,
    val payments: List<Payment>,
    val stockAdjustments: List<StockAdjustment>,
    val expenses: List<Expense>,
    val transactions: List<TransactionLog>
)

object BackupManager {

    fun serializeToJson(bundle: BackupBundle): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))

        root.put("settings", JSONObject().apply {
            put("businessName", bundle.settings.businessName)
            put("ownerName", bundle.settings.ownerName)
            put("phone", bundle.settings.phone)
            put("address", bundle.settings.address)
            put("gstNumber", bundle.settings.gstNumber)
            put("defaultTerms", bundle.settings.defaultTerms)
            put("lowStockThreshold", bundle.settings.lowStockThreshold)
            put("language", bundle.settings.language)
            put("billCounter", bundle.settings.billCounter)
            put("receiptCounter", bundle.settings.receiptCounter)
        })

        root.put("customers", JSONArray().apply {
            bundle.customers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("mobile", c.mobile)
                    put("address", c.address)
                    put("notes", c.notes)
                })
            }
        })

        root.put("materials", JSONArray().apply {
            bundle.materials.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("category", m.category)
                    put("unit", m.unit)
                    put("dailyRate", m.dailyRate)
                    put("totalQty", m.totalQty)
                    put("availableQty", m.availableQty)
                    put("rentedQty", m.rentedQty)
                    put("damagedQty", m.damagedQty)
                    put("missingQty", m.missingQty)
                    put("lowStockAlert", m.lowStockAlert)
                    put("description", m.description)
                })
            }
        })

        root.put("rentals", JSONArray().apply {
            bundle.rentals.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("billNumber", r.billNumber)
                    put("customerId", r.customerId)
                    put("customerName", r.customerName)
                    put("customerMobile", r.customerMobile)
                    put("startDateIso", r.startDateIso)
                    put("status", r.status)
                    put("otherCharges", r.otherCharges)
                    put("otherChargesNote", r.otherChargesNote)
                    put("settledReturnRent", r.settledReturnRent)
                    put("totalDamageCharges", r.totalDamageCharges)
                    put("totalPaid", r.totalPaid)
                    put("lastReturnDateIso", r.lastReturnDateIso)
                    put("notes", r.notes)
                    put("items", JSONArray().apply {
                        r.items.forEach { it ->
                            put(JSONObject().apply {
                                put("materialId", it.materialId)
                                put("materialName", it.materialName)
                                put("unit", it.unit)
                                put("dailyRate", it.dailyRate)
                                put("rentedQty", it.rentedQty)
                                put("returnedQty", it.returnedQty)
                                put("damagedReturnedQty", it.damagedReturnedQty)
                                put("missingReturnedQty", it.missingReturnedQty)
                            })
                        }
                    })
                })
            }
        })

        root.put("returns", JSONArray().apply {
            bundle.returns.forEach { ret ->
                put(JSONObject().apply {
                    put("id", ret.id)
                    put("rentalId", ret.rentalId)
                    put("billNumber", ret.billNumber)
                    put("customerId", ret.customerId)
                    put("customerName", ret.customerName)
                    put("returnDateIso", ret.returnDateIso)
                    put("daysCharged", ret.daysCharged)
                    put("returnedRentAmount", ret.returnedRentAmount)
                    put("damageCharges", ret.damageCharges)
                    put("notes", ret.notes)
                    put("items", JSONArray().apply {
                        ret.items.forEach { it ->
                            put(JSONObject().apply {
                                put("materialId", it.materialId)
                                put("materialName", it.materialName)
                                put("dailyRate", it.dailyRate)
                                put("returnedGoodQty", it.returnedGoodQty)
                                put("damagedQty", it.damagedQty)
                                put("missingQty", it.missingQty)
                                put("lineRent", it.lineRent)
                            })
                        }
                    })
                })
            }
        })

        root.put("payments", JSONArray().apply {
            bundle.payments.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("rentalId", p.rentalId)
                    put("billNumber", p.billNumber)
                    put("customerId", p.customerId)
                    put("customerName", p.customerName)
                    put("receiptNumber", p.receiptNumber)
                    put("amount", p.amount)
                    put("method", p.method)
                    put("referenceNo", p.referenceNo)
                    put("paymentDateIso", p.paymentDateIso)
                    put("idempotencyKey", p.idempotencyKey)
                    put("notes", p.notes)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            bundle.expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("category", e.category)
                    put("amount", e.amount)
                    put("expenseDateIso", e.expenseDateIso)
                    put("notes", e.notes)
                })
            }
        })

        root.put("stockAdjustments", JSONArray().apply {
            bundle.stockAdjustments.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("materialId", a.materialId)
                    put("materialName", a.materialName)
                    put("adjustmentType", a.adjustmentType)
                    put("quantity", a.quantity)
                    put("previousAvailable", a.previousAvailable)
                    put("newAvailable", a.newAvailable)
                    put("reason", a.reason)
                    put("referenceBillNumber", a.referenceBillNumber)
                    put("dateIso", a.dateIso)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            bundle.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type)
                    put("title", t.title)
                    put("details", t.details)
                    put("customerName", t.customerName)
                    put("billNumber", t.billNumber)
                    put("amount", t.amount)
                    put("dateIso", t.dateIso)
                })
            }
        })

        return root.toString(2)
    }

    fun parseFromJson(json: String): BackupBundle {
        val root = JSONObject(json)
        val sObj = root.optJSONObject("settings") ?: JSONObject()
        val settings = BusinessSettings(
            businessName = sObj.optString("businessName", "GM ENTERPRISES"),
            ownerName = sObj.optString("ownerName", ""),
            phone = sObj.optString("phone", ""),
            address = sObj.optString("address", ""),
            gstNumber = sObj.optString("gstNumber", ""),
            defaultTerms = sObj.optString("defaultTerms", ""),
            lowStockThreshold = sObj.optLong("lowStockThreshold", 10L),
            language = sObj.optString("language", "ENGLISH"),
            billCounter = sObj.optLong("billCounter", 0L),
            receiptCounter = sObj.optLong("receiptCounter", 0L)
        )

        val customers = buildList {
            val arr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Customer(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        mobile = o.optString("mobile"),
                        address = o.optString("address"),
                        notes = o.optString("notes")
                    )
                )
            }
        }

        val materials = buildList {
            val arr = root.optJSONArray("materials") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Material(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        category = o.optString("category"),
                        unit = o.optString("unit", "Pcs"),
                        dailyRate = o.optDouble("dailyRate", 0.0),
                        totalQty = o.optLong("totalQty", 0L),
                        availableQty = o.optLong("availableQty", 0L),
                        rentedQty = o.optLong("rentedQty", 0L),
                        damagedQty = o.optLong("damagedQty", 0L),
                        missingQty = o.optLong("missingQty", 0L),
                        lowStockAlert = o.optLong("lowStockAlert", 10L),
                        description = o.optString("description")
                    )
                )
            }
        }

        val rentals = buildList {
            val arr = root.optJSONArray("rentals") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val itemsArr = o.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (j in 0 until itemsArr.length()) {
                        val io = itemsArr.getJSONObject(j)
                        add(
                            RentalLineItem(
                                materialId = io.optString("materialId"),
                                materialName = io.optString("materialName"),
                                unit = io.optString("unit", "Pcs"),
                                dailyRate = io.optDouble("dailyRate", 0.0),
                                rentedQty = io.optLong("rentedQty", 0L),
                                returnedQty = io.optLong("returnedQty", 0L),
                                damagedReturnedQty = io.optLong("damagedReturnedQty", 0L),
                                missingReturnedQty = io.optLong("missingReturnedQty", 0L)
                            )
                        )
                    }
                }
                add(
                    Rental(
                        id = o.optString("id"),
                        billNumber = o.optString("billNumber"),
                        customerId = o.optString("customerId"),
                        customerName = o.optString("customerName"),
                        customerMobile = o.optString("customerMobile"),
                        startDateIso = o.optString("startDateIso"),
                        status = o.optString("status", "ACTIVE"),
                        items = items,
                        otherCharges = o.optDouble("otherCharges", 0.0),
                        otherChargesNote = o.optString("otherChargesNote"),
                        settledReturnRent = o.optDouble("settledReturnRent", 0.0),
                        totalDamageCharges = o.optDouble("totalDamageCharges", 0.0),
                        totalPaid = o.optDouble("totalPaid", 0.0),
                        lastReturnDateIso = o.optString("lastReturnDateIso"),
                        notes = o.optString("notes")
                    )
                )
            }
        }

        val returns = buildList {
            val arr = root.optJSONArray("returns") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val itemsArr = o.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (j in 0 until itemsArr.length()) {
                        val io = itemsArr.getJSONObject(j)
                        add(
                            ReturnLineItem(
                                materialId = io.optString("materialId"),
                                materialName = io.optString("materialName"),
                                dailyRate = io.optDouble("dailyRate", 0.0),
                                returnedGoodQty = io.optLong("returnedGoodQty", 0L),
                                damagedQty = io.optLong("damagedQty", 0L),
                                missingQty = io.optLong("missingQty", 0L),
                                lineRent = io.optDouble("lineRent", 0.0)
                            )
                        )
                    }
                }
                add(
                    ReturnRecord(
                        id = o.optString("id"),
                        rentalId = o.optString("rentalId"),
                        billNumber = o.optString("billNumber"),
                        customerId = o.optString("customerId"),
                        customerName = o.optString("customerName"),
                        returnDateIso = o.optString("returnDateIso"),
                        daysCharged = o.optLong("daysCharged", 1L),
                        returnedRentAmount = o.optDouble("returnedRentAmount", 0.0),
                        damageCharges = o.optDouble("damageCharges", 0.0),
                        items = items,
                        notes = o.optString("notes")
                    )
                )
            }
        }

        val payments = buildList {
            val arr = root.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Payment(
                        id = o.optString("id"),
                        rentalId = o.optString("rentalId"),
                        billNumber = o.optString("billNumber"),
                        customerId = o.optString("customerId"),
                        customerName = o.optString("customerName"),
                        receiptNumber = o.optString("receiptNumber"),
                        amount = o.optDouble("amount", 0.0),
                        method = o.optString("method", "CASH"),
                        referenceNo = o.optString("referenceNo"),
                        paymentDateIso = o.optString("paymentDateIso"),
                        idempotencyKey = o.optString("idempotencyKey"),
                        notes = o.optString("notes")
                    )
                )
            }
        }

        val expenses = buildList {
            val arr = root.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    Expense(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        category = o.optString("category"),
                        amount = o.optDouble("amount", 0.0),
                        expenseDateIso = o.optString("expenseDateIso"),
                        notes = o.optString("notes")
                    )
                )
            }
        }

        val stockAdjustments = buildList {
            val arr = root.optJSONArray("stockAdjustments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    StockAdjustment(
                        id = o.optString("id"),
                        materialId = o.optString("materialId"),
                        materialName = o.optString("materialName"),
                        adjustmentType = o.optString("adjustmentType", "ADD"),
                        quantity = o.optLong("quantity", 0L),
                        previousAvailable = o.optLong("previousAvailable", 0L),
                        newAvailable = o.optLong("newAvailable", 0L),
                        reason = o.optString("reason"),
                        referenceBillNumber = o.optString("referenceBillNumber"),
                        dateIso = o.optString("dateIso")
                    )
                )
            }
        }

        val transactions = buildList {
            val arr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TransactionLog(
                        id = o.optString("id"),
                        type = o.optString("type", "RENTAL_CREATED"),
                        title = o.optString("title"),
                        details = o.optString("details"),
                        customerName = o.optString("customerName"),
                        billNumber = o.optString("billNumber"),
                        amount = o.optDouble("amount", 0.0),
                        dateIso = o.optString("dateIso")
                    )
                )
            }
        }

        return BackupBundle(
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

    fun saveAutoLocalBackup(context: Context, json: String): String {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "auto_backup_latest.json")
        file.writeText(json, Charsets.UTF_8)
        val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        return stamp
    }

    fun readAutoLocalBackup(context: Context): String? {
        val file = File(context.filesDir, "backups/auto_backup_latest.json")
        return if (file.exists()) file.readText(Charsets.UTF_8) else null
    }
}
