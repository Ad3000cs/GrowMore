package com.example.assignment_investai

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc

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

@Serializable
data class BuyParams(
    @SerialName("p_symbol") val symbol: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_quantity") val quantity: Double,
    @SerialName("p_price") val price: Double,
    @SerialName("p_user_name") val userName: String
)

@Serializable
data class SellParams(
    @SerialName("p_symbol") val symbol: String,
    @SerialName("p_quantity") val quantity: Double,
    @SerialName("p_price") val price: Double
)

@Serializable
data class Sip(
    val id: String,
    @SerialName("stock_symbol") val stockSymbol: String,
    @SerialName("stock_name") val stockName: String,
    @SerialName("monthly_amount") val monthlyAmount: Double,
    @SerialName("step_up_percent") val stepUpPercent: Double,
    @SerialName("next_run_date") val nextRunDate: String,
    val status: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("duration_months") val durationMonths: Int? = null,
    @SerialName("installments_done") val installmentsDone: Int = 0
)

@Serializable
data class NewSip(
    @SerialName("user_id") val userId: String,
    @SerialName("stock_symbol") val stockSymbol: String,
    @SerialName("stock_name") val stockName: String,
    @SerialName("monthly_amount") val monthlyAmount: Double,
    @SerialName("step_up_percent") val stepUpPercent: Double,
    @SerialName("duration_months") val durationMonths: Int
)

@Serializable
data class AmountParams(
    @SerialName("p_amount") val amount: Double
)

// No default values, so every column is always sent on upsert.
@Serializable
data class UserSettings(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    val currency: String,
    @SerialName("hide_balances") val hideBalances: Boolean
)

@Serializable
data class SipRunParams(
    @SerialName("p_sip_id") val sipId: String,
    @SerialName("p_price") val price: Double,
    @SerialName("p_user_name") val userName: String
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

    suspend fun buyStock(symbol: String, name: String, quantity: Double, price: Double, userName: String){
        client.postgrest.rpc("buy_stock", BuyParams(symbol, name, quantity, price, userName))
    }

    suspend fun sellStock(symbol: String, quantity: Double, price: Double){
        client.postgrest.rpc("sell_stock", SellParams(symbol, quantity, price))
    }

    suspend fun getActiveSips(): List<Sip> =
        client.from("sips").select { filter { eq("status", "active") } }.decodeList<Sip>()

    suspend fun createSip(symbol: String, name: String, amount: Double, stepUpPercent: Double, durationMonths: Int){
        client.from("sips").insert(NewSip(userId, symbol, name, amount, stepUpPercent, durationMonths))
    }

    // Returns "bought", "not_due", "insufficient" or "too_small".
    suspend fun runSipInstallment(sipId: String, price: Double, userName: String): String =
        client.postgrest.rpc("run_sip_installment", SipRunParams(sipId, price, userName))
            .decodeAs<String>()

    suspend fun cancelSip(id: String) {
        client.from("sips").update({ set("status", "cancelled") }) {
            filter { eq("id", id) }
        }
    }

    suspend fun getSettings(): UserSettings =
        client.from("user_settings").select().decodeSingleOrNull<UserSettings>()
            ?: UserSettings(userId, "", "USD", false)

    suspend fun saveSettings(displayName: String, currency: String, hideBalances: Boolean): UserSettings {
        val settings = UserSettings(userId, displayName, currency, hideBalances)
        client.from("user_settings").upsert(settings)
        return settings
    }

    suspend fun resetDemoData() {
        client.postgrest.rpc("reset_demo_data")
    }

    suspend fun depositMoney(amount: Double) {
        client.postgrest.rpc("deposit_money", AmountParams(amount))
    }

    suspend fun withdrawMoney(amount: Double) {
        client.postgrest.rpc("withdraw_money", AmountParams(amount))
    }

}