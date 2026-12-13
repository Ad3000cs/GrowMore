package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.navigation.NavigationView

class DashboardFragment : ScreenFragment(R.layout.dashboard) {
    private val viewModel: DashboardViewModel by viewModels()
    private var closeDrawerOnBack: OnBackPressedCallback? = null

    override fun bind(view: View) {
        setUpMenu(view)

        val stocks = StockAdapter()
        view.findViewById<RecyclerView>(R.id.top_stocks_list).adapter = stocks

        viewModel.state.observe(viewLifecycleOwner) { state -> render(view, state, stocks) }
        viewModel.notice.observe(viewLifecycleOwner) { notice ->
            if (notice == null) return@observe
            Toast.makeText(requireContext(), notice.resolve(requireContext()), Toast.LENGTH_LONG).show()
            viewModel.noticeShown()
        }
        viewModel.loggedOut.observe(viewLifecycleOwner) { loggedOut ->
            if (loggedOut) host.openLogin()
        }
        viewModel.refreshIfStale()
    }

    private fun render(view: View, state: DashboardState, stocks: StockAdapter) {
        fun text(id: Int, value: String) {
            view.findViewById<TextView>(id).text = value
        }

        val wallet = state.walletBalance?.let { AppPreferences.balance(it) } ?: "--"
        text(R.id.dashboard_user_email, state.name ?: getString(R.string.dashboard_overview))
        text(R.id.wallet_balance, wallet)
        text(R.id.available_cash, wallet)
        text(R.id.portfolio_value, state.portfolioValue?.let { AppPreferences.balance(it) } ?: "--")
        text(
            R.id.day_gain_loss,
            when {
                state.dayChange != null ->
                    getString(R.string.dashboard_today, AppPreferences.signedBalance(state.dayChange))
                state.loading || state.portfolioValue == null -> getString(R.string.dashboard_today, "--")
                else -> getString(R.string.dashboard_prices_missing)
            }
        )

        view.findViewById<View>(R.id.stocks_loading).isVisible = state.loading
        view.findViewById<TextView>(R.id.market_error).apply {
            text = state.message?.resolve(requireContext())
            isVisible = state.message != null
        }
        stocks.submitList(state.stocks)
    }

    private fun setUpMenu(view: View) {
        val drawer = view.findViewById<DrawerLayout>(R.id.dashboard_drawer)
        view.findViewById<ImageButton>(R.id.menu_button).setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }

        view.findViewById<NavigationView>(R.id.navigation_view).setNavigationItemSelectedListener { item ->
            // Close instantly, before any screen change. NavigationView takes over system Back
            // while the drawer is open and only releases it once the drawer reports closed.
            drawer.closeDrawer(GravityCompat.START, false)

            when (item.itemId) {
                R.id.menu_invest -> open(R.id.action_dashboard_to_invest)
                R.id.menu_portfolio -> open(R.id.action_dashboard_to_portfolio)
                R.id.menu_add_money -> open(R.id.action_dashboard_to_wallet)
                R.id.menu_settings -> open(R.id.action_dashboard_to_settings)
                R.id.menu_ask_ai ->
                    Toast.makeText(requireContext(), R.string.dashboard_ask_ai, Toast.LENGTH_SHORT).show()
                R.id.menu_logout -> viewModel.logout()
            }
            true
        }
    }

    private fun open(actionId: Int) {
        val navController = findNavController()
        // Ignores a second tap that arrives after the screen has already changed.
        if (navController.currentDestination?.getAction(actionId) != null) {
            viewModel.markStale()
            navController.navigate(actionId)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // While the menu is open, Back closes it instead of leaving the app. NavigationView
        // already does this on newer Android versions; this covers older ones.
        val drawer = view.findViewById<DrawerLayout>(R.id.dashboard_drawer)
        val callback = requireActivity().onBackPressedDispatcher
            .addCallback(viewLifecycleOwner, enabled = false) {
                drawer.closeDrawer(GravityCompat.START)
            }
        drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                callback.isEnabled = slideOffset > 0
            }
        })
        closeDrawerOnBack = callback
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // A menu left open across a rotation doesn't report a slide.
        val drawer = view?.findViewById<DrawerLayout>(R.id.dashboard_drawer) ?: return
        closeDrawerOnBack?.isEnabled = drawer.isDrawerOpen(GravityCompat.START)
    }

    override fun onDestroyView() {
        closeDrawerOnBack = null
        super.onDestroyView()
    }
}
