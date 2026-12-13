package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlin.math.round

// A one-off message for the user. clearAmount is true after a successful transaction.
data class WalletEvent(val message: UiText, val clearAmount: Boolean = false)

private const val MAX_AMOUNT = 100_000.0

// Holds the Wallet screen's data, so it survives rotation without loading again.
class WalletViewModel : ViewModel() {
    private val _balance = MutableLiveData<Double>()
    val balance: LiveData<Double> get() = _balance

    private val _event = MutableLiveData<WalletEvent?>()
    val event: LiveData<WalletEvent?> get() = _event

    init {
        loadBalance()
    }

    // Rounded to cents; null if the text isn't a number.
    fun parseAmount(text: String): Double? = text.toDoubleOrNull()?.let { round(it * 100) / 100 }

    // What is wrong with the amount, or null if it can be used.
    fun amountError(adding: Boolean, amount: Double?): UiText? {
        val available = _balance.value ?: 0.0
        return when {
            amount == null || amount <= 0 -> uiText(R.string.wallet_error_amount)
            amount > MAX_AMOUNT -> uiText(R.string.wallet_error_max, AppPreferences.usd(MAX_AMOUNT))
            adding || amount <= available -> null
            AppPreferences.hideBalances -> uiText(R.string.wallet_error_over_hidden)
            else -> uiText(R.string.wallet_error_over, AppPreferences.usd(available))
        }
    }

    // Adds or withdraws money (both mocked), then reloads the balance.
    fun submit(adding: Boolean, amount: Double) {
        viewModelScope.launch {
            try {
                if (adding) {
                    PortfolioRepository.depositMoney(amount)
                } else {
                    PortfolioRepository.withdrawMoney(amount)
                }
                val result = if (adding) R.string.wallet_added else R.string.wallet_withdrawn
                _event.value = WalletEvent(uiText(result, AppPreferences.usd(amount)), clearAmount = true)
                loadBalance()
            } catch (exception: Exception) {
                _event.value = WalletEvent(exception.userText(R.string.common_transaction_failed))
            }
        }
    }

    // Called once a message has been shown, so rotating doesn't repeat it.
    fun eventHandled() {
        _event.value = null
    }

    private fun loadBalance() {
        viewModelScope.launch {
            try {
                AppPreferences.ensureLoaded()
                _balance.value = PortfolioRepository.getWalletBalance()
            } catch (exception: Exception) {
                _event.value = WalletEvent(exception.userText(R.string.wallet_load_failed))
            }
        }
    }
}
