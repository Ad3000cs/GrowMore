package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

// A row in the portfolio list: the totals at the top, then one card per stock.
sealed class PortfolioItem {
    data class Summary(
        val invested: Double? = null,
        val value: Double? = null,
        val loading: Boolean = false,
        val message: String? = null
    ) : PortfolioItem()

    data class Stock(val position: Position) : PortfolioItem()
}

// Loads the portfolio once and keeps it, so rotating doesn't fetch prices again.
class PortfolioViewModel : ViewModel() {
    private val _items = MutableLiveData<List<PortfolioItem>>()
    val items: LiveData<List<PortfolioItem>> get() = _items

    private val expandedSymbols = mutableSetOf<String>()

    init {
        load()
    }

    fun isExpanded(symbol: String): Boolean = symbol in expandedSymbols

    fun toggleExpanded(symbol: String) {
        if (!expandedSymbols.add(symbol)) expandedSymbols.remove(symbol)
    }

    private fun load() {
        show(PortfolioItem.Summary(loading = true))

        viewModelScope.launch {
            var invested: Double? = null
            try {
                AppPreferences.ensureLoaded()
                val holdings = PortfolioRepository.getHoldings()

                if (holdings.isEmpty()) {
                    val hint = "You don't own any stocks yet. Use Invest to buy your first one."
                    show(PortfolioItem.Summary(invested = 0.0, value = 0.0, message = hint))
                    return@launch
                }

                // What was paid is known straight away; prices take a little longer.
                val total = holdings.sumOf { it.quantity * it.purchasePrice }
                invested = total
                show(PortfolioItem.Summary(invested = total, loading = true))

                // One price per symbol, not per purchase, to save API credits.
                val prices = MarketDataApi.livePrices(holdings.map { it.stockSymbol }.distinct())
                val positions = buildPositions(holdings, prices)
                val allPriced = positions.all { it.price != null }

                val summary = PortfolioItem.Summary(
                    invested = total,
                    value = if (allPriced) positions.sumOf { it.value ?: 0.0 } else null,
                    message = if (allPriced) null else "Live prices are unavailable right now (the " +
                        "API limit may have been reached), so current value and profit/loss can't be shown."
                )
                show(summary, positions)
            } catch (exception: Exception) {
                val message = exception.userMessage("Could not load your portfolio.")
                show(PortfolioItem.Summary(invested = invested, message = message))
            }
        }
    }

    private fun show(summary: PortfolioItem.Summary, positions: List<Position> = emptyList()) {
        _items.value = listOf(summary) + positions.map { PortfolioItem.Stock(it) }
    }
}
