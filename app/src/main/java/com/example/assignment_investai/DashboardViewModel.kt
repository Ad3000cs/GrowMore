package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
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
    val portfolioValue: Double? = null,
    val dayChange: Double? = null,
    val stocks: List<StockQuote> = emptyList(),
    val loading: Boolean = true,
    val message: String? = null
)

class DashboardViewModel : ViewModel() {
    private val _state = MutableLiveData(DashboardState())
    val state: LiveData<DashboardState> get() = _state

    private val _loggedOut = MutableLiveData(false)
    val loggedOut: LiveData<Boolean> get() = _loggedOut

    // This ViewModel outlives a visit to another screen, so it has to know when to reload.
    private var stale = true
    private var loadJob: Job? = null

    // Reloads after visiting another screen, but not after a rotation.
    fun refreshIfStale() {
        if (!stale) return
        stale = false
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    fun markStale() {
        stale = true
    }

    fun logout() {
        viewModelScope.launch {
            try {
                SupabaseClient.client.auth.signOut()
                _loggedOut.value = true
            } catch (exception: Exception) {
                update { copy(message = "Couldn't log out. Check your connection.") }
            }
        }
    }

    private suspend fun load() {
        update { copy(loading = stocks.isEmpty(), message = null) }
        AppPreferences.ensureLoaded()
        val name = AppPreferences.settings?.displayName?.takeIf { it.isNotBlank() }
            ?: SupabaseClient.client.auth.currentUserOrNull()?.email
        update { copy(name = name) }

        // Wallet and holdings come from Supabase, so they show even if prices fail.
        var holdings: List<Holding>? = null
        var loadError: String? = null
        try {
            val wallet = PortfolioRepository.getWalletBalance()
            update { copy(walletBalance = wallet) }
            holdings = PortfolioRepository.getHoldings()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            loadError = exception.userMessage("Could not load your wallet.")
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
                loading = false,
                message = loadError ?: when {
                    atCost -> "Live market prices are unavailable right now (the API limit may " +
                        "have been reached). Your portfolio is shown at purchase cost."
                    topStocks.size < TOP_STOCKS.size ->
                        "Market prices are unavailable right now (the API limit may have been reached)."
                    else -> null
                }
            )
        }
    }

    private inline fun update(change: DashboardState.() -> DashboardState) {
        _state.value = (_state.value ?: DashboardState()).change()
    }
}
