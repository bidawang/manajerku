package com.example.manajerku.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyFormatter {
    private val localeId = Locale.forLanguageTag("id-ID")

    fun formatRupiah(amount: Double): String {
        val symbols = DecimalFormatSymbols(localeId).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val formatter = DecimalFormat("#,##0", symbols)
        return formatter.format(amount)
    }

    fun formatRupiah(amount: Long): String {
        return formatRupiah(amount.toDouble())
    }

    fun formatShortRupiah(amount: Double): String {
        return when {
            amount >= 1_000_000_000 -> String.format(localeId, "%.1f M", amount / 1_000_000_000).replace(".0", "")
            amount >= 1_000_000 -> String.format(localeId, "%.1f jt", amount / 1_000_000).replace(".0", "")
            amount >= 1_000 -> String.format(localeId, "%.0f rb", amount / 1_000)
            else -> formatRupiah(amount)
        }
    }
}
