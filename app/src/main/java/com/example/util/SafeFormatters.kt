package com.example.util

import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

object SafeMath {
    fun parseDouble(input: String, default: Double = 0.0, min: Double = 0.0, maxVal: Double = 10_000_000.0): Double {
        val cleaned = input.trim().replace(",", "")
        val parsed = cleaned.toDoubleOrNull() ?: return default
        if (parsed.isNaN() || parsed.isInfinite()) return default
        return parsed.coerceIn(min, maxVal)
    }

    fun parseInt(input: String, default: Int = 0, min: Int = 0, maxVal: Int = 1_000_000): Int {
        val cleaned = input.trim().replace(",", "")
        val parsed = cleaned.toIntOrNull() ?: return default
        return parsed.coerceIn(min, maxVal)
    }

    fun safeDouble(value: Double): Double =
        if (value.isNaN() || value.isInfinite()) 0.0 else value

    fun round2(value: Double): Double {
        val v = safeDouble(value)
        return (v * 100.0).roundToLong() / 100.0
    }

    fun profitMarginPercent(purchaseRate: Double, mrp: Double): Double {
        val pr = safeDouble(purchaseRate)
        val sell = safeDouble(mrp)
        if (pr <= 0.0) return 0.0
        return round2(((sell - pr) / pr) * 100.0)
    }
}

object Formatters {
    private val inrFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }

    fun rupee(amount: Double): String = inrFormat.format(SafeMath.round2(amount))

    fun dateShort(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun dateTimeShort(millis: Long): String {
        if (millis <= 0L) return "Never"
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun monthYear(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun parseMonthYearOrDate(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf("MM/yyyy", "MM-yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "MMM yyyy")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.getDefault()).apply { isLenient = false }
                val date = sdf.parse(trimmed)
                if (date != null) {
                    val cal = Calendar.getInstance().apply { time = date }
                    if (pattern == "MM/yyyy" || pattern == "MM-yyyy" || pattern == "MMM yyyy") {
                        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    }
                    return cal.timeInMillis
                }
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = targetMillis - nowMillis
        return (diff / (1000L * 60L * 60L * 24L)).toInt()
    }

    fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun cleanPhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length > 10 -> digits
            else -> digits
        }
    }

    fun buildWhatsAppReceipt(
        storeName: String,
        storeAddress: String,
        drugLicense: String,
        gstin: String,
        billNumber: String,
        customerName: String,
        paymentMode: String,
        itemsSummary: List<Triple<String, Int, Double>>,
        subtotal: Double,
        discountAmount: Double,
        gstAmount: Double,
        grandTotal: Double,
        createdAt: Long
    ): String {
        val sb = StringBuilder()
        sb.appendLine("*$storeName*")
        if (storeAddress.isNotBlank()) sb.appendLine(storeAddress)
        if (drugLicense.isNotBlank()) sb.appendLine("DL No: $drugLicense")
        if (gstin.isNotBlank()) sb.appendLine("GSTIN: $gstin")
        sb.appendLine("--------------------------------")
        sb.appendLine("Bill No: $billNumber")
        sb.appendLine("Date: ${dateTimeShort(createdAt)}")
        if (customerName.isNotBlank()) sb.appendLine("Patient/Customer: $customerName")
        sb.appendLine("Payment Mode: $paymentMode")
        sb.appendLine("--------------------------------")
        itemsSummary.forEach { (name, qty, lineTotal) ->
            sb.appendLine("• $name x $qty = ${rupee(lineTotal)}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Subtotal: ${rupee(subtotal)}")
        if (discountAmount > 0.0) sb.appendLine("Discount: -${rupee(discountAmount)}")
        if (gstAmount > 0.0) sb.appendLine("GST: +${rupee(gstAmount)}")
        sb.appendLine("*Grand Total: ${rupee(grandTotal)}*")
        sb.appendLine("--------------------------------")
        sb.appendLine("Thank you for trusting Sabir Medicate (Challyan).")
        sb.appendLine("Proprietor: Fayaz Ahmad Mir — Wishing you good health!")
        return sb.toString()
    }

    fun buildUdhaarReminder(
        storeName: String,
        customerName: String,
        pendingAmount: Double
    ): String {
        val safeAmt = max(0.0, pendingAmount)
        return buildString {
            appendLine("Assalamu Alaikum / Greetings $customerName ji,")
            appendLine()
            appendLine("This is a polite payment reminder from *$storeName* (Challyan).")
            appendLine("Your current Udhaar (credit) balance is *${rupee(safeAmt)}*.")
            appendLine()
            appendLine("Kindly clear the balance at your convenience via Cash or UPI.")
            appendLine("Thank you for your continued trust!")
            appendLine("— Fayaz Ahmad Mir, Proprietor, Sabir Medicate")
        }
    }
}
