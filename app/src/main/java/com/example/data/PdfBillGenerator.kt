package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.domain.BusinessSettings
import com.example.domain.Payment
import com.example.domain.Rental
import com.example.domain.RentalCalculator
import com.example.domain.ReturnRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfBillGenerator {

    private val ROYAL_BLUE = Color.rgb(13, 43, 107)
    private val GOLD = Color.rgb(201, 151, 16)
    private val LIGHT_BG = Color.rgb(243, 247, 255)
    private val TEXT_DARK = Color.rgb(15, 23, 42)
    private val TEXT_MUTED = Color.rgb(100, 116, 139)
    private val BORDER = Color.rgb(203, 213, 225)
    private val GREEN = Color.rgb(21, 128, 61)
    private val RED = Color.rgb(185, 28, 28)

    fun generateRentalBillPdf(
        context: Context,
        settings: BusinessSettings,
        rental: Rental,
        returns: List<ReturnRecord>,
        payments: List<Payment>,
        asOfDateIso: String = RentalCalculator.todayIso()
    ): File {
        val summary = RentalCalculator.summarizeRental(rental, asOfDateIso)
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 10f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROYAL_BLUE
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9.5f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8.5f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = BORDER
            strokeWidth = 0.8f
        }

        // Royal Blue Header Banner
        fillPaint.color = ROYAL_BLUE
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, fillPaint)
        fillPaint.color = GOLD
        canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, fillPaint)

        canvas.drawText(settings.businessName.ifBlank { "GM ENTERPRISES" }.uppercase(), 32f, 38f, titlePaint)
        val subLine = buildString {
            append("Construction & Shuttering Material Rental")
            if (settings.phone.isNotBlank()) append("  |  Ph: ${settings.phone}")
        }
        canvas.drawText(subLine, 32f, 56f, subtitlePaint)
        if (settings.address.isNotBlank()) {
            canvas.drawText(settings.address.take(80), 32f, 70f, subtitlePaint)
        }
        if (settings.gstNumber.isNotBlank()) {
            canvas.drawText("GSTIN: ${settings.gstNumber}", 32f, 83f, subtitlePaint)
        }

        // Invoice badge on right
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("RENTAL INVOICE", pageWidth - 32f, 36f, badgePaint)
        badgePaint.textSize = 13f
        badgePaint.color = Color.rgb(247, 228, 173)
        canvas.drawText(rental.billNumber, pageWidth - 32f, 56f, badgePaint)
        badgePaint.textSize = 9f
        badgePaint.color = Color.WHITE
        canvas.drawText("Status: ${rental.status.replace('_', ' ')}", pageWidth - 32f, 74f, badgePaint)

        var y = 118f

        // Customer & Dates box
        fillPaint.color = LIGHT_BG
        val infoRect = RectF(32f, y, pageWidth - 32f, y + 62f)
        canvas.drawRoundRect(infoRect, 6f, 6f, fillPaint)
        canvas.drawRoundRect(infoRect, 6f, 6f, strokePaint)

        canvas.drawText("BILL TO:", 44f, y + 18f, mutedPaint)
        canvas.drawText(rental.customerName, 44f, y + 34f, bodyBoldPaint)
        canvas.drawText("Mobile: ${rental.customerMobile}", 44f, y + 48f, bodyPaint)

        val rightCol = 340f
        canvas.drawText("Delivery / Start Date: ${RentalCalculator.formatDisplayDate(rental.startDateIso)}", rightCol, y + 20f, bodyPaint)
        val endLabel = if (rental.lastReturnDateIso.isNotBlank() && rental.status == "COMPLETED") {
            "Closed Return Date: ${RentalCalculator.formatDisplayDate(rental.lastReturnDateIso)}"
        } else {
            "Bill As Of Date: ${RentalCalculator.formatDisplayDate(asOfDateIso)}"
        }
        canvas.drawText(endLabel, rightCol, y + 35f, bodyPaint)
        canvas.drawText("Days (incl. return day): ${summary.daysRunning} days", rightCol, y + 50f, bodyBoldPaint)

        y += 80f
        canvas.drawText("MATERIAL DETAILS", 32f, y, headingPaint)
        y += 10f

        // Table Header
        fillPaint.color = ROYAL_BLUE
        canvas.drawRect(32f, y, pageWidth - 32f, y + 22f, fillPaint)
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Material", 40f, y + 14f, thPaint)
        canvas.drawText("Rented", 225f, y + 14f, thPaint)
        canvas.drawText("Returned", 275f, y + 14f, thPaint)
        canvas.drawText("Pending", 332f, y + 14f, thPaint)
        canvas.drawText("Rate/Day", 390f, y + 14f, thPaint)
        canvas.drawText("Pending Rent", 468f, y + 14f, thPaint)
        y += 22f

        rental.items.take(18).forEachIndexed { idx, item ->
            fillPaint.color = if (idx % 2 == 0) Color.WHITE else Color.rgb(248, 250, 252)
            canvas.drawRect(32f, y, pageWidth - 32f, y + 20f, fillPaint)
            canvas.drawLine(32f, y + 20f, pageWidth - 32f, y + 20f, strokePaint)

            val pending = item.pendingQty()
            val pendingRent = if (pending > 0) RentalCalculator.calculateLineRent(summary.daysRunning, item.dailyRate, pending) else 0.0
            canvas.drawText(item.materialName.take(28), 40f, y + 13f, bodyPaint)
            canvas.drawText("${item.rentedQty} ${item.unit}", 225f, y + 13f, bodyPaint)
            canvas.drawText("${item.totalAccountedQty()}", 275f, y + 13f, bodyPaint)
            canvas.drawText("$pending", 332f, y + 13f, if (pending > 0) bodyBoldPaint else mutedPaint)
            canvas.drawText(RentalCalculator.formatInr(item.dailyRate), 390f, y + 13f, bodyPaint)
            canvas.drawText(RentalCalculator.formatInr(pendingRent), 468f, y + 13f, bodyPaint)
            y += 20f
        }

        // Return records summary (if any)
        if (returns.isNotEmpty() && y < 600f) {
            y += 16f
            canvas.drawText("PARTIAL / RETURN HISTORY", 32f, y, headingPaint)
            y += 8f
            returns.sortedBy { it.returnDateIso }.take(6).forEach { ret ->
                val itemSummary = ret.items.joinToString(", ") { "${it.materialName} (${it.totalQty()})" }
                val line = "${RentalCalculator.formatDisplayDate(ret.returnDateIso)} • ${ret.daysCharged}d • $itemSummary"
                canvas.drawText(line.take(72), 36f, y + 11f, bodyPaint)
                val amtPaint = Paint(bodyBoldPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(RentalCalculator.formatInr(ret.returnedRentAmount + ret.damageCharges), pageWidth - 36f, y + 11f, amtPaint)
                y += 15f
            }
        }

        // Totals Summary Box
        y = maxOf(y + 18f, 520f)
        val boxLeft = 305f
        val boxRight = pageWidth - 32f
        val boxTop = y
        val rowH = 19f
        fillPaint.color = LIGHT_BG
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxTop + 148f), 6f, 6f, fillPaint)
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxTop + 148f), 6f, 6f, strokePaint)

        fun drawSummaryRow(label: String, value: String, rowY: Float, bold: Boolean = false, colorOverride: Int = TEXT_DARK) {
            val lp = if (bold) Paint(bodyBoldPaint) else Paint(bodyPaint)
            lp.color = colorOverride
            val vp = Paint(lp).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(label, boxLeft + 12f, rowY, lp)
            canvas.drawText(value, boxRight - 12f, rowY, vp)
        }

        var sy = boxTop + 20f
        drawSummaryRow("Settled Returned Rent", RentalCalculator.formatInr(summary.settledReturnRent), sy)
        sy += rowH
        drawSummaryRow("Running Pending Rent", RentalCalculator.formatInr(summary.activePendingRent), sy)
        sy += rowH
        drawSummaryRow("Other Charges", RentalCalculator.formatInr(summary.otherCharges), sy)
        sy += rowH
        drawSummaryRow("Damage Charges", RentalCalculator.formatInr(summary.damageCharges), sy)
        sy += rowH
        canvas.drawLine(boxLeft + 10f, sy - 11f, boxRight - 10f, sy - 11f, strokePaint)
        drawSummaryRow("Grand Total", RentalCalculator.formatInr(summary.grandTotal), sy, bold = true, colorOverride = ROYAL_BLUE)
        sy += rowH
        drawSummaryRow("Total Payments Received", "- ${RentalCalculator.formatInr(summary.totalPaid)}", sy, colorOverride = GREEN)
        sy += rowH + 2f
        drawSummaryRow(
            "Outstanding Balance",
            RentalCalculator.formatInr(summary.outstandingBalance),
            sy,
            bold = true,
            colorOverride = if (summary.outstandingBalance > 0) RED else GREEN
        )

        // Payments list on left beside totals box
        if (payments.isNotEmpty()) {
            canvas.drawText("PAYMENTS", 32f, boxTop + 14f, headingPaint)
            var py = boxTop + 29f
            payments.sortedBy { it.paymentDateIso }.take(6).forEach { pay ->
                canvas.drawText("${pay.receiptNumber} (${pay.method}) • ${RentalCalculator.formatDisplayDate(pay.paymentDateIso)}", 34f, py, mutedPaint)
                canvas.drawText(RentalCalculator.formatInr(pay.amount), 240f, py, bodyBoldPaint)
                py += 16f
            }
        }

        // Terms & Footer
        val footerY = pageHeight - 72f
        canvas.drawLine(32f, footerY - 12f, pageWidth - 32f, footerY - 12f, strokePaint)
        canvas.drawText("Terms & Conditions:", 32f, footerY, bodyBoldPaint)
        settings.defaultTerms.split("\n").take(3).forEachIndexed { idx, line ->
            canvas.drawText(line.take(90), 32f, footerY + 14f + idx * 12f, mutedPaint)
        }
        val signPaint = Paint(bodyBoldPaint).apply { textAlign = Paint.Align.RIGHT; color = ROYAL_BLUE }
        canvas.drawText("For ${settings.businessName.ifBlank { "GM ENTERPRISES" }}", pageWidth - 32f, footerY + 26f, signPaint)

        doc.finishPage(page)

        val billsDir = File(context.cacheDir, "bills").apply { mkdirs() }
        val safeBillNo = rental.billNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(billsDir, "Bill_${safeBillNo}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun sharePdf(context: Context, pdfFile: File, subject: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF Bill"))
    }

    fun shareWhatsAppBillSummary(
        context: Context,
        settings: BusinessSettings,
        rental: Rental,
        asOfDateIso: String = RentalCalculator.todayIso()
    ) {
        val summary = RentalCalculator.summarizeRental(rental, asOfDateIso)
        val itemsText = rental.items.joinToString("\n") {
            "• ${it.materialName}: ${it.rentedQty} ${it.unit} (Ret: ${it.totalAccountedQty()}, Pend: ${it.pendingQty()}) @ ${RentalCalculator.formatInr(it.dailyRate)}/day"
        }
        val msg = buildString {
            append("*${settings.businessName.ifBlank { "GM ENTERPRISES" }}*\n")
            append("Bill No: *${rental.billNumber}*\n")
            append("Customer: ${rental.customerName}\n")
            append("Start Date: ${RentalCalculator.formatDisplayDate(rental.startDateIso)}\n")
            append("Days (incl. return day): ${summary.daysRunning}\n\n")
            append("*Materials:*\n$itemsText\n\n")
            append("Returned Rent: ${RentalCalculator.formatInr(summary.settledReturnRent)}\n")
            append("Running Pending Rent: ${RentalCalculator.formatInr(summary.activePendingRent)}\n")
            if (summary.otherCharges > 0) append("Other Charges: ${RentalCalculator.formatInr(summary.otherCharges)}\n")
            if (summary.damageCharges > 0) append("Damage Charges: ${RentalCalculator.formatInr(summary.damageCharges)}\n")
            append("*Grand Total: ${RentalCalculator.formatInr(summary.grandTotal)}*\n")
            append("Paid: ${RentalCalculator.formatInr(summary.totalPaid)}\n")
            append("*Balance Due: ${RentalCalculator.formatInr(summary.outstandingBalance)}*\n\n")
            append("Thank you!")
        }

        val cleanPhone = rental.customerMobile.filter { it.isDigit() }
        val waPhone = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
        val intent = if (waPhone.length >= 10) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waPhone?text=${Uri.encode(msg)}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Bill"))
        }
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
