package com.iustinmoraru.prtracker.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import com.iustinmoraru.prtracker.R
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Number formatting with Romanian conventions (decimal comma). */
object Format {
    private val romanian: Locale = Locale.forLanguageTag("ro-RO")

    /** 60.0 → "60", 62.5 → "62,5". */
    fun weight(kg: Double): String =
        if (kg % 1.0 == 0.0) kg.toLong().toString() else String.format(romanian, "%.1f", kg)

    /** Up to two decimals, without trailing zeros: 30.0 → "30", 12.5 → "12,5", 12.25 → "12,25". */
    fun decimal(value: Double): String =
        java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')

    /** Training time: "45 min", "4h", "5h 30m" (short enough for a small card). */
    fun duration(minutes: Int): String {
        if (minutes < 60) return "$minutes min"
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "${hours}h" else "${hours}h ${rest}m"
    }

    /** Stopwatch time: "1:02:03" for an hour or more, otherwise "02:03". */
    fun elapsed(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
    }
}

/** "MIE" for a Wednesday. */
@Composable
fun dayShort(date: LocalDate): String = stringArrayResource(R.array.days_short)[date.dayOfWeek.value - 1]

/** "25 noiembrie 2026". */
@Composable
fun dateLong(date: LocalDate): String =
    "${date.dayOfMonth} ${stringArrayResource(R.array.months_full)[date.monthValue - 1]} ${date.year}"

/** "25 noi". */
@Composable
fun dateShort(date: LocalDate): String =
    "${date.dayOfMonth} ${stringArrayResource(R.array.months_short)[date.monthValue - 1]}"

/** "Decembrie 2026". */
@Composable
fun monthTitle(month: YearMonth): String =
    stringArrayResource(R.array.months_full)[month.monthValue - 1].replaceFirstChar { it.uppercase() } + " ${month.year}"

/** "23–29 NOI" for the week starting at [monday]. */
@Composable
fun weekRange(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    val months = stringArrayResource(R.array.months_short)
    return if (monday.month == sunday.month) {
        "${monday.dayOfMonth}–${sunday.dayOfMonth} ${months[sunday.monthValue - 1]}"
    } else {
        "${monday.dayOfMonth} ${months[monday.monthValue - 1]} – ${sunday.dayOfMonth} ${months[sunday.monthValue - 1]}"
    }.uppercase()
}
