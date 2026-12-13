package com.example.assignment_investai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DELTA = 0.001

private fun purchase(symbol: String, quantity: Double, price: Double, date: String = "2026-01-01") =
    Holding(
        userId = "user",
        userName = "Test",
        purchaseDate = date,
        stockSymbol = symbol,
        stockName = "$symbol Inc.",
        quantity = quantity,
        purchasePrice = price
    )

private fun quote(symbol: String, price: Double, changePercent: Double = 0.0) =
    StockQuote(symbol, "$symbol Inc.", price, changePercent)

class PortfolioCalculatorTest {
    @Test
    fun purchasesOfOneStockAreCombined() {
        val holdings = listOf(purchase("AAPL", 2.0, 100.0), purchase("AAPL", 1.0, 130.0))

        val position = buildPositions(holdings, mapOf("AAPL" to 150.0)).single()

        assertEquals(3.0, position.quantity, DELTA)
        assertEquals(330.0, position.invested, DELTA)
        assertEquals(110.0, position.averagePrice, DELTA)
        assertEquals(450.0, position.value!!, DELTA)
    }

    @Test
    fun stocksAreAlphabeticalWithOldestPurchaseFirst() {
        val holdings = listOf(
            purchase("MSFT", 1.0, 400.0),
            purchase("AAPL", 1.0, 120.0, date = "2026-03-01"),
            purchase("AAPL", 1.0, 100.0, date = "2026-02-01")
        )

        val positions = buildPositions(holdings, emptyMap())

        assertEquals(listOf("AAPL", "MSFT"), positions.map { it.symbol })
        assertEquals(listOf("2026-02-01", "2026-03-01"), positions[0].lots.map { it.purchaseDate })
    }

    @Test
    fun valueIsUnknownWithoutALivePrice() {
        val position = buildPositions(listOf(purchase("AAPL", 1.0, 100.0)), emptyMap()).single()

        assertNull(position.value)
    }

    @Test
    fun todaysChangeComesFromThePercentChange() {
        // A price of 110 after a 10% rise means it was 100 before.
        val quotes = mapOf("AAPL" to quote("AAPL", 110.0, changePercent = 10.0))

        val today = valueToday(listOf(purchase("AAPL", 2.0, 90.0)), quotes)!!

        assertEquals(220.0, today.value, DELTA)
        assertEquals(20.0, today.change, DELTA)
    }

    @Test
    fun totalIsUnknownIfAnyStockHasNoPrice() {
        val holdings = listOf(purchase("AAPL", 1.0, 100.0), purchase("TSLA", 1.0, 200.0))

        assertNull(valueToday(holdings, mapOf("AAPL" to quote("AAPL", 110.0))))
    }

    @Test
    fun fractionalSharesAddUpCleanly() {
        // As plain doubles, 0.7 + 0.1 is 0.7999999999999999.
        val lots = listOf(purchase("AAPL", 0.7, 1.0), purchase("AAPL", 0.1, 1.0))

        assertEquals(0.8, totalShares(lots), 0.0)
    }

    @Test
    fun regularSipPaysTheSameEveryMonth() {
        assertEquals(1200.0, sipTotal(100.0, 0.0, 12), DELTA)
    }

    @Test
    fun stepUpStartsInTheSecondYear() {
        assertEquals(100.0, sipAmount(100.0, 10.0, 11), DELTA)
        assertEquals(110.0, sipAmount(100.0, 10.0, 12), DELTA)
        // 12 x 100 + 12 x 110
        assertEquals(2520.0, sipTotal(100.0, 10.0, 24), DELTA)
    }
}
