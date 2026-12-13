package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val TOP_STOCKS = listOf("AAPL", "MSFT", "NVDA", "AMZN")

// Everything the Dashboard shows. A null number means "not known".
data class DashboardState(
    val name: String? = null,
    val walletBalance: Double? = null,
    val totalInvested: Double? = null,
    val portfolioValue: Double? = null,
    val dayChange: Double? = null,
    val stocks: List<StockQuote> = emptyList(),
    val loading: Boolean = true,
    val message: UiText? = null
)

class DashboardViewModel : ReloadingViewModel() {
    private val _state = MutableLiveData(DashboardState())
    val state: LiveData<DashboardState> get() = _state

    // A one-off message about SIPs bought, or waiting for money.
    private val _notice = MutableLiveData<UiText?>()
    val notice: LiveData<UiText?> get() = _notice

    private var loadJob: Job? = null

    override fun onReload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    fun noticeShown() {
        _notice.value = null
    }

    private suspend fun load() {
        update { copy(loading = stocks.isEmpty(), message = null) }
        AppPreferences.ensureLoaded()
        val name = AppPreferences.settings?.displayName?.takeIf { it.isNotBlank() }
            ?: SupabaseClient.client.auth.currentUserOrNull()?.email
        update { copy(name = name) }
        // Before reading the wallet and holdings, so they include anything bought now.
        runDueSips()

        // Wallet and holdings come from Supabase, so they show even if prices fail.
        var holdings: List<Holding>? = null
        var loadError: UiText? = null
        try {
            val wallet = PortfolioRepository.getWalletBalance()
            update { copy(walletBalance = wallet) }
            holdings = PortfolioRepository.getHoldings()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            loadError = exception.userText(R.string.wallet_load_failed)
        }

        // The top stocks, plus anything else the user owns so the total is complete.
        val symbols = (TOP_STOCKS + holdings.orEmpty().map { it.stockSymbol }).distinct()
        val quotes = MarketDataApi.liveQuotes(symbols).associateBy { it.symbol }
        val topStocks = TOP_STOCKS.mapNotNull { quotes[it] }
        val today = holdings?.let { valueToday(it, quotes) }
        val atCost = holdings != null && today == null

        update {
            copy(
                portfolioValue = today?.value
                    ?: holdings?.sumOf { it.quantity * it.purchasePrice },
                dayChange = today?.change,
                stocks = topStocks,
                totalInvested = holdings?.sumOf { it.quantity * it.purchasePrice },
                loading = false,
                message = loadError ?: when {
                    atCost -> uiText(R.string.dashboard_prices_at_cost)
                    topStocks.size < TOP_STOCKS.size ->
                        uiText(R.string.dashboard_prices_unavailable)
                    else -> null
                }
            )
        }
    }

    private suspend fun runDueSips() {
        try {
            val result = SipRunner.runDue()
            if (result.bought.isNotEmpty()) {
                _notice.value = uiText(R.string.dashboard_sip_bought, result.bought.joinToString())
            } else if (result.shortOfFunds) {
                _notice.value = uiText(R.string.dashboard_sip_no_funds)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            _notice.value = exception.userText(R.string.dashboard_sip_failed)
        }
    }

    private inline fun update(change: DashboardState.() -> DashboardState) {
        _state.value = (_state.value ?: DashboardState()).change()
    }
}
