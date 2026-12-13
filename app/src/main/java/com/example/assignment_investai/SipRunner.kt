package com.example.assignment_investai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneOffset

// The most installments of one SIP bought in one go, after the app hasn't run for a while.
private const val MAX_CATCH_UP = 12

data class SipRunResult(val bought: List<String> = emptyList(), val shortOfFunds: Boolean = false)

// Buys the installments that are due. Safe to call often, even from two places at once,
// because the database won't buy the same installment twice.
object SipRunner {
    // The database works in UTC, so dates are compared that way.
    fun today(): String = LocalDate.now(ZoneOffset.UTC).toString()

    suspend fun runDue(knownPrices: Map<String, Double> = emptyMap()): SipRunResult {
        val due = PortfolioRepository.getActiveSips().filter { it.nextRunDate <= today() }
        if (due.isEmpty()) return SipRunResult()

        AppPreferences.ensureLoaded()
        val bought = mutableListOf<String>()
        var shortOfFunds = false

        for (sip in due) {
            // Don't spend an API request on a price the wallet can't cover anyway.
            val amount = sipAmount(sip.monthlyAmount, sip.stepUpPercent, sip.installmentsDone)
            if (PortfolioRepository.getWalletBalance() < amount) {
                shortOfFunds = true
                continue
            }

            // Without a price the installment stays due and is tried again later.
            val price = knownPrices[sip.stockSymbol] ?: try {
                withContext(Dispatchers.IO) {
                    MarketDataApi.quote(sip.stockSymbol, sip.stockName).price
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                continue
            }

            for (round in 0 until MAX_CATCH_UP) {
                val outcome = PortfolioRepository.runSipInstallment(
                    sip.id, price, AppPreferences.buyerName()
                )
                if (outcome == "insufficient") shortOfFunds = true
                if (outcome != "bought") break
                bought += sip.stockSymbol
            }
        }
        return SipRunResult(bought, shortOfFunds)
    }
}
