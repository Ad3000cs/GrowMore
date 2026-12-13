package com.example.assignment_investai

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

sealed class LoginEvent {
    object SignedIn : LoginEvent()
    object AccountCreated : LoginEvent()
    data class Failed(val reason: UiText) : LoginEvent()
}

// Signs in or registers. A request in progress survives rotating the phone.
class LoginViewModel : ViewModel() {
    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> get() = _busy

    private val _event = MutableLiveData<LoginEvent?>()
    val event: LiveData<LoginEvent?> get() = _event

    fun submit(registering: Boolean, emailAddress: String, enteredPassword: String) {
        _busy.value = true
        viewModelScope.launch {
            try {
                if (registering) {
                    SupabaseClient.client.auth.signUpWith(Email) {
                        email = emailAddress
                        password = enteredPassword
                    }
                    _event.value = LoginEvent.AccountCreated
                } else {
                    SupabaseClient.client.auth.signInWith(Email) {
                        email = emailAddress
                        password = enteredPassword
                    }
                    _event.value = LoginEvent.SignedIn
                }
            } catch (exception: Exception) {
                _event.value = LoginEvent.Failed(exception.userText(R.string.auth_failed))
            } finally {
                _busy.value = false
            }
        }
    }

    fun eventHandled() {
        _event.value = null
    }
}
