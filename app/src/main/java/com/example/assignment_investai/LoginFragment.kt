package com.example.assignment_investai

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {
    private val viewModel: LoginViewModel by viewModels()
    private val host: MainActivity get() = requireActivity() as MainActivity

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Hidden until we know whether someone is already signed in.
        view.visibility = View.INVISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            SupabaseClient.client.auth.awaitInitialization()
            if (SupabaseClient.client.auth.currentSessionOrNull() != null) {
                host.openDashboard()
            } else {
                view.visibility = View.VISIBLE
                setUpForm(view)
            }
        }
    }

    private fun setUpForm(view: View) {
        val modeToggle = view.findViewById<MaterialButtonToggleGroup>(R.id.auth_mode_toggle)
        val greeting = view.findViewById<TextView>(R.id.greeting)
        val subtitle = view.findViewById<TextView>(R.id.subtitle)
        val emailInput = view.findViewById<TextInputLayout>(R.id.email_input)
        val passwordInput = view.findViewById<TextInputLayout>(R.id.password_input)
        val confirmInput = view.findViewById<TextInputLayout>(R.id.confirm_password_input)
        val emailEdit = view.findViewById<TextInputEditText>(R.id.email_edit)
        val passwordEdit = view.findViewById<TextInputEditText>(R.id.password_edit)
        val confirmEdit = view.findViewById<TextInputEditText>(R.id.confirm_password_edit)
        val continueButton = view.findViewById<MaterialButton>(R.id.continue_button)
        val promptLabel = view.findViewById<TextView>(R.id.account_prompt_label)
        val promptAction = view.findViewById<TextView>(R.id.account_prompt_action)

        fun isRegistering() = modeToggle.checkedButtonId == R.id.register_button

        fun showMode() {
            val registering = isRegistering()
            greeting.setText(if (registering) R.string.auth_register_greeting else R.string.auth_greeting)
            subtitle.setText(if (registering) R.string.auth_register_subtitle else R.string.auth_subtitle)
            confirmInput.visibility = if (registering) View.VISIBLE else View.GONE
            continueButton.setText(if (registering) R.string.auth_create_account else R.string.auth_continue)
            promptLabel.setText(if (registering) R.string.auth_already_account else R.string.auth_new_here)
            promptAction.setText(if (registering) R.string.auth_log_in else R.string.auth_sign_up)
        }

        modeToggle.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) showMode() }
        showMode()

        promptAction.setOnClickListener {
            modeToggle.check(if (isRegistering()) R.id.login_button else R.id.register_button)
        }

        continueButton.setOnClickListener {
            emailInput.error = null
            passwordInput.error = null
            confirmInput.error = null

            val email = emailEdit.text?.toString()?.trim().orEmpty()
            val password = passwordEdit.text?.toString().orEmpty()

            when {
                email.isBlank() -> emailInput.error = getString(R.string.auth_email_required)
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    emailInput.error = getString(R.string.auth_email_invalid)
                password.isBlank() -> passwordInput.error = getString(R.string.auth_password_required)
                isRegistering() && password != confirmEdit.text?.toString().orEmpty() ->
                    confirmInput.error = getString(R.string.auth_passwords_mismatch)
                else -> viewModel.submit(isRegistering(), email, password)
            }
        }

        viewModel.busy.observe(viewLifecycleOwner) { busy -> continueButton.isEnabled = !busy }
        viewModel.event.observe(viewLifecycleOwner) { event ->
            if (event == null) return@observe
            viewModel.eventHandled()
            when (event) {
                LoginEvent.SignedIn -> host.openDashboard()
                LoginEvent.AccountCreated -> toast(getString(R.string.auth_account_created))
                is LoginEvent.Failed -> toast(event.reason.ifBlank { getString(R.string.auth_failed) })
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }
}
