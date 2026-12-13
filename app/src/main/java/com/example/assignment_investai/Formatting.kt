package com.example.assignment_investai

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
