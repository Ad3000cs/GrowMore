package com.example.assignment_investai

import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

// Buy, sell and SIP forms. Checks what was typed and hands the work to InvestViewModel.
class InvestFragment : ScreenFragment(R.layout.invest) {
    private val viewModel: InvestViewModel by viewModels()
    private var tradeDialog: AlertDialog? = null

    override fun bind(view: View) {
        view.findViewById<ImageButton>(R.id.invest_back_button).setOnClickListener {
            findNavController().popBackStack()
        }
        setUpTabs(view)
        setUpBuy(view)
        setUpSell(view)
        setUpSip(view)

        val sips = SipAdapter(::confirmStopSip)
        view.findViewById<RecyclerView>(R.id.sip_list).adapter = sips

        viewModel.state.observe(viewLifecycleOwner) { state ->
            render(view, state)
            sips.submitList(state.sips)
        }
        viewModel.pendingTrade.observe(viewLifecycleOwner) { trade ->
            // Also brings the dialog back after a rotation.
            if (trade != null && tradeDialog?.isShowing != true) showTradeDialog(trade)
        }
        viewModel.event.observe(viewLifecycleOwner) { event ->
            if (event == null) return@observe
            viewModel.eventHandled()
            Toast.makeText(requireContext(), event.message, Toast.LENGTH_SHORT).show()
            event.clear?.let { clearForm(view, it) }
        }
    }

    private fun setUpTabs(view: View) {
        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.invest_mode_toggle)
        val buy = view.findViewById<View>(R.id.section_buy)
        val sell = view.findViewById<View>(R.id.section_sell)
        val sip = view.findViewById<View>(R.id.section_sip)

        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            buy.isVisible = checkedId == R.id.mode_buy
            sell.isVisible = checkedId == R.id.mode_sell
            sip.isVisible = checkedId == R.id.mode_sip
        }
        toggle.check(R.id.mode_buy)
    }

    private fun setUpBuy(view: View) {
        val symbolInput = view.findViewById<TextInputLayout>(R.id.buy_symbol_input)
        val quantityInput = view.findViewById<TextInputLayout>(R.id.buy_quantity_input)
        val symbolEdit = view.findViewById<TextInputEditText>(R.id.buy_symbol_edit)
        val quantityEdit = view.findViewById<TextInputEditText>(R.id.buy_quantity_edit)

        view.findViewById<MaterialButton>(R.id.buy_button).setOnClickListener {
            val symbol = symbolEdit.typed().uppercase()
            val quantity = quantityEdit.typed().toDoubleOrNull()

            symbolInput.error = if (symbol.isBlank()) "Enter a stock symbol" else null
            quantityInput.error =
                if (quantity == null || quantity <= 0) "Enter a valid quantity" else null

            if (symbol.isNotBlank() && quantity != null && quantity > 0) {
                viewModel.quoteTrade(isBuy = true, symbol = symbol, quantity = quantity)
            }
        }
    }

    private fun setUpSell(view: View) {
        val dropdown = view.findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown)
        val symbolInput = view.findViewById<TextInputLayout>(R.id.sell_symbol_input)
        val quantityInput = view.findViewById<TextInputLayout>(R.id.sell_quantity_input)
        val quantityEdit = view.findViewById<TextInputEditText>(R.id.sell_quantity_edit)

        dropdown.setOnItemClickListener { _, _, _, _ ->
            showOwnedHint(view, viewModel.state.value?.owned.orEmpty())
        }

        view.findViewById<MaterialButton>(R.id.sell_button).setOnClickListener {
            val symbol = dropdown.text.toString().trim()
            val quantity = quantityEdit.typed().toDoubleOrNull()
            val owned = viewModel.state.value?.owned?.get(symbol)

            symbolInput.error = if (owned == null) "Choose a stock you own" else null
            quantityInput.error = when {
                owned == null -> null
                quantity == null || quantity <= 0 -> "Enter a valid quantity"
                quantity > owned -> "You only own ${formatQuantity(owned)}"
                else -> null
            }

            if (owned != null && quantity != null && quantity > 0 && quantity <= owned) {
                viewModel.quoteTrade(isBuy = false, symbol = symbol, quantity = quantity)
            }
        }
    }

    private fun setUpSip(view: View) {
        val symbolInput = view.findViewById<TextInputLayout>(R.id.sip_symbol_input)
        val amountInput = view.findViewById<TextInputLayout>(R.id.sip_amount_input)
        val stepUpInput = view.findViewById<TextInputLayout>(R.id.sip_step_up_input)
        val durationInput = view.findViewById<TextInputLayout>(R.id.sip_duration_input)
        val symbolEdit = view.findViewById<TextInputEditText>(R.id.sip_symbol_edit)
        val amountEdit = view.findViewById<TextInputEditText>(R.id.sip_amount_edit)
        val stepUpEdit = view.findViewById<TextInputEditText>(R.id.sip_step_up_edit)
        val durationEdit = view.findViewById<TextInputEditText>(R.id.sip_duration_edit)
        val stepUpSwitch = view.findViewById<MaterialSwitch>(R.id.sip_step_up_switch)
        val durationUnit = view.findViewById<MaterialButtonToggleGroup>(R.id.sip_duration_unit)
        durationUnit.check(R.id.sip_unit_months)

        stepUpSwitch.setOnCheckedChangeListener { _, checked -> stepUpInput.isVisible = checked }

        view.findViewById<MaterialButton>(R.id.sip_button).setOnClickListener {
            symbolInput.error = null
            amountInput.error = null
            stepUpInput.error = null
            durationInput.error = null

            val symbol = symbolEdit.typed().uppercase()
            val amount = amountEdit.typed().toDoubleOrNull()
            val stepUp = if (stepUpSwitch.isChecked) stepUpEdit.typed().toDoubleOrNull() else 0.0
            val inYears = durationUnit.checkedButtonId == R.id.sip_unit_years
            val months = durationEdit.typed().toIntOrNull()?.let { it * if (inYears) 12L else 1L }

            when {
                symbol.isBlank() -> symbolInput.error = "Enter a stock symbol"
                amount == null || amount <= 0 -> amountInput.error = "Enter a valid monthly amount"
                stepUp == null || stepUp < 0 || stepUp > 100 ->
                    stepUpInput.error = "Enter a percentage between 0 and 100"
                months == null || months < 1 || months > 480 ->
                    durationInput.error = if (inYears) "Enter 1 to 40 years" else "Enter 1 to 480 months"
                else -> viewModel.createSip(symbol, amount, stepUp, months.toInt())
            }
        }
    }

    private fun render(view: View, state: InvestState) {
        val balance = state.walletBalance?.let { AppPreferences.balance(it) } ?: "--"
        view.findViewById<TextView>(R.id.invest_wallet).text = "Wallet balance: $balance"
        view.findViewById<View>(R.id.buy_button).isEnabled = !state.busy
        view.findViewById<View>(R.id.sell_button).isEnabled = !state.busy
        view.findViewById<View>(R.id.sip_button).isEnabled = !state.busy
        view.findViewById<View>(R.id.sip_empty).isVisible = state.loaded && state.sips.isEmpty()

        // Before loading, "nothing owned" isn't known yet, so leave the sell form alone.
        if (!state.loaded) return
        val dropdown = view.findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown)
        dropdown.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, state.owned.keys.sorted())
        )
        if (dropdown.text.toString() !in state.owned) dropdown.setText("", false)
        showOwnedHint(view, state.owned)
    }

    private fun showOwnedHint(view: View, owned: Map<String, Double>) {
        val symbol = view.findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown)
            .text.toString()
        val shares = owned[symbol]
        view.findViewById<TextView>(R.id.sell_owned_hint).text = when {
            owned.isEmpty() -> "You don't own any stocks yet"
            shares != null -> "You own ${formatQuantity(shares)} shares of $symbol"
            else -> "Select a stock to see how many shares you own"
        }
    }

    private fun clearForm(view: View, form: InvestForm) {
        fun clear(vararg ids: Int) =
            ids.forEach { view.findViewById<TextInputEditText>(it).text = null }

        when (form) {
            InvestForm.BUY -> clear(R.id.buy_quantity_edit)
            InvestForm.SELL -> clear(R.id.sell_quantity_edit)
            InvestForm.SIP -> {
                clear(
                    R.id.sip_symbol_edit, R.id.sip_amount_edit,
                    R.id.sip_step_up_edit, R.id.sip_duration_edit
                )
                view.findViewById<MaterialSwitch>(R.id.sip_step_up_switch).isChecked = false
            }
        }
    }

    // The mock payment step.
    private fun showTradeDialog(trade: PendingTrade) {
        val action = if (trade.isBuy) "Buy" else "Sell"
        val note = if (trade.isBuy) {
            "This is a mock payment from your wallet."
        } else {
            "This is a mock sale; proceeds go to your wallet."
        }
        val total = AppPreferences.usd(trade.total)

        tradeDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Confirm $action")
            .setMessage(
                "$action ${formatQuantity(trade.quantity)} x ${trade.symbol} at " +
                    "${AppPreferences.usd(trade.price)}\nTotal: $total\n\n$note"
            )
            .setNegativeButton("Cancel") { _, _ -> viewModel.cancelTrade() }
            .setPositiveButton(if (trade.isBuy) "Pay $total" else "Sell") { _, _ ->
                viewModel.execute(trade)
            }
            .setOnCancelListener { viewModel.cancelTrade() }
            .show()
    }

    private fun confirmStopSip(sip: Sip) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Stop this SIP?")
            .setMessage(
                "${sip.stockSymbol} at ${AppPreferences.usd(sip.monthlyAmount)} per month will be " +
                    "stopped. Shares you already own are not affected."
            )
            .setNegativeButton("Keep it", null)
            .setPositiveButton("Stop SIP") { _, _ -> viewModel.stopSip(sip) }
            .show()
    }

    private fun TextInputEditText.typed(): String = text?.toString()?.trim().orEmpty()

    override fun onDestroyView() {
        tradeDialog?.dismiss()
        tradeDialog = null
        super.onDestroyView()
    }
}
