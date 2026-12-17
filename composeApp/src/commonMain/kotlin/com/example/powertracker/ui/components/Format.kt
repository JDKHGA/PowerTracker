package com.example.powertracker.ui.components

import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

private val monthNames = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

/** Formats with a fixed number of decimals and thousands separators: 1234.5 -> "1,234.50". */
fun formatNumber(value: Double, decimals: Int): String {
    val scale = 10.0.pow(decimals).toLong()
    val scaled = (abs(value) * scale).roundToLong()
    val whole = (scaled / scale).toString().reversed().chunked(3).joinToString(",").reversed()
    val sign = if (value < 0 && scaled != 0L) "-" else ""
    if (decimals == 0) return sign + whole
    return "$sign$whole.${(scaled % scale).toString().padStart(decimals, '0')}"
}

fun formatKwh(value: Double): String = "${formatNumber(value, 2)} kWh"

fun formatGhs(value: Double): String = "GHS ${formatNumber(value, 2)}"

/** 14 Dec */
fun formatDay(date: LocalDate): String = "${date.dayOfMonth} ${monthNames[date.monthNumber - 1].take(3)}"

/** 14 Dec 2026 */
fun formatDate(date: LocalDate): String = "${formatDay(date)} ${date.year}"

/** December 2026 */
fun formatMonth(date: LocalDate): String = "${monthNames[date.monthNumber - 1]} ${date.year}"

/** Reads the date from an ISO date or timestamp, or null if it isn't one. */
fun parseIsoDate(value: String?): LocalDate? =
    value?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** Groups an all-digit token in fours, the way it is printed on a receipt. */
fun formatTokenCode(code: String): String {
    val digits = code.filterNot { it == ' ' || it == '-' }
    return if (digits.length > 4 && digits.all(Char::isDigit)) {
        digits.chunked(4).joinToString(" ")
    } else {
        code
    }
}
