package com.example.util

import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    private val inrLocale = Locale("en", "IN")

    fun formatInr(amount: Double, showDecimalsIfWhole: Boolean = false): String {
        val rounded = Math.round(amount * 100.0) / 100.0
        val isWhole = abs(rounded - rounded.toLong().toDouble()) < 0.005
        val formatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
            maximumFractionDigits = if (isWhole && !showDecimalsIfWhole) 0 else 2
            minimumFractionDigits = if (isWhole && !showDecimalsIfWhole) 0 else 2
        }
        return formatter.format(rounded)
    }

    fun formatQty(qty: Double): String {
        val rounded = Math.round(qty * 100.0) / 100.0
        return if (abs(rounded - rounded.toLong().toDouble()) < 0.005) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateShort(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun monthKeyFor(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(millis))
    }

    fun yearKeyFor(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun monthDisplayLabel(monthKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun recentMonthKeys(count: Int = 12): List<String> {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return (0 until count).map { offset ->
            val copy = cal.clone() as Calendar
            copy.add(Calendar.MONTH, -offset)
            sdf.format(copy.time)
        }
    }

    fun recentYearKeys(): List<String> {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        return listOf(year.toString(), (year - 1).toString(), (year - 2).toString())
    }

    fun normalizeIndianMobile(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    fun isValidIndianMobile(mobile: String): Boolean =
        mobile.length == 10 && mobile.all { it.isDigit() }

    fun hashPin(uid: String, pin: String): String {
        val input = "adinathi_katisour:${uid.trim()}:${pin.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
