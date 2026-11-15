package com.example.assignment_investai

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Holding(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("user_name") val userName: String,
    @SerialName("purchase_date") val purchaseDate: String,
    @SerialName("stock_symbol") val stockSymbol: String,
    @SerialName("stock_name") val stockName: String,
    val quantity: Double,
    @SerialName("purchase_price") val purchasePrice: Double
)

@Serializable
data class Wallet(
    @SerialName("user_id") val userId: String,
    val balance: Double
)

object PortfolioRepository {
    private val client get() = SupabaseClient.client
    private val userId: String
        get() = client.auth.currentUserOrNull()?.id ?: error("Not logged in")

    suspend fun getHoldings(): List<Holding> = client.from("holdings").select().decodeList<Holding>()
    suspend fun getWalletBalance(): Double = client.from("wallets").select().decodeSingleOrNull<Wallet>()?.balance ?: 0.0
    suspend fun setWalletBalance(balance: Double) {
        client.from("wallets").upsert(Wallet(userId, balance))
    }

    suspend fun addHolding(
        userName: String,
        purchaseDate: String,
        symbol: String,
        stockName: String,
        quantity: Double,
        purchasePrice: Double
    ){
        client.from("holdings").insert(
            Holding(
                userId = userId,
                userName = userName,
                purchaseDate = purchaseDate,
                stockSymbol = symbol,
                stockName = stockName,
                quantity = quantity,
                purchasePrice = purchasePrice
            )
        )
    }

}