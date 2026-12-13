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
            Toast.makeText(requireContext(), event.message.resolve(requireContext()), Toast.LENGTH_SHORT).show()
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

            symbolInput.error = if (symbol.isBlank()) getString(R.string.invest_error_symbol) else null
            quantityInput.error =
                if (quantity == null || quantity <= 0) getString(R.string.invest_error_quantity) else null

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

            symbolInput.error = if (owned == null) getString(R.string.invest_error_not_owned) else null
            quantityInput.error = when {
                owned == null -> null
                quantity == null || quantity <= 0 -> getString(R.string.invest_error_quantity)
                quantity > owned -> getString(R.string.invest_error_over_owned, formatQuantity(owned))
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
                symbol.isBlank() -> symbolInput.error = getString(R.string.invest_error_symbol)
                amount == null || amount <= 0 -> amountInput.error = getString(R.string.sip_error_amount)
                stepUp == null || stepUp < 0 || stepUp > 100 ->
                    stepUpInput.error = getString(R.string.sip_error_step_up)
                months == null || months < 1 || months > 480 ->
                    durationInput.error = if (inYears) getString(R.string.sip_error_years) else getString(R.string.sip_error_months)
                else -> viewModel.createSip(symbol, amount, stepUp, months.toInt())
            }
        }
    }

    private fun render(view: View, state: InvestState) {
        val balance = state.walletBalance?.let { AppPreferences.balance(it) } ?: "--"
        view.findViewById<TextView>(R.id.invest_wallet).text = getString(R.string.invest_wallet_balance, balance)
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
            owned.isEmpty() -> getString(R.string.invest_none_owned)
            shares != null -> getString(R.string.invest_owned, resources.shareCount(shares), symbol)
            else -> getString(R.string.invest_select_stock)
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
        val action = getString(if (trade.isBuy) R.string.common_buy else R.string.common_sell)
        val note = getString(
            if (trade.isBuy) R.string.invest_buy_note else R.string.invest_sell_note
        )
        val total = AppPreferences.usd(trade.total)
        val message = getString(
            R.string.invest_confirm_message, action, formatQuantity(trade.quantity),
            trade.symbol, AppPreferences.usd(trade.price), total, note
        )

        tradeDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.invest_confirm_title, action))
            .setMessage(message)
            .setNegativeButton(R.string.common_cancel) { _, _ -> viewModel.cancelTrade() }
            .setPositiveButton(
                if (trade.isBuy) getString(R.string.common_pay, total)
                else getString(R.string.common_sell)
            ) { _, _ -> viewModel.execute(trade) }
            .setOnCancelListener { viewModel.cancelTrade() }
            .show()
    }

    private fun confirmStopSip(sip: Sip) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.sip_stop_title)
            .setMessage(
                getString(
                    R.string.sip_stop_message, sip.stockSymbol,
                    AppPreferences.usd(sip.monthlyAmount)
                )
            )
            .setNegativeButton(R.string.sip_keep, null)
            .setPositiveButton(R.string.sip_stop) { _, _ -> viewModel.stopSip(sip) }
            .show()
    }

    private fun TextInputEditText.typed(): String = text?.toString()?.trim().orEmpty()

    override fun onDestroyView() {
        tradeDialog?.dismiss()
        tradeDialog = null
        super.onDestroyView()
    }
}
