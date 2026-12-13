package com.example.assignment_investai

import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

// Shows the wallet and passes the user's actions to WalletViewModel.
class WalletFragment : ScreenFragment(R.layout.wallet) {
    private val viewModel: WalletViewModel by viewModels()

    override fun bind(view: View) {
        val balanceView = view.findViewById<TextView>(R.id.wallet_screen_balance)
        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.wallet_mode_toggle)
        val submit = view.findViewById<MaterialButton>(R.id.wallet_submit_button)
        val quickAmounts = view.findViewById<View>(R.id.wallet_quick_amounts)
        val amountInput = view.findViewById<TextInputLayout>(R.id.wallet_amount_input)
        val amountEdit = view.findViewById<TextInputEditText>(R.id.wallet_amount_edit)

        view.findViewById<ImageButton>(R.id.wallet_back_button).setOnClickListener {
            findNavController().popBackStack()
        }

        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val adding = checkedId == R.id.wallet_mode_add
            submit.setText(if (adding) R.string.wallet_add_money else R.string.wallet_withdraw)
            quickAmounts.visibility = if (adding) View.VISIBLE else View.GONE
            amountInput.error = null
        }
        toggle.check(R.id.wallet_mode_add)

        mapOf(
            R.id.quick_100 to "100",
            R.id.quick_500 to "500",
            R.id.quick_1000 to "1000"
        ).forEach { (buttonId, amount) ->
            view.findViewById<MaterialButton>(buttonId).setOnClickListener {
                amountEdit.setText(amount)
            }
        }

        submit.setOnClickListener {
            val adding = toggle.checkedButtonId == R.id.wallet_mode_add
            val amount = viewModel.parseAmount(amountEdit.text?.toString().orEmpty())
            val error = viewModel.amountError(adding, amount)

            amountInput.error = error?.resolve(requireContext())
            if (error == null && amount != null) confirmTransaction(adding, amount)
        }

        viewModel.balance.observe(viewLifecycleOwner) { balance ->
            balanceView.text = AppPreferences.balance(balance)
        }
        viewModel.event.observe(viewLifecycleOwner) { event ->
            if (event == null) return@observe
            Toast.makeText(requireContext(), event.message.resolve(requireContext()), Toast.LENGTH_SHORT).show()
            if (event.clearAmount) amountEdit.text = null
            viewModel.eventHandled()
        }
    }

    // Stands in for a real payment or bank payout.
    private fun confirmTransaction(adding: Boolean, amount: Double) {
        val formatted = AppPreferences.usd(amount)
        val message = getString(
            if (adding) R.string.wallet_pay_message else R.string.wallet_withdraw_message,
            formatted
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (adding) R.string.wallet_confirm_payment else R.string.wallet_confirm_withdrawal)
            .setMessage(message)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(
                if (adding) getString(R.string.common_pay, formatted)
                else getString(R.string.wallet_withdraw)
            ) { _, _ ->
                viewModel.submit(adding, amount)
            }
            .show()
    }
}
