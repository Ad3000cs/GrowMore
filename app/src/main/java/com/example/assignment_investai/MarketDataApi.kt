package com.example.assignment_investai

import android.net.Uri
import androidx.annotation.StringRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class StockQuote(
    val symbol: String,
    val name: String,
    val price: Double,
    val changePercent: Double
)

class UnknownSymbolException(symbol: String) : Exception("No market data found for $symbol")

class MarketDataException(@StringRes val messageRes: Int) : Exception()

// Calls to Twelve Data. These block, so run them on Dispatchers.IO.
object MarketDataApi {
    // How many units of the currency one US dollar buys. Costs 1 API credit.
    fun usdRate(currency: String): Double {
        val url = URL(
            Uri.parse("https://api.twelvedata.com/exchange_rate")
                .buildUpon()
                .appendQueryParameter("symbol", "USD/$currency")
                .appendQueryParameter("apikey", BuildConfig.TWELVE_DATA_API_KEY)
                .build()
                .toString()
        )
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        try {
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(response).getDouble("rate")
        } finally {
            connection.disconnect()
        }
    }

    // Live quote from Twelve Data (https://twelvedata.com/docs/market-data/quote).
    // Costs 1 API credit per call.
    fun quote(symbol: String, name: String): StockQuote {
        val url = URL(
            Uri.parse("https://api.twelvedata.com/quote")
                .buildUpon()
                .appendQueryParameter("symbol", symbol)
                .appendQueryParameter("apikey", BuildConfig.TWELVE_DATA_API_KEY)
                .build()
                .toString()
        )

        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000

        try {
            // Twelve Data reports most errors as JSON, sometimes with a non-2xx status.
            val stream = if (connection.responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val response = stream?.bufferedReader()?.use { it.readText() }
                ?: throw MarketDataException(R.string.market_unavailable)

            val root = JSONObject(response)

            if (root.optString("status") == "error") {
                // Never surface the raw API message to the user.
                when (root.optInt("code")) {
                    400, 404 -> throw UnknownSymbolException(symbol)
                    401 -> throw MarketDataException(R.string.market_key_invalid)
                    429 -> throw MarketDataException(R.string.market_rate_limit)
                    else -> throw MarketDataException(R.string.market_unavailable)
                }
            }

            return StockQuote(
                symbol = symbol,
                name = root.optString("name").ifBlank { name },
                price = root.getString("close").toDouble(),
                changePercent = root.optString("percent_change").toDoubleOrNull() ?: 0.0
            )
        } finally {
            connection.disconnect()
        }
    }

    // Latest quote for each symbol. Stops at the first failure, because a rate limit
    // would fail the rest too; symbols without a quote are simply missing.
    suspend fun liveQuotes(symbols: List<String>): List<StockQuote> = withContext(Dispatchers.IO) {
        val quotes = mutableListOf<StockQuote>()
        for (symbol in symbols) {
            try {
                quotes += quote(symbol, symbol)
            } catch (exception: Exception) {
                break
            }
        }
        quotes
    }

    suspend fun livePrices(symbols: List<String>): Map<String, Double> =
        liveQuotes(symbols).associate { it.symbol to it.price }
}
