package com.example.assignment_investai

import android.os.Bundle
import com.example.assignment_investai.AppPreferences.balance
import com.example.assignment_investai.AppPreferences.money
import com.example.assignment_investai.AppPreferences.signedBalance
import com.example.assignment_investai.AppPreferences.usd
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch
import android.graphics.Color
import android.net.Uri
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.core.view.GravityCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import android.widget.ArrayAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.MaterialAutoCompleteTextView

class MainActivity : AppCompatActivity() {
    private val navController: NavController
        get() = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Status/navigation bar padding for every screen, applied once on the container.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    // ---------------- Navigation ----------------

    // An action only runs from the screen it belongs to, so a double tap can't crash.
    private fun navigate(actionId: Int) {
        if (navController.currentDestination?.getAction(actionId) != null) {
            navController.navigate(actionId)
        }
    }

    fun openDashboard() = navigate(R.id.action_login_to_dashboard)

    fun openLogin() {
        AppPreferences.reset()
        navigate(R.id.action_global_logout)
    }

    private fun goBack() {
        navController.popBackStack()
    }

    fun setupLoginScreen() {
        val modeToggle = findViewById<MaterialButtonToggleGroup>(R.id.auth_mode_toggle)
        val greeting = findViewById<TextView>(R.id.greeting)
        val subtitle = findViewById<TextView>(R.id.subtitle)
        val emailInput = findViewById<TextInputLayout>(R.id.email_input)
        val passwordInput = findViewById<TextInputLayout>(R.id.password_input)
        val confirmPassword = findViewById<TextInputLayout>(R.id.confirm_password_input)
        val emailEdit = findViewById<TextInputEditText>(R.id.email_edit)
        val passwordEdit = findViewById<TextInputEditText>(R.id.password_edit)
        val confirmPasswordEdit = findViewById<TextInputEditText>(R.id.confirm_password_edit)
        val continueButton = findViewById<MaterialButton>(R.id.continue_button)
        val accountPromptLabel = findViewById<TextView>(R.id.account_prompt_label)
        val accountPromptAction = findViewById<TextView>(R.id.account_prompt_action)

        continueButton.setOnClickListener {
            emailInput.error = null
            passwordInput.error = null
            confirmPassword.error = null

            val email = emailEdit.text?.toString()?.trim().orEmpty()
            val password = passwordEdit.text?.toString().orEmpty()
            val registering = modeToggle.checkedButtonId == R.id.register_button

            when {
                email.isBlank() -> {
                    emailInput.error = getString(R.string.auth_email_required)
                    return@setOnClickListener
                }
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                    emailInput.error = getString(R.string.auth_email_invalid)
                    return@setOnClickListener
                }
                password.isBlank() -> {
                    passwordInput.error = getString(R.string.auth_password_required)
                    return@setOnClickListener
                }
                registering && password != confirmPasswordEdit.text?.toString().orEmpty() -> {
                    confirmPassword.error = getString(R.string.auth_passwords_mismatch)
                    return@setOnClickListener
                }
            }

            continueButton.isEnabled = false
            lifecycleScope.launch {
                try {
                    if (registering) {
                        SupabaseClient.client.auth.signUpWith(Email) {
                            this.email = email
                            this.password = password
                        }
                        android.widget.Toast.makeText(
                            this@MainActivity,
                            R.string.auth_account_created,
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    } else {
                        SupabaseClient.client.auth.signInWith(Email) {
                            this.email = email
                            this.password = password
                        }
                        openDashboard()
                    }
                } catch (exception: Exception) {
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        exception.message ?: getString(R.string.auth_failed),
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                } finally {
                    continueButton.isEnabled = true
                }
            }
        }

        accountPromptAction.setOnClickListener {
            modeToggle.check(
                if (modeToggle.checkedButtonId == R.id.login_button) {
                    R.id.register_button
                } else {
                    R.id.login_button
                }
            )
        }

        modeToggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener

            val registering = checkedId == R.id.register_button
            greeting.setText(if (registering) R.string.auth_register_greeting else R.string.auth_greeting)
            subtitle.setText(if (registering) R.string.auth_register_subtitle else R.string.auth_subtitle)
            confirmPassword.visibility = if (registering) View.VISIBLE else View.GONE
            continueButton.setText(if (registering) R.string.auth_create_account else R.string.auth_continue)
            accountPromptLabel.setText(
                if (registering) R.string.auth_already_account else R.string.auth_new_here
            )
            accountPromptAction.setText(
                if (registering) R.string.auth_log_in else R.string.auth_sign_up
            )
        }
    }

    fun bindDashboard() {
        val drawer = findViewById<androidx.drawerlayout.widget.DrawerLayout>(
            R.id.dashboard_drawer
        )
        findViewById<android.widget.ImageButton>(R.id.menu_button).setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }

        findViewById<com.google.android.material.navigation.NavigationView>(
            R.id.navigation_view
        ).setNavigationItemSelectedListener { item ->
            // Close instantly, before any screen change. NavigationView takes over system Back
            // while the drawer is open and only releases it once the drawer reports closed.
            drawer.closeDrawer(GravityCompat.START, false)

            when (item.itemId) {
                R.id.menu_invest -> navigate(R.id.action_dashboard_to_invest)
                R.id.menu_portfolio -> navigate(R.id.action_dashboard_to_portfolio)
                R.id.menu_add_money -> navigate(R.id.action_dashboard_to_wallet)
                R.id.menu_settings -> navigate(R.id.action_dashboard_to_settings)
                R.id.menu_ask_ai -> showMessage("Ask AI selected")

                R.id.menu_logout -> {
                    lifecycleScope.launch {
                        SupabaseClient.client.auth.signOut()
                        openLogin()
                    }
                }
            }
            true
        }

        findViewById<android.widget.TextView>(
            R.id.dashboard_user_email
        ).text = SupabaseClient.client.auth.currentUserOrNull()?.email
            ?: "Your investment overview"

        loadDashboardData()
    }

    private var dashboardJob: Job? = null

    fun cancelDashboardLoading() {
        dashboardJob?.cancel()
    }

    private fun loadDashboardData(){
        val loading = findViewById<android.widget.ProgressBar>(R.id.stocks_loading)
        val errorView = findViewById<android.widget.TextView>(R.id.market_error)

        loading.visibility = android.view.View.VISIBLE
        errorView.visibility = android.view.View.GONE

        dashboardJob = lifecycleScope.launch {
            AppPreferences.ensureLoaded()
            AppPreferences.settings?.displayName?.takeIf { it.isNotBlank() }?.let {
                findViewById<TextView>(R.id.dashboard_user_email).text = it
            }

            // Step 1: wallet and holdings come from Supabase, so show them
            // even when the market data API is unavailable.
            var holdingRows: List<Holding> = emptyList()
            try {
                val walletBalance = PortfolioRepository.getWalletBalance()
                holdingRows = PortfolioRepository.getHoldings()

                findViewById<android.widget.TextView>(R.id.wallet_balance).text = balance(walletBalance)
                findViewById<android.widget.TextView>(R.id.available_cash).text = balance(walletBalance)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                errorView.text = exception.message ?: "Could not load your wallet."
                errorView.visibility = android.view.View.VISIBLE
            }

            val holdings: Map<String, Double> = holdingRows
                .groupBy { it.stockSymbol }
                .mapValues { (_, rows) -> rows.sumOf { it.quantity } }

            // Step 2: live prices from Twelve Data.
            try {
                val quotes = withContext(Dispatchers.IO){
                    val results = mutableListOf<StockQuote>()
                    results += MarketDataApi.quote("AAPL", "Apple Inc.")
                    results += MarketDataApi.quote("MSFT", "Microsoft Inc.")
                    results += MarketDataApi.quote("NVDA", "NVIDIA")
                    results += MarketDataApi.quote("AMZN", "Amazon")
                    results
                }
                displayQuotas(quotes)

                val portfolioValue = quotes.sumOf {
                    (holdings[it.symbol] ?: 0.0) * it.price
                }

                val dayGainLoss = quotes.sumOf {
                    val quantity = holdings[it.symbol] ?: 0.0
                    val previousPrice = it.price / (1 + it.changePercent / 100)
                    quantity * (it.price - previousPrice)
                }

                findViewById<android.widget.TextView>(R.id.portfolio_value).text = balance(portfolioValue)
                findViewById<android.widget.TextView>(R.id.day_gain_loss).text = "Today: ${signedBalance(dayGainLoss)}"

            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // Fall back to what the user paid, since live prices are unavailable.
                val costBasis = holdingRows.sumOf { it.quantity * it.purchasePrice }
                findViewById<android.widget.TextView>(R.id.portfolio_value).text = balance(costBasis)
                findViewById<android.widget.TextView>(R.id.day_gain_loss).text = "Live prices unavailable"

                // Don't show the raw API message; it can contain the API key.
                errorView.text = "Live market prices are unavailable right now (the daily API limit may " +
                    "have been reached). Your portfolio is shown at purchase cost."
                errorView.visibility = android.view.View.VISIBLE
            } finally {
                loading.visibility = android.view.View.GONE
            }
        }
    }

    private fun displayQuotas(quotes: List<StockQuote>) {
        val container = findViewById<LinearLayout>(
            R.id.top_stocks_container
        )

        container.removeAllViews()

        quotes.forEach { quote ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_stock, container, false)

            row.findViewById<android.widget.TextView>(R.id.stock_symbol).text = quote.symbol
            row.findViewById<android.widget.TextView>(R.id.stock_name).text = quote.name
            row.findViewById<android.widget.TextView>(R.id.stock_price).text = money(quote.price)

            val changeView = row.findViewById<android.widget.TextView>(R.id.stock_change)

            changeView.text = String.format(
                Locale.US,
                "%+.2f%%",
                quote.changePercent
            )

            changeView.setTextColor(
                if (quote.changePercent >= 0) {
                    Color.rgb(8, 115, 92)
                } else {
                    Color.rgb(190, 55, 55)
                }
            )

            container.addView(row)

        }
    }



    // ---------------- Invest screen ----------------

    private var investWallet = 0.0
    private var ownedQuantities: Map<String, Double> = emptyMap()

    private val knownStockNames = mapOf(
        "AAPL" to "Apple Inc.",
        "MSFT" to "Microsoft Inc.",
        "NVDA" to "NVIDIA",
        "AMZN" to "Amazon"
    )

    fun bindInvest() {
        findViewById<android.widget.ImageButton>(R.id.invest_back_button).setOnClickListener {
            goBack()
        }

        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.invest_mode_toggle)
        val sectionBuy = findViewById<View>(R.id.section_buy)
        val sectionSell = findViewById<View>(R.id.section_sell)
        val sectionSip = findViewById<View>(R.id.section_sip)

        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            sectionBuy.visibility = if (checkedId == R.id.mode_buy) View.VISIBLE else View.GONE
            sectionSell.visibility = if (checkedId == R.id.mode_sell) View.VISIBLE else View.GONE
            sectionSip.visibility = if (checkedId == R.id.mode_sip) View.VISIBLE else View.GONE
        }
        toggle.check(R.id.mode_buy)

        setupBuySection()
        setupSellSection()
        setupSipSection()
        refreshInvestData()
    }

    private fun refreshInvestData() {
        lifecycleScope.launch {
            try {
                AppPreferences.ensureLoaded()
                investWallet = PortfolioRepository.getWalletBalance()
                ownedQuantities = PortfolioRepository.getHoldings()
                    .groupBy { it.stockSymbol }
                    .mapValues { (_, rows) -> rows.sumOf { it.quantity } }

                findViewById<TextView>(R.id.invest_wallet).text =
                    "Wallet balance: ${balance(investWallet)}"

                val dropdown = findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown)
                dropdown.setAdapter(
                    ArrayAdapter(
                        this@MainActivity,
                        android.R.layout.simple_list_item_1,
                        ownedQuantities.keys.sorted()
                    )
                )
                if (dropdown.text.toString() !in ownedQuantities) dropdown.setText("", false)
                updateSellHint()

                refreshSips()
            } catch (exception: Exception) {
                showMessage(exception.message ?: "Could not load your data.")
            }
        }
    }

    private fun updateSellHint() {
        val symbol = findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown).text.toString()
        val hint = findViewById<TextView>(R.id.sell_owned_hint)
        hint.text = when {
            ownedQuantities.isEmpty() -> "You don't own any stocks yet"
            symbol in ownedQuantities -> "You own ${formatQuantity(ownedQuantities.getValue(symbol))} shares of $symbol"
            else -> "Select a stock to see how many shares you own"
        }
    }

    private fun setupBuySection() {
        val symbolInput = findViewById<TextInputLayout>(R.id.buy_symbol_input)
        val quantityInput = findViewById<TextInputLayout>(R.id.buy_quantity_input)
        val symbolEdit = findViewById<TextInputEditText>(R.id.buy_symbol_edit)
        val quantityEdit = findViewById<TextInputEditText>(R.id.buy_quantity_edit)

        findViewById<MaterialButton>(R.id.buy_button).setOnClickListener {
            symbolInput.error = null
            quantityInput.error = null

            val symbol = symbolEdit.text?.toString()?.trim()?.uppercase().orEmpty()
            val quantity = quantityEdit.text?.toString()?.toDoubleOrNull()

            if (symbol.isBlank()) {
                symbolInput.error = "Enter a stock symbol"
                return@setOnClickListener
            }
            if (quantity == null || quantity <= 0) {
                quantityInput.error = "Enter a valid quantity"
                return@setOnClickListener
            }

            confirmTrade(isBuy = true, symbol = symbol, quantity = quantity) {
                quantityEdit.text = null
            }
        }
    }

    private fun setupSellSection() {
        val dropdown = findViewById<MaterialAutoCompleteTextView>(R.id.sell_symbol_dropdown)
        val symbolInput = findViewById<TextInputLayout>(R.id.sell_symbol_input)
        val quantityInput = findViewById<TextInputLayout>(R.id.sell_quantity_input)
        val quantityEdit = findViewById<TextInputEditText>(R.id.sell_quantity_edit)

        dropdown.setOnItemClickListener { _, _, _, _ -> updateSellHint() }

        findViewById<MaterialButton>(R.id.sell_button).setOnClickListener {
            symbolInput.error = null
            quantityInput.error = null

            val symbol = dropdown.text.toString().trim()
            val quantity = quantityEdit.text?.toString()?.toDoubleOrNull()
            val owned = ownedQuantities[symbol]

            if (owned == null) {
                symbolInput.error = "Choose a stock you own"
                return@setOnClickListener
            }
            if (quantity == null || quantity <= 0) {
                quantityInput.error = "Enter a valid quantity"
                return@setOnClickListener
            }
            if (quantity > owned) {
                quantityInput.error = "You only own ${formatQuantity(owned)}"
                return@setOnClickListener
            }

            confirmTrade(isBuy = false, symbol = symbol, quantity = quantity) {
                quantityEdit.text = null
            }
        }
    }

    // Fetches the live price, shows the mock payment dialog, then runs the trade.
    private fun confirmTrade(isBuy: Boolean, symbol: String, quantity: Double, onDone: () -> Unit) {
        lifecycleScope.launch {
            try {
                val name = knownStockNames[symbol] ?: symbol
                val quote = withContext(Dispatchers.IO) { MarketDataApi.quote(symbol, name) }
                val total = quantity * quote.price

                if (isBuy && total > investWallet) {
                    showMessage(
                        "Insufficient wallet balance for this ${usd(total)} purchase."
                    )
                    return@launch
                }

                val action = if (isBuy) "Buy" else "Sell"
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setTitle("Confirm $action")
                    .setMessage(
                        "$action ${formatQuantity(quantity)} x $symbol at ${usd(quote.price)}\n" +
                            "Total: ${usd(total)}\n\n" +
                            if (isBuy) "This is a mock payment from your wallet."
                            else "This is a mock sale; proceeds go to your wallet."
                    )
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton(if (isBuy) "Pay ${usd(total)}" else "Sell") { _, _ ->
                        executeTrade(isBuy, symbol, quote.name, quantity, quote.price, onDone)
                    }
                    .show()
            } catch (exception: UnknownSymbolException) {
                showMessage("Couldn't find a price for $symbol. Check the symbol.")
            } catch (exception: Exception) {
                showMessage(exception.message ?: "Could not fetch the price.")
            }
        }
    }

    private fun executeTrade(
        isBuy: Boolean,
        symbol: String,
        name: String,
        quantity: Double,
        price: Double,
        onDone: () -> Unit
    ) {
        lifecycleScope.launch {
            try {
                if (isBuy) {
                    val userName = AppPreferences.settings?.displayName?.takeIf { it.isNotBlank() }
                        ?: SupabaseClient.client.auth.currentUserOrNull()?.email ?: "User"
                    PortfolioRepository.buyStock(symbol, name, quantity, price, userName)
                    showMessage("Bought ${formatQuantity(quantity)} x $symbol")
                } else {
                    PortfolioRepository.sellStock(symbol, quantity, price)
                    showMessage("Sold ${formatQuantity(quantity)} x $symbol")
                }
                onDone()
                refreshInvestData()
            } catch (exception: Exception) {
                showMessage(exception.message ?: "Transaction failed.")
            }
        }
    }

    private fun setupSipSection() {
        val symbolInput = findViewById<TextInputLayout>(R.id.sip_symbol_input)
        val amountInput = findViewById<TextInputLayout>(R.id.sip_amount_input)
        val stepUpInput = findViewById<TextInputLayout>(R.id.sip_step_up_input)
        val symbolEdit = findViewById<TextInputEditText>(R.id.sip_symbol_edit)
        val amountEdit = findViewById<TextInputEditText>(R.id.sip_amount_edit)
        val stepUpEdit = findViewById<TextInputEditText>(R.id.sip_step_up_edit)
        val stepUpSwitch = findViewById<MaterialSwitch>(R.id.sip_step_up_switch)

        val durationInput = findViewById<TextInputLayout>(R.id.sip_duration_input)
        val durationEdit = findViewById<TextInputEditText>(R.id.sip_duration_edit)
        val durationUnit = findViewById<MaterialButtonToggleGroup>(R.id.sip_duration_unit)
        durationUnit.check(R.id.sip_unit_months)

        stepUpSwitch.setOnCheckedChangeListener { _, checked ->
            stepUpInput.visibility = if (checked) View.VISIBLE else View.GONE
        }

        findViewById<MaterialButton>(R.id.sip_button).setOnClickListener {
            symbolInput.error = null
            amountInput.error = null
            stepUpInput.error = null
            durationInput.error = null

            val inYears = durationUnit.checkedButtonId == R.id.sip_unit_years
            val duration = durationEdit.text?.toString()?.toIntOrNull()
            val months = duration?.let { it.toLong() * if (inYears) 12 else 1 }

            val symbol = symbolEdit.text?.toString()?.trim()?.uppercase().orEmpty()
            val amount = amountEdit.text?.toString()?.toDoubleOrNull()
            val stepUp = if (stepUpSwitch.isChecked) {
                stepUpEdit.text?.toString()?.toDoubleOrNull()
            } else {
                0.0
            }

            if (symbol.isBlank()) {
                symbolInput.error = "Enter a stock symbol"
                return@setOnClickListener
            }
            if (amount == null || amount <= 0) {
                amountInput.error = "Enter a valid monthly amount"
                return@setOnClickListener
            }
            if (stepUp == null || stepUp < 0 || stepUp > 100) {
                stepUpInput.error = "Enter a percentage between 0 and 100"
                return@setOnClickListener
            }
            if (months == null || months < 1 || months > 480) {
                durationInput.error =
                    if (inYears) "Enter 1 to 40 years" else "Enter 1 to 480 months"
                return@setOnClickListener
            }

            lifecycleScope.launch {
                try {
                    PortfolioRepository.createSip(
                        symbol,
                        knownStockNames[symbol] ?: symbol,
                        amount,
                        stepUp,
                        months.toInt()
                    )
                    showMessage("SIP started for $symbol")
                    symbolEdit.text = null
                    amountEdit.text = null
                    stepUpEdit.text = null
                    durationEdit.text = null
                    stepUpSwitch.isChecked = false
                    refreshSips()
                } catch (exception: Exception) {
                    showMessage(exception.message ?: "Could not start the SIP.")
                }
            }
        }
    }

    private suspend fun refreshSips() {
        val container = findViewById<LinearLayout>(R.id.sip_list_container)
        val emptyView = findViewById<TextView>(R.id.sip_empty)
        val sips = PortfolioRepository.getActiveSips()

        container.removeAllViews()
        emptyView.visibility = if (sips.isEmpty()) View.VISIBLE else View.GONE

        sips.forEach { sip ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_sip, container, false)

            row.findViewById<TextView>(R.id.sip_title).text =
                "${sip.stockSymbol} · ${usd(sip.monthlyAmount)} / month"

            val stepUpText = if (sip.stepUpPercent > 0) {
                "Step-up +${formatQuantity(sip.stepUpPercent)}% yearly"
            } else {
                "Regular SIP"
            }
            row.findViewById<TextView>(R.id.sip_detail).text =
                "$stepUpText · ${describeSipTerm(sip)}"

            row.findViewById<MaterialButton>(R.id.sip_cancel_button).setOnClickListener {
                confirmStopSip(sip)
            }

            container.addView(row)
        }
    }

    // Duration, end date and planned total; SIPs without a duration run until stopped.
    private fun describeSipTerm(sip: Sip): String {
        val months = sip.durationMonths
            ?: return "Until stopped\nNext: ${formatPurchaseDate(sip.nextRunDate)}"

        val length = if (months % 12 == 0) {
            "${months / 12} ${if (months == 12) "year" else "years"}"
        } else {
            "$months ${if (months == 1) "month" else "months"}"
        }
        // The first installment is a month after the start, so the last is N months after it.
        val end = java.time.LocalDate.parse(sip.startDate).plusMonths(months.toLong())
        // Step-up raises the monthly amount once every 12 installments.
        val total = (0 until months).sumOf {
            sip.monthlyAmount * Math.pow(1 + sip.stepUpPercent / 100, (it / 12).toDouble())
        }

        return "$length\nNext: ${formatPurchaseDate(sip.nextRunDate)} · " +
            "Ends: ${formatPurchaseDate(end.toString())}\nPlanned total: ${usd(total)}"
    }

    private fun confirmStopSip(sip: Sip) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Stop this SIP?")
            .setMessage(
                "${sip.stockSymbol} at ${usd(sip.monthlyAmount)} per month will be stopped. " +
                    "Shares you already own are not affected."
            )
            .setNegativeButton("Keep it", null)
            .setPositiveButton("Stop SIP") { _, _ ->
                lifecycleScope.launch {
                    try {
                        PortfolioRepository.cancelSip(sip.id)
                        showMessage("SIP stopped")
                        refreshSips()
                    } catch (exception: Exception) {
                        showMessage("Could not stop the SIP.")
                    }
                }
            }
            .show()
    }

    // ---------------- Settings screen ----------------

    fun bindSettings() {
        findViewById<android.widget.ImageButton>(R.id.settings_back_button).setOnClickListener {
            goBack()
        }

        val email = SupabaseClient.client.auth.currentUserOrNull()?.email.orEmpty()
        findViewById<TextView>(R.id.settings_email).text = email
        findViewById<TextView>(R.id.settings_version).text = "InvestAI version ${BuildConfig.VERSION_NAME}"

        val nameEdit = findViewById<TextInputEditText>(R.id.settings_name_edit)
        val currencyView = findViewById<MaterialAutoCompleteTextView>(R.id.settings_currency)
        val hideSwitch = findViewById<MaterialSwitch>(R.id.settings_hide_balances)
        val saveButton = findViewById<MaterialButton>(R.id.settings_save_button)

        currencyView.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, AppPreferences.currencySymbols.keys.toList())
        )

        // Save stays disabled until the stored values load, so defaults can't overwrite them.
        lifecycleScope.launch {
            AppPreferences.ensureLoaded()
            val current = AppPreferences.settings
            if (current == null) {
                showMessage("Could not load your settings.")
                return@launch
            }
            nameEdit.setText(current.displayName)
            currencyView.setText(current.currency, false)
            hideSwitch.isChecked = current.hideBalances
            saveButton.isEnabled = true
        }

        saveButton.setOnClickListener {
            saveButton.isEnabled = false
            lifecycleScope.launch {
                try {
                    val saved = PortfolioRepository.saveSettings(
                        nameEdit.text?.toString()?.trim().orEmpty(),
                        currencyView.text.toString(),
                        hideSwitch.isChecked
                    )
                    AppPreferences.settings = saved
                    if (AppPreferences.applyCurrency(saved.currency)) {
                        showMessage("Settings saved")
                    } else {
                        showMessage("Saved, but the exchange rate is unavailable. Showing USD for now.")
                    }
                } catch (exception: Exception) {
                    showMessage("Could not save your settings.")
                } finally {
                    saveButton.isEnabled = true
                }
            }
        }

        setupPasswordChange(email)

        findViewById<MaterialButton>(R.id.settings_reset_button).setOnClickListener {
            confirmReset()
        }

        findViewById<MaterialButton>(R.id.settings_disclaimer_button).setOnClickListener {
            showInfo(
                "Disclaimer",
                "InvestAI is a demo app. All money, payments and trades are simulated. " +
                    "Nothing here is financial advice, and market data may be delayed or wrong."
            )
        }
        findViewById<MaterialButton>(R.id.settings_privacy_button).setOnClickListener {
            showInfo(
                "Privacy",
                "Your email, settings, wallet, holdings and SIPs are stored in Supabase. " +
                    "Stock symbols and currency codes are sent to Twelve Data to fetch prices."
            )
        }
        findViewById<MaterialButton>(R.id.settings_terms_button).setOnClickListener {
            showInfo(
                "Terms of use",
                "This app is for demonstration only and is provided as is, without warranty. " +
                    "Do not rely on it for real investment decisions."
            )
        }
    }

    private fun setupPasswordChange(email: String) {
        val currentInput = findViewById<TextInputLayout>(R.id.settings_current_password_input)
        val newInput = findViewById<TextInputLayout>(R.id.settings_new_password_input)
        val confirmInput = findViewById<TextInputLayout>(R.id.settings_confirm_password_input)
        val currentEdit = findViewById<TextInputEditText>(R.id.settings_current_password_edit)
        val newEdit = findViewById<TextInputEditText>(R.id.settings_new_password_edit)
        val confirmEdit = findViewById<TextInputEditText>(R.id.settings_confirm_password_edit)
        val button = findViewById<MaterialButton>(R.id.settings_password_button)

        button.setOnClickListener {
            currentInput.error = null
            newInput.error = null
            confirmInput.error = null

            val current = currentEdit.text?.toString().orEmpty()
            val new = newEdit.text?.toString().orEmpty()

            if (current.isBlank()) {
                currentInput.error = "Enter your current password"
                return@setOnClickListener
            }
            if (new.length < 6) {
                newInput.error = "Use at least 6 characters"
                return@setOnClickListener
            }
            if (new != confirmEdit.text?.toString().orEmpty()) {
                confirmInput.error = getString(R.string.auth_passwords_mismatch)
                return@setOnClickListener
            }

            button.isEnabled = false
            lifecycleScope.launch {
                try {
                    // Signing in again proves the person holding the phone knows the password.
                    try {
                        SupabaseClient.client.auth.signInWith(Email) {
                            this.email = email
                            this.password = current
                        }
                    } catch (exception: Exception) {
                        currentInput.error = "Couldn't verify your current password"
                        return@launch
                    }
                    SupabaseClient.client.auth.updateUser { password = new }
                    currentEdit.text = null
                    newEdit.text = null
                    confirmEdit.text = null
                    showMessage("Password changed")
                } catch (exception: Exception) {
                    showMessage("Could not change the password. Try a different one.")
                } finally {
                    button.isEnabled = true
                }
            }
        }
    }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Reset demo data?")
            .setMessage(
                "This deletes all your holdings and SIPs and sets your wallet to ${usd(2500.0)}. " +
                    "It can't be undone."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset") { _, _ ->
                lifecycleScope.launch {
                    try {
                        PortfolioRepository.resetDemoData()
                        showMessage("Demo data reset")
                    } catch (exception: Exception) {
                        showMessage("Could not reset your data.")
                    }
                }
            }
            .show()
    }

    private fun showInfo(title: String, message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showMessage(message: String) {
        android.widget.Toast.makeText(
            this,
            message,
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

}