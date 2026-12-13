package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

data class SettingsState(
    val stored: UserSettings? = null, // null until loaded
    val saving: Boolean = false,
    val changingPassword: Boolean = false
)

data class SettingsEvent(
    val message: String? = null,
    val wrongPassword: Boolean = false,
    val passwordChanged: Boolean = false
)

class SettingsViewModel : ViewModel() {
    private val _state = MutableLiveData(SettingsState())
    val state: LiveData<SettingsState> get() = _state

    private val _event = MutableLiveData<SettingsEvent?>()
    val event: LiveData<SettingsEvent?> get() = _event

    val email: String = SupabaseClient.client.auth.currentUserOrNull()?.email.orEmpty()

    // Set once the form has been filled, so a rotation doesn't overwrite unsaved edits.
    var formFilled = false

    init {
        viewModelScope.launch {
            AppPreferences.ensureLoaded()
            val stored = AppPreferences.settings
            if (stored == null) {
                _event.value = SettingsEvent("Could not load your settings.")
            } else {
                update { copy(stored = stored) }
            }
        }
    }

    fun save(displayName: String, currency: String, hideBalances: Boolean) {
        update { copy(saving = true) }
        viewModelScope.launch {
            try {
                val saved = PortfolioRepository.saveSettings(displayName, currency, hideBalances)
                AppPreferences.settings = saved
                update { copy(stored = saved) }
                _event.value = SettingsEvent(
                    if (AppPreferences.applyCurrency(saved.currency)) "Settings saved"
                    else "Saved, but the exchange rate is unavailable. Showing USD for now."
                )
            } catch (exception: Exception) {
                _event.value = SettingsEvent("Could not save your settings.")
            } finally {
                update { copy(saving = false) }
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String) {
        update { copy(changingPassword = true) }
        viewModelScope.launch {
            try {
                // Signing in again proves the person holding the phone knows the password.
                try {
                    val address = email
                    SupabaseClient.client.auth.signInWith(Email) {
                        this.email = address
                        password = currentPassword
                    }
                } catch (exception: Exception) {
                    _event.value = SettingsEvent(wrongPassword = true)
                    return@launch
                }
                SupabaseClient.client.auth.updateUser { password = newPassword }
                _event.value = SettingsEvent("Password changed", passwordChanged = true)
            } catch (exception: Exception) {
                _event.value = SettingsEvent("Could not change the password. Try a different one.")
            } finally {
                update { copy(changingPassword = false) }
            }
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            _event.value = try {
                PortfolioRepository.resetDemoData()
                SettingsEvent("Demo data reset")
            } catch (exception: Exception) {
                SettingsEvent("Could not reset your data.")
            }
        }
    }

    fun eventHandled() {
        _event.value = null
    }

    private inline fun update(change: SettingsState.() -> SettingsState) {
        _state.value = (_state.value ?: SettingsState()).change()
    }
}
