package com.example.assignment_investai

import android.util.Log
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

// The signed-in user's display preferences and money formatting, shared by every screen.
object AppPreferences {
    val currencySymbols = linkedMapOf("USD" to "$", "INR" to "₹", "EUR" to "€", "GBP" to "£")

    var settings: UserSettings? = null

    private var currencySymbol = "$"
    private var currencyRate = 1.0

    val hideBalances get() = settings?.hideBalances == true

    // Loads the user's settings once per login. If it fails, defaults apply and we retry later.
    suspend fun ensureLoaded() {
        try {
            val loaded = settings ?: PortfolioRepository.getSettings().also { settings = it }
            if (loaded.currency != "USD" && currencySymbol != currencySymbols[loaded.currency]) {
                applyCurrency(loaded.currency)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.w("Settings", "Could not load settings: ${exception.javaClass.simpleName}")
        }
    }

    // Falls back to USD if the exchange rate can't be fetched.
    suspend fun applyCurrency(currency: String): Boolean {
        currencySymbol = "$"
        currencyRate = 1.0
        if (currency == "USD") return true

        return try {
            currencyRate = withContext(Dispatchers.IO) { MarketDataApi.usdRate(currency) }
            currencySymbol = currencySymbols.getValue(currency)
            true
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            false
        }
    }

    // The name stored with each purchase.
    fun buyerName(): String =
        settings?.displayName?.takeIf { it.isNotBlank() }
            ?: SupabaseClient.client.auth.currentUserOrNull()?.email
            ?: "User"

    // Forgets the previous user's preferences.
    fun reset() {
        settings = null
        currencySymbol = "$"
        currencyRate = 1.0
    }

    // Transactions are always in USD.
    fun usd(value: Double): String = String.format(Locale.US, "$%,.2f", value)

    // Converted into the user's display currency.
    fun money(value: Double): String =
        String.format(Locale.US, "%s%,.2f", currencySymbol, value * currencyRate)

    fun moneyWithSign(value: Double): String =
        (if (value >= 0) "+" else "-") + money(abs(value))

    // For the user's own amounts, which "Hide balances" masks.
    fun balance(value: Double): String = if (hideBalances) "••••" else money(value)

    fun signedBalance(value: Double): String =
        if (hideBalances) "••••" else moneyWithSign(value)
}

// Supabase exception messages include request details, so show only the server's own error text.
fun Exception.userMessage(fallback: String): String = when (this) {
    is AuthRestException -> description ?: fallback
    is RestException -> error
    else -> fallback
}
