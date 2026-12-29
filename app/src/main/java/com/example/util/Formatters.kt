package com.example.util

import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val indoLocale = Locale("in", "ID")

object Formatters {
    private val currencyFormat: NumberFormat
        get() = NumberFormat.getNumberInstance(indoLocale).apply {
            maximumFractionDigits = 0
        }

    fun rupiah(amount: Long): String {
        val prefix = if (amount < 0) "-Rp " else "Rp "
        return prefix + currencyFormat.format(kotlin.math.abs(amount))
    }

    fun rupiahCompact(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000_000L -> "${sign}Rp ${String.format(indoLocale, "%.1f", abs / 1_000_000_000.0)}M"
            abs >= 1_000_000L -> "${sign}Rp ${String.format(indoLocale, "%.1f", abs / 1_000_000.0)}jt"
            abs >= 1_000L -> "${sign}Rp ${abs / 1_000L}rb"
            else -> "${sign}Rp $abs"
        }
    }

    fun dateTime(timestamp: Long): String {
        return SimpleDateFormat("dd MMM yyyy, HH:mm", indoLocale).format(Date(timestamp))
    }

    fun dateOnly(timestamp: Long): String {
        return SimpleDateFormat("dd MMM yyyy", indoLocale).format(Date(timestamp))
    }

    fun dayShort(timestamp: Long): String {
        return SimpleDateFormat("dd/MM", indoLocale).format(Date(timestamp))
    }

    fun invoiceDatePrefix(timestamp: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyMMdd", indoLocale).format(Date(timestamp))
    }

    fun startOfDay(timestamp: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("wulelestock_salt_$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
