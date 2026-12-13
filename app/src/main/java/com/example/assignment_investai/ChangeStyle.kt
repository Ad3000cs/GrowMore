package com.example.assignment_investai

import android.content.res.ColorStateList
import android.graphics.Color
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import java.util.Locale
import kotlin.math.abs

// Shared look for gain/loss figures: green or muted red text, with an optional tinted pill.

fun TextView.changeColor(change: Double): Int = ContextCompat.getColor(
    context,
    when {
        AppPreferences.isZero(change) -> R.color.invest_muted
        change > 0 -> R.color.invest_gain
        else -> R.color.invest_loss
    }
)

// "▲ 1.23%", "▼ 0.40%" or "0.00%".
fun arrowPercent(percent: Double): String = when {
    AppPreferences.isZero(percent) -> "0.00%"
    percent > 0 -> String.format(Locale.US, "▲ %.2f%%", percent)
    else -> String.format(Locale.US, "▼ %.2f%%", abs(percent))
}

// "▲ $12.40", "▼ $39.36" or "$0.00".
fun arrowBalance(amount: Double): String = when {
    AppPreferences.isZero(amount) -> AppPreferences.balance(0.0)
    amount > 0 -> "▲ " + AppPreferences.balance(amount)
    else -> "▼ " + AppPreferences.balance(abs(amount))
}

// Colours the text and fills the bg_pill background with a faint wash of the same colour.
fun TextView.showAsPill(color: Int) {
    setTextColor(color)
    backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 0x1F))
}

fun TextView.hidePill() {
    backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
}

fun TextView.showAvatar(symbol: String) {
    text = symbol.firstOrNull()?.uppercase() ?: ""
}
