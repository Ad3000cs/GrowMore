package com.example.assignment_investai

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @After
    fun resetPreferences() {
        AppPreferences.reset()
    }

    @Test
    fun wholeSharesHaveNoDecimals() {
        assertEquals("3", formatQuantity(3.0))
        assertEquals("2.5", formatQuantity(2.5))
        assertEquals("0.2949", formatQuantity(0.29494))
    }

    @Test
    fun purchaseDatesAreReadable() {
        assertEquals("Dec 24, 2021", formatPurchaseDate("2021-12-24"))
        assertEquals("unknown", formatPurchaseDate("unknown"))
    }

    @Test
    fun gainsAndLossesShowTheirSign() {
        assertEquals("+$1,250.00", AppPreferences.moneyWithSign(1250.0))
        assertEquals("-$5.50", AppPreferences.moneyWithSign(-5.5))
    }

    @Test
    fun zeroHasNoSign() {
        assertEquals("$0.00", AppPreferences.moneyWithSign(0.0))
        assertEquals("$0.00", AppPreferences.moneyWithSign(-0.001))
    }

    @Test
    fun greetingFollowsTheTimeOfDay() {
        assertEquals(DayPart.MORNING, dayPart(5))
        assertEquals(DayPart.AFTERNOON, dayPart(12))
        assertEquals(DayPart.EVENING, dayPart(17))
        assertEquals(DayPart.EVENING, dayPart(2))
    }

    @Test
    fun hideBalancesMasksTheUsersAmounts() {
        AppPreferences.settings = UserSettings("user", "Test", "USD", true)

        assertEquals("••••", AppPreferences.balance(100.0))
        assertEquals("••••", AppPreferences.signedBalance(-100.0))
        // Amounts being paid are still shown, so the user can confirm them.
        assertEquals("$100.00", AppPreferences.usd(100.0))
    }
}
