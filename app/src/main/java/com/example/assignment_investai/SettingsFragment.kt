package com.example.assignment_investai

import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class SettingsFragment : ScreenFragment(R.layout.settings) {
    private val viewModel: SettingsViewModel by viewModels()

    override fun bind(view: View) {
        view.findViewById<ImageButton>(R.id.settings_back_button).setOnClickListener {
            findNavController().popBackStack()
        }
        view.findViewById<TextView>(R.id.settings_email).text = viewModel.email
        view.findViewById<TextView>(R.id.settings_version).text =
            "InvestAI version ${BuildConfig.VERSION_NAME}"

        setUpPreferences(view)
        setUpPasswordChange(view)
        setUpAbout(view)
        view.findViewById<MaterialButton>(R.id.settings_reset_button).setOnClickListener {
            confirmReset()
        }
    }

    private fun setUpPreferences(view: View) {
        val nameEdit = view.findViewById<TextInputEditText>(R.id.settings_name_edit)
        val currencyView = view.findViewById<MaterialAutoCompleteTextView>(R.id.settings_currency)
        val hideSwitch = view.findViewById<MaterialSwitch>(R.id.settings_hide_balances)
        val saveButton = view.findViewById<MaterialButton>(R.id.settings_save_button)
        val passwordButton = view.findViewById<MaterialButton>(R.id.settings_password_button)

        saveButton.setOnClickListener {
            viewModel.save(
                nameEdit.text?.toString()?.trim().orEmpty(),
                currencyView.text.toString(),
                hideSwitch.isChecked
            )
        }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            // Save stays off until the stored values load, so defaults can't overwrite them.
            saveButton.isEnabled = state.stored != null && !state.saving
            passwordButton.isEnabled = !state.changingPassword

            val stored = state.stored ?: return@observe
            currencyView.setAdapter(
                ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_list_item_1,
                    AppPreferences.currencySymbols.keys.toList()
                )
            )
            if (!viewModel.formFilled) {
                nameEdit.setText(stored.displayName)
                currencyView.setText(stored.currency, false)
                hideSwitch.isChecked = stored.hideBalances
                viewModel.formFilled = true
            }
        }
    }

    private fun setUpPasswordChange(view: View) {
        val currentInput = view.findViewById<TextInputLayout>(R.id.settings_current_password_input)
        val newInput = view.findViewById<TextInputLayout>(R.id.settings_new_password_input)
        val confirmInput = view.findViewById<TextInputLayout>(R.id.settings_confirm_password_input)
        val currentEdit = view.findViewById<TextInputEditText>(R.id.settings_current_password_edit)
        val newEdit = view.findViewById<TextInputEditText>(R.id.settings_new_password_edit)
        val confirmEdit = view.findViewById<TextInputEditText>(R.id.settings_confirm_password_edit)

        view.findViewById<MaterialButton>(R.id.settings_password_button).setOnClickListener {
            currentInput.error = null
            newInput.error = null
            confirmInput.error = null

            val current = currentEdit.text?.toString().orEmpty()
            val new = newEdit.text?.toString().orEmpty()

            when {
                current.isBlank() -> currentInput.error = "Enter your current password"
                new.length < 6 -> newInput.error = "Use at least 6 characters"
                new != confirmEdit.text?.toString().orEmpty() ->
                    confirmInput.error = getString(R.string.auth_passwords_mismatch)
                else -> viewModel.changePassword(current, new)
            }
        }

        viewModel.event.observe(viewLifecycleOwner) { event ->
            if (event == null) return@observe
            viewModel.eventHandled()
            event.message?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() }
            if (event.wrongPassword) currentInput.error = "Couldn't verify your current password"
            if (event.passwordChanged) {
                currentEdit.text = null
                newEdit.text = null
                confirmEdit.text = null
            }
        }
    }

    private fun setUpAbout(view: View) {
        fun info(buttonId: Int, title: String, message: String) {
            view.findViewById<MaterialButton>(buttonId).setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton("Close", null)
                    .show()
            }
        }

        info(
            R.id.settings_disclaimer_button,
            "Disclaimer",
            "InvestAI is a demo app. All money, payments and trades are simulated. " +
                "Nothing here is financial advice, and market data may be delayed or wrong."
        )
        info(
            R.id.settings_privacy_button,
            "Privacy",
            "Your email, settings, wallet, holdings and SIPs are stored in Supabase. " +
                "Stock symbols and currency codes are sent to Twelve Data to fetch prices."
        )
        info(
            R.id.settings_terms_button,
            "Terms of use",
            "This app is for demonstration only and is provided as is, without warranty. " +
                "Do not rely on it for real investment decisions."
        )
    }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Reset demo data?")
            .setMessage(
                "This deletes all your holdings and SIPs and sets your wallet to " +
                    "${AppPreferences.usd(2500.0)}. It can't be undone."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset") { _, _ -> viewModel.resetDemoData() }
            .show()
    }
}
