package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.db.BillEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.MedicineEntity
import com.example.data.db.StoreEntity
import com.example.data.db.UdhaarCustomerEntity
import com.example.data.db.WholesalerDueEntity
import com.example.util.Formatters
import com.example.util.SafeMath
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportImportManager {

    private fun exportDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    private fun uriForFile(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportJsonBackup(context: Context, jsonContent: String): Result<Uri> = runCatching {
        val file = File(exportDir(context), "SabirMedicate_Backup_${stamp()}.json")
        file.writeText(jsonContent, Charsets.UTF_8)
        uriForFile(context, file)
    }

    fun exportExcelCsv(
        context: Context,
        stores: List<StoreEntity>,
        medicines: List<MedicineEntity>,
        bills: List<BillEntity>,
        customers: List<UdhaarCustomerEntity>,
        expenses: List<ExpenseEntity>,
        wholesalerDues: List<WholesalerDueEntity>
    ): Result<Uri> = runCatching {
        val storeMap = stores.associateBy { it.id }
        val file = File(exportDir(context), "SabirMedicate_ExcelReport_${stamp()}.csv")
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens ₹ and Unicode cleanly
        sb.append('\uFEFF')
        sb.appendLine("SABIR MEDICATE (CHALLYAN) - MULTI-STORE PHARMACY REPORT")
        sb.appendLine("Proprietor: Fayaz Ahmad Mir,Generated: ${Formatters.dateTimeShort(System.currentTimeMillis())}")
        sb.appendLine()

        sb.appendLine("=== STORES ===")
        sb.appendLine("Store Name,Address,Manager,Phone,Drug License,GSTIN")
        stores.forEach { s ->
            sb.appendLine(csvRow(s.name, s.address, s.managerName, s.phone, s.drugLicenseNo, s.gstin))
        }
        sb.appendLine()

        sb.appendLine("=== INVENTORY & EXPIRY ===")
        sb.appendLine("Branch,Medicine,Salt,Batch,Expiry,Strips,Purchase Rate,MRP,Margin %")
        medicines.forEach { m ->
            val margin = SafeMath.profitMarginPercent(m.purchaseRate, m.mrp)
            sb.appendLine(
                csvRow(
                    storeMap[m.storeId]?.name ?: "Branch #${m.storeId}",
                    m.name,
                    m.saltComposition,
                    m.batchNo,
                    Formatters.dateShort(m.expiryDateMillis),
                    m.quantityStrips.toString(),
                    m.purchaseRate.toString(),
                    m.mrp.toString(),
                    "$margin%"
                )
            )
        }
        sb.appendLine()

        sb.appendLine("=== BILLS & SALES ===")
        sb.appendLine("Bill No,Date,Branch,Customer,Payment Mode,Subtotal,Discount,GST,Grand Total,Est Profit")
        bills.forEach { b ->
            sb.appendLine(
                csvRow(
                    b.billNumber,
                    Formatters.dateTimeShort(b.createdAt),
                    b.storeName,
                    b.customerName,
                    b.paymentMode,
                    b.subtotal.toString(),
                    b.discountAmount.toString(),
                    b.gstAmount.toString(),
                    b.grandTotal.toString(),
                    b.totalProfit.toString()
                )
            )
        }
        sb.appendLine()

        sb.appendLine("=== UDHAAR KHATA LEDGER ===")
        sb.appendLine("Branch,Customer,Phone,Pending Balance,Last Activity")
        customers.forEach { c ->
            sb.appendLine(
                csvRow(
                    storeMap[c.storeId]?.name ?: "Branch #${c.storeId}",
                    c.name,
                    c.phone,
                    c.pendingBalance.toString(),
                    Formatters.dateShort(c.lastActivityAt)
                )
            )
        }
        sb.appendLine()

        sb.appendLine("=== STORE EXPENSES ===")
        sb.appendLine("Branch,Title,Category,Amount,Date")
        expenses.forEach { e ->
            sb.appendLine(
                csvRow(
                    storeMap[e.storeId]?.name ?: "Branch #${e.storeId}",
                    e.title,
                    e.category,
                    e.amount.toString(),
                    Formatters.dateShort(e.createdAt)
                )
            )
        }
        sb.appendLine()

        sb.appendLine("=== WHOLESALER DUES ===")
        sb.appendLine("Branch,Wholesaler,Invoice No,Total,Paid,Pending,Due Date")
        wholesalerDues.forEach { w ->
            sb.appendLine(
                csvRow(
                    storeMap[w.storeId]?.name ?: "Branch #${w.storeId}",
                    w.wholesalerName,
                    w.invoiceNo,
                    w.totalAmount.toString(),
                    w.paidAmount.toString(),
                    w.pendingAmount.toString(),
                    Formatters.dateShort(w.dueDateMillis)
                )
            )
        }

        file.writeText(sb.toString(), Charsets.UTF_8)
        uriForFile(context, file)
    }

    fun exportPdfReport(
        context: Context,
        storeTitle: String,
        todaySales: Double,
        cashSales: Double,
        upiSales: Double,
        udhaarSales: Double,
        todayExpenses: Double,
        netProfit: Double,
        totalPendingUdhaar: Double,
        totalWholesalerPending: Double,
        alertMedicines: List<MedicineEntity>,
        topCustomers: List<UdhaarCustomerEntity>
    ): Result<Uri> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#047857") }
        canvas.drawRect(0f, 0f, 595f, 96f, headerBg)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#047857")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
            isAntiAlias = true
        }
        val alertPaint = Paint().apply {
            color = Color.parseColor("#DC2626")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        canvas.drawText("SABIR MEDICATE — BUSINESS REPORT", 32f, 42f, titlePaint)
        canvas.drawText("Headquarters: Challyan  |  Proprietor: Fayaz Ahmad Mir", 32f, 62f, subPaint)
        canvas.drawText("Scope: $storeTitle  |  Generated: ${Formatters.dateTimeShort(System.currentTimeMillis())}", 32f, 80f, subPaint)

        var y = 128f
        canvas.drawText("1. Today's Sales, Expenses & Profit Summary", 32f, y, sectionPaint)
        y += 22f
        canvas.drawText("Today's Total Sales: ${Formatters.rupee(todaySales)}", 36f, y, bodyPaint)
        canvas.drawText("Estimated Net Profit: ${Formatters.rupee(netProfit)}", 310f, y, bodyPaint)
        y += 18f
        canvas.drawText("Cash Sales: ${Formatters.rupee(cashSales)}   |   UPI/Online: ${Formatters.rupee(upiSales)}   |   Udhaar: ${Formatters.rupee(udhaarSales)}", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("Today's Expenses: ${Formatters.rupee(todayExpenses)}   |   Wholesaler Pending: ${Formatters.rupee(totalWholesalerPending)}", 36f, y, bodyPaint)
        y += 18f
        canvas.drawText("Total Udhaar Receivables: ${Formatters.rupee(totalPendingUdhaar)}", 36f, y, bodyPaint)

        y += 16f
        canvas.drawLine(32f, y, 563f, y, dividerPaint)
        y += 26f

        canvas.drawText("2. Expiry & Low-Stock Radar (${alertMedicines.size} items flagged)", 32f, y, sectionPaint)
        y += 20f
        if (alertMedicines.isEmpty()) {
            canvas.drawText("All tracked stock is healthy with no urgent expiry or reorder alerts.", 36f, y, bodyPaint)
            y += 18f
        } else {
            alertMedicines.take(14).forEach { med ->
                val days = Formatters.daysUntil(med.expiryDateMillis)
                val status = when {
                    days < 0 -> "EXPIRED"
                    days <= 30 -> "Exp in ${days}d"
                    days <= 60 -> "Exp in ${days}d"
                    else -> "Low Stock"
                }
                canvas.drawText("${med.name} (Batch ${med.batchNo}) — ${med.quantityStrips} strips", 36f, y, bodyPaint)
                canvas.drawText(status, 455f, y, alertPaint)
                y += 16f
            }
        }

        y += 14f
        canvas.drawLine(32f, y, 563f, y, dividerPaint)
        y += 26f

        canvas.drawText("3. Pending Udhaar Khata Balances", 32f, y, sectionPaint)
        y += 20f
        if (topCustomers.isEmpty()) {
            canvas.drawText("No pending customer credit balances recorded.", 36f, y, bodyPaint)
        } else {
            topCustomers.take(12).forEach { c ->
                if (y < 790f) {
                    canvas.drawText("${c.name} (${c.phone.ifBlank { "No phone" }})", 36f, y, bodyPaint)
                    canvas.drawText(Formatters.rupee(c.pendingBalance), 455f, y, alertPaint)
                    y += 16f
                }
            }
        }

        val footerPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawText("Sabir Medicate (Challyan) • Offline-First Pharmacy Management System • Zero-Firebase Edition", 32f, 820f, footerPaint)

        doc.finishPage(page)
        val file = File(exportDir(context), "SabirMedicate_Report_${stamp()}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        uriForFile(context, file)
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun shareViaWhatsApp(context: Context, message: String, phone: String = "") {
        val cleanedPhone = Formatters.cleanPhoneForWhatsApp(phone)
        try {
            if (cleanedPhone.length >= 10) {
                val encoded = URLEncoder.encode(message, "UTF-8")
                val url = "https://wa.me/$cleanedPhone?text=$encoded"
                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(waIntent)
                return
            }
        } catch (_: Exception) {
            // Fall through to share chooser
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(
                Intent.createChooser(fallback, "Share Receipt / Reminder").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openSupportEmail(context: Context, email: String, subject: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(email)}?subject=${Uri.encode(subject)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun copyPickedPhotoToInternal(context: Context, sourceUri: Uri, targetName: String): String? {
        return runCatching {
            val dir = File(context.filesDir, "profiles").apply { mkdirs() }
            val dest = File(dir, targetName)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            dest.absolutePath
        }.getOrNull()
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: throw IllegalStateException("Could not read selected file.")
    }

    private fun csvRow(vararg cells: String): String {
        return cells.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            "\"$escaped\""
        }
    }
}
