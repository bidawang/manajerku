package com.example.manajerku.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateFormatter {
    private val localeId = Locale.forLanguageTag("id-ID")

    fun formatToIndonesianDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", localeId)
        return sdf.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("d MMM yyyy", localeId)
        return sdf.format(Date(timestamp))
    }

    fun formatOptionalShortDate(timestamp: Long?, defaultText: String = "Tanpa Tenggat"): String {
        return timestamp?.let { formatShortDate(it) } ?: defaultText
    }

    fun formatTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", localeId)
        return sdf.format(Date(timestamp))
    }

    fun formatCurrentMonthYear(): String {
        val sdf = SimpleDateFormat("MMMM yyyy", localeId)
        return sdf.format(Date())
    }
}
