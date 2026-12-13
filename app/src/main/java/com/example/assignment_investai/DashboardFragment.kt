package com.example.assignment_investai

import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalTime

class DashboardFragment : ScreenFragment(R.layout.dashboard) {
    private val viewModel: DashboardViewModel by viewModels()
    override val reloading: ReloadingViewModel get() = viewModel

    override fun bind(view: View) {
        val stocks = StockAdapter()
        view.findViewById<RecyclerView>(R.id.top_stocks_list).adapter = stocks

        viewModel.state.observe(viewLifecycleOwner) { state -> render(view, state, stocks) }
        viewModel.notice.observe(viewLifecycleOwner) { notice ->
            if (notice == null) return@observe
            Toast.makeText(requireContext(), notice.resolve(requireContext()), Toast.LENGTH_LONG).show()
            viewModel.noticeShown()
        }
        viewModel.refreshIfStale()
    }

    private fun greeting(): Int = when (dayPart(LocalTime.now().hour)) {
        DayPart.MORNING -> R.string.dashboard_good_morning
        DayPart.AFTERNOON -> R.string.dashboard_good_afternoon
        DayPart.EVENING -> R.string.dashboard_good_evening
    }

    private fun render(view: View, state: DashboardState, stocks: StockAdapter) {
        fun text(id: Int, value: String) {
            view.findViewById<TextView>(id).text = value
        }

        val wallet = state.walletBalance?.let { AppPreferences.balance(it) } ?: "--"
        text(R.id.dashboard_greeting, getString(greeting()))
        text(R.id.dashboard_user_email, state.name ?: getString(R.string.dashboard_overview))
        text(R.id.wallet_balance, wallet)
        text(R.id.total_invested, state.totalInvested?.let { AppPreferences.balance(it) } ?: "--")
        text(R.id.portfolio_value, state.portfolioValue?.let { AppPreferences.balance(it) } ?: "--")
        view.findViewById<TextView>(R.id.day_gain_loss).apply {
            text = when {
                state.dayChange != null ->
                    getString(R.string.dashboard_today, arrowBalance(state.dayChange))
                state.loading || state.portfolioValue == null -> getString(R.string.dashboard_today, "--")
                else -> getString(R.string.dashboard_prices_missing)
            }
            // Green for up, red for down, grey when flat or unknown.
            showAsPill(changeColor(state.dayChange ?: 0.0))
        }

        view.findViewById<View>(R.id.stocks_loading).isVisible = state.loading
        view.findViewById<TextView>(R.id.market_error).apply {
            text = state.message?.resolve(requireContext())
            isVisible = state.message != null
        }
        stocks.submitList(state.stocks)
    }
}
