package com.example.assignment_investai

// Plain Kotlin with no Android code, so these calculations can be unit tested.

// One stock the user owns, made up of one or more purchases.
data class Position(
    val symbol: String,
    val name: String,
    val lots: List<Holding>,
    val price: Double? // null when no live price is available
) {
    val quantity: Double get() = lots.sumOf { it.quantity }
    val invested: Double get() = lots.sumOf { it.quantity * it.purchasePrice }
    val averagePrice: Double get() = invested / quantity
    val value: Double? get() = price?.let { it * quantity }
}

// Groups purchases by symbol, in alphabetical order with the oldest purchase first.
fun buildPositions(holdings: List<Holding>, prices: Map<String, Double>): List<Position> =
    holdings.groupBy { it.stockSymbol }.toSortedMap().map { (symbol, lots) ->
        Position(symbol, lots.first().stockName, lots.sortedBy { it.purchaseDate }, prices[symbol])
    }
