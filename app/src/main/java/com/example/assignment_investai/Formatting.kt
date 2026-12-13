package com.example.assignment_investai

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DayPart { MORNING, AFTERNOON, EVENING }

// Which greeting suits an hour of the day (0 to 23).
fun dayPart(hour: Int): DayPart = when (hour) {
    in 5..11 -> DayPart.MORNING
    in 12..16 -> DayPart.AFTERNOON
    else -> DayPart.EVENING
}

// "3" rather than "3.0", and at most four decimals for fractional shares.
fun formatQuantity(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

// "2021-12-24" -> "Dec 24, 2021"
fun formatPurchaseDate(date: String): String = try {
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
} catch (exception: Exception) {
    date
}
