package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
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
data class InvestEvent(val message: UiText, val clear: InvestForm? = null)

class InvestViewModel : ReloadingViewModel() {
    private val _state = MutableLiveData(InvestState())
    val state: LiveData<InvestState> get() = _state

    private val _pendingTrade = MutableLiveData<PendingTrade?>()
    val pendingTrade: LiveData<PendingTrade?> get() = _pendingTrade

    private val _event = MutableLiveData<InvestEvent?>()
    val event: LiveData<InvestEvent?> get() = _event

    override fun onReload() {
        viewModelScope.launch { reload() }
    }

    // A price waiting to be confirmed would be out of date by the time the user came back.
    override fun markStale() {
        super.markStale()
        cancelTrade()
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
                    send(uiText(R.string.invest_insufficient, total))
                } else if (!stale) { // not if the user has already left the screen
                    _pendingTrade.value = trade
                }
            } catch (exception: UnknownSymbolException) {
                send(uiText(R.string.invest_unknown_symbol, symbol))
            } catch (exception: Exception) {
                send(exception.userText(R.string.invest_price_failed))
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
                val quantity = formatQuantity(trade.quantity)
                if (trade.isBuy) {
                    PortfolioRepository.buyStock(
                        trade.symbol, trade.name, trade.quantity, trade.price, AppPreferences.buyerName()
                    )
                    send(uiText(R.string.invest_bought, quantity, trade.symbol), InvestForm.BUY)
                } else {
                    PortfolioRepository.sellStock(trade.symbol, trade.quantity, trade.price)
                    send(uiText(R.string.invest_sold, quantity, trade.symbol), InvestForm.SELL)
                }
                reload()
            } catch (exception: Exception) {
                send(exception.userText(R.string.common_transaction_failed))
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
                    symbol in result.bought -> uiText(R.string.sip_started_and_bought, symbol)
                    result.shortOfFunds ->
                        uiText(R.string.sip_started_no_funds)
                    else -> uiText(R.string.sip_started, symbol)
                }
                send(message, InvestForm.SIP)
                reload()
            } catch (exception: UnknownSymbolException) {
                send(uiText(R.string.invest_unknown_symbol, symbol))
            } catch (exception: Exception) {
                send(exception.userText(R.string.sip_start_failed))
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    fun stopSip(sip: Sip) {
        viewModelScope.launch {
            try {
                PortfolioRepository.cancelSip(sip.id)
                send(uiText(R.string.sip_stopped))
                reloadSips()
            } catch (exception: Exception) {
                send(exception.userText(R.string.sip_stop_failed))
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
            send(exception.userText(R.string.invest_load_failed))
        }
    }

    private suspend fun reloadSips() {
        val sips = PortfolioRepository.getActiveSips()
        update { copy(sips = sips) }
    }

    private fun send(message: UiText, clear: InvestForm? = null) {
        _event.value = InvestEvent(message, clear)
    }

    private inline fun update(change: InvestState.() -> InvestState) {
        _state.value = (_state.value ?: InvestState()).change()
    }
}
