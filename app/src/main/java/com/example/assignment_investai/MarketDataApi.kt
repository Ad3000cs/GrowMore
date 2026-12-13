package com.example.assignment_investai

import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
}
