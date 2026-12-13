package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val KNOWN_NAMES = mapOf(
    "AAPL" to "Apple Inc.",
    "MSFT" to "Microsoft Inc.",
    "NVDA" to "NVIDIA",
    "AMZN" to "Amazon"
)

data class InvestState(
    val walletBalance: Double? = null,
    val owned: Map<String, Double> = emptyMap(), // shares held, by symbol
    val sips: List<Sip> = emptyList(),
    val loaded: Boolean = false,
    val busy: Boolean = false // a price lookup or trade is in progress
)

// A trade that has been priced and is waiting for the user to confirm it.
data class PendingTrade(
    val isBuy: Boolean,
    val symbol: String,
    val name: String,
    val quantity: Double,
    val price: Double
) {
    val total: Double get() = quantity * price
}

enum class InvestForm { BUY, SELL, SIP }

// A one-off message, and which form to empty if something succeeded.
data class InvestEvent(val message: String, val clear: InvestForm? = null)

class InvestViewModel : ViewModel() {
    private val _state = MutableLiveData(InvestState())
    val state: LiveData<InvestState> get() = _state

    private val _pendingTrade = MutableLiveData<PendingTrade?>()
    val pendingTrade: LiveData<PendingTrade?> get() = _pendingTrade

    private val _event = MutableLiveData<InvestEvent?>()
    val event: LiveData<InvestEvent?> get() = _event

    init {
        viewModelScope.launch { reload() }
    }

    // Fetches a fresh price; the screen then asks the user to confirm.
    fun quoteTrade(isBuy: Boolean, symbol: String, quantity: Double) {
        update { copy(busy = true) }
        viewModelScope.launch {
            try {
                val quote = withContext(Dispatchers.IO) {
                    MarketDataApi.quote(symbol, KNOWN_NAMES[symbol] ?: symbol)
                }
                val trade = PendingTrade(isBuy, symbol, quote.name, quantity, quote.price)
                val balance = _state.value?.walletBalance
                if (isBuy && balance != null && trade.total > balance) {
                    val total = AppPreferences.usd(trade.total)
                    send("Insufficient wallet balance for this $total purchase.")
                } else {
                    _pendingTrade.value = trade
                }
            } catch (exception: UnknownSymbolException) {
                send("Couldn't find a price for $symbol. Check the symbol.")
            } catch (exception: Exception) {
                send(exception.message ?: "Could not fetch the price.")
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    fun cancelTrade() {
        _pendingTrade.value = null
    }

    fun execute(trade: PendingTrade) {
        _pendingTrade.value = null
        update { copy(busy = true) }
        viewModelScope.launch {
            try {
                val shares = "${formatQuantity(trade.quantity)} x ${trade.symbol}"
                if (trade.isBuy) {
                    PortfolioRepository.buyStock(
                        trade.symbol, trade.name, trade.quantity, trade.price, AppPreferences.buyerName()
                    )
                    send("Bought $shares", InvestForm.BUY)
                } else {
                    PortfolioRepository.sellStock(trade.symbol, trade.quantity, trade.price)
                    send("Sold $shares", InvestForm.SELL)
                }
                reload()
            } catch (exception: Exception) {
                send(exception.userMessage("Transaction failed."))
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    // The price lookup also checks the symbol exists; the first installment is bought at once.
    fun createSip(symbol: String, amount: Double, stepUpPercent: Double, months: Int) {
        update { copy(busy = true) }
        viewModelScope.launch {
            try {
                val quote = withContext(Dispatchers.IO) {
                    MarketDataApi.quote(symbol, KNOWN_NAMES[symbol] ?: symbol)
                }
                PortfolioRepository.createSip(symbol, quote.name, amount, stepUpPercent, months)

                val result = SipRunner.runDue(mapOf(symbol to quote.price))
                val message = when {
                    symbol in result.bought -> "SIP started and first $symbol installment bought"
                    result.shortOfFunds ->
                        "SIP started. Add money to your wallet for the first installment."
                    else -> "SIP started for $symbol"
                }
                send(message, InvestForm.SIP)
                reload()
            } catch (exception: UnknownSymbolException) {
                send("Couldn't find a price for $symbol. Check the symbol.")
            } catch (exception: Exception) {
                // Price errors are already readable; database errors need the server's text.
                send(exception.userMessage(exception.message ?: "Could not start the SIP."))
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    fun stopSip(sip: Sip) {
        viewModelScope.launch {
            try {
                PortfolioRepository.cancelSip(sip.id)
                send("SIP stopped")
                reloadSips()
            } catch (exception: Exception) {
                send(exception.userMessage("Could not stop the SIP."))
            }
        }
    }

    fun eventHandled() {
        _event.value = null
    }

    private suspend fun reload() {
        try {
            AppPreferences.ensureLoaded()
            val wallet = PortfolioRepository.getWalletBalance()
            val owned = PortfolioRepository.getHoldings()
                .groupBy { it.stockSymbol }
                .mapValues { (_, rows) -> totalShares(rows) }
            update { copy(walletBalance = wallet, owned = owned, loaded = true) }
            reloadSips()
        } catch (exception: Exception) {
            send(exception.userMessage("Could not load your data."))
        }
    }

    private suspend fun reloadSips() {
        val sips = PortfolioRepository.getActiveSips()
        update { copy(sips = sips) }
    }

    private fun send(message: String, clear: InvestForm? = null) {
        _event.value = InvestEvent(message, clear)
    }

    private inline fun update(change: InvestState.() -> InvestState) {
        _state.value = (_state.value ?: InvestState()).change()
    }
}
