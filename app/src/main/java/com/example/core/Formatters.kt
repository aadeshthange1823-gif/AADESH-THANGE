package com.example.core

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val inrLocale = Locale("en", "IN")

    fun formatInr(amount: Double?): String {
        if (amount == null || amount <= 0.0) return "—"
        val formatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
            maximumFractionDigits = 0
        }
        return formatter.format(amount.roundToLong())
    }

    fun formatInrOrZero(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(inrLocale).apply {
            maximumFractionDigits = 0
        }
        return formatter.format(amount.roundToLong())
    }

    fun formatNumber(value: Long?): String {
        if (value == null) return "—"
        return NumberFormat.getNumberInstance(inrLocale).format(value)
    }

    /**
     * Formula: Potential Finance Amount = Estimated Vehicle Valuation × 50 / 100
     */
    fun calculatePotentialFinance50(estimatedMarketValue: Double): Double {
        return (estimatedMarketValue * 50.0) / 100.0
    }

    fun currentValuationDate(): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date())
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(date)
    }

    fun generateReferenceCode(): String {
        val suffix = (100000..999999).random()
        val year = SimpleDateFormat("yy", Locale.ENGLISH).format(Date())
        return "SEG-$year-$suffix"
    }
}
