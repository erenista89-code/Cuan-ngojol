package com.example.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val idLocale = Locale.Builder().setLanguage("in").setRegion("ID").build()

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(idLocale).apply {
        maximumFractionDigits = 0
    }
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", idLocale)
    return sdf.format(Date(millis))
}

fun formatGroupDateHeader(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val targetDay = startOfDayMillis(millis)
    val today = startOfDayMillis(nowMillis)
    val yesterday = today - 86_400_000L
    val dateText = SimpleDateFormat("EEEE, dd MMM yyyy", idLocale).format(Date(millis))
    return when (targetDay) {
        today -> "Hari Ini • $dateText"
        yesterday -> "Kemarin • $dateText"
        else -> dateText
    }
}

fun formatTime(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", idLocale)
    return sdf.format(Date(millis))
}

fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun startOfWeekMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -6)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun startOfMonthMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
