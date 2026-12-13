package com.example.assignment_investai

import kotlin.math.pow
import kotlin.math.round

// Plain Kotlin with no Android code, so these calculations can be unit tested.

// One stock the user owns, made up of one or more purchases.
data class Position(
    val symbol: String,
    val name: String,
    val lots: List<Holding>,
    val price: Double? // null when no live price is available
) {
    val quantity: Double get() = totalShares(lots)
    val invested: Double get() = lots.sumOf { it.quantity * it.purchasePrice }
    val averagePrice: Double get() = invested / quantity
    val value: Double? get() = price?.let { it * quantity }
}

// Groups purchases by symbol, in alphabetical order with the oldest purchase first.
fun buildPositions(holdings: List<Holding>, prices: Map<String, Double>): List<Position> =
    holdings.groupBy { it.stockSymbol }.toSortedMap().map { (symbol, lots) ->
        Position(symbol, lots.first().stockName, lots.sortedBy { it.purchaseDate }, prices[symbol])
    }

// What the holdings are worth now, and how much that moved today.
data class ValueToday(val value: Double, val change: Double)

// Null if any held stock has no quote, because a partial total would mislead.
fun valueToday(holdings: List<Holding>, quotes: Map<String, StockQuote>): ValueToday? {
    var value = 0.0
    var change = 0.0
    for (holding in holdings) {
        val quote = quotes[holding.stockSymbol] ?: return null
        val previousPrice = quote.price / (1 + quote.changePercent / 100)
        value += holding.quantity * quote.price
        change += holding.quantity * (quote.price - previousPrice)
    }
    return ValueToday(value, change)
}

// Total paid over a SIP's term. A step-up raises the monthly amount once every 12 installments.
fun sipTotal(monthlyAmount: Double, stepUpPercent: Double, months: Int): Double =
    (0 until months).sumOf { sipAmount(monthlyAmount, stepUpPercent, it) }

// The amount of the next installment, after `done` have been bought.
fun sipAmount(monthlyAmount: Double, stepUpPercent: Double, done: Int): Double =
    monthlyAmount * (1 + stepUpPercent / 100).pow(done / 12)

// Shares held across purchases, rounded so fractions don't add up to 0.7999999999.
fun totalShares(lots: List<Holding>): Double = round(lots.sumOf { it.quantity } * 10_000) / 10_000
