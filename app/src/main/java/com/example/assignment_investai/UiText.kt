package com.example.assignment_investai

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.RestException

// Text chosen by a ViewModel and turned into a String by the screen, so ViewModels need no
// Context and the words stay in strings.xml.
sealed class UiText {
    data class Resource(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText()

    // Text that arrives ready-made, such as a server's error message.
    data class Plain(val value: String) : UiText()

    fun resolve(context: Context): String = when (this) {
        is Plain -> value
        is Resource ->
            if (args.isEmpty()) context.getString(id)
            else context.getString(id, *args.toTypedArray())
    }
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Resource(id, args.toList())

// Supabase exception messages include request details, so only the server's own text is shown.
fun Exception.userText(@StringRes fallback: Int): UiText = when (this) {
    is MarketDataException -> uiText(messageRes)
    is AuthRestException -> description?.let { UiText.Plain(it) } ?: uiText(fallback)
    is RestException -> UiText.Plain(error)
    else -> uiText(fallback)
}

// "1 share", "2.5 shares"
fun Resources.shareCount(quantity: Double): String = getQuantityString(
    R.plurals.share_count, if (quantity == 1.0) 1 else 2, formatQuantity(quantity)
)
