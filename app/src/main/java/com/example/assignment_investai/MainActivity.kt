package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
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
import kotlinx.coroutines.Dispatchers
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

class UnknownSymbolException(symbol: String) : Exception("No market data found for $symbol")

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        setupLoginScreen()
    }

    // Runs after every setContentView(). Android doesn't reliably re-dispatch window insets
    // when the content of an existing window is swapped, so we apply the status/navigation
    // bar padding ourselves. This keeps headers from sliding under the status bar.
    override fun onContentChanged() {
        super.onContentChanged()

        val root = findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) ?: return
        // DrawerLayout ignores its own padding, so pad its main content (first child) instead.
        val target = if (root is androidx.drawerlayout.widget.DrawerLayout) root.getChildAt(0) else root

        ViewCompat.setOnApplyWindowInsetsListener(target) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(target)
    }

    private fun setupLoginScreen() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val modeToggle = findViewById<MaterialButtonToggleGroup>(R.id.auth_mode_toggle)
        val greeting = findViewById<TextView>(R.id.greeting)
        val subtitle = findViewById<TextView>(R.id.subtitle)
        val emailInput = findViewById<TextInputLayout>(R.id.email_input)
        val passwordInput = findViewById<TextInputLayout>(R.id.password_input)
        val confirmPassword = findViewById<TextInputLayout>(R.id.confirm_password_input)
        val emailEdit = findViewById<TextInputEditText>(R.id.email_edit)
        val passwordEdit = findViewById<TextInputEditText>(R.id.password_edit)
        val confirmPasswordEdit = findViewById<TextInputEditText>(R.id.confirm_password_edit)
        val forgotPassword = findViewById<TextView>(R.id.forgot_password)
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
                        showDashboard()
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
            forgotPassword.visibility = if (registering) View.GONE else View.VISIBLE
            continueButton.setText(if (registering) R.string.auth_create_account else R.string.auth_continue)
            accountPromptLabel.setText(
                if (registering) R.string.auth_already_account else R.string.auth_new_here
            )
            accountPromptAction.setText(
                if (registering) R.string.auth_log_in else R.string.auth_sign_up
            )
        }
    }

    private data class StockQuote(
        val symbol: String,
        val name: String,
        val price: Double,
        val changePercent: Double
    )

    private fun showDashboard(){
        setContentView(R.layout.dashboard)

        val drawer = findViewById<androidx.drawerlayout.widget.DrawerLayout>(
            R.id.dashboard_drawer
        )
        findViewById<android.widget.ImageButton>(R.id.menu_button).setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }

        findViewById<com.google.android.material.navigation.NavigationView>(
            R.id.navigation_view
        ).setNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.menu_invest -> showInvest()
                R.id.menu_portfolio -> showPortfolio()
                R.id.menu_add_money -> showWallet()
                R.id.menu_settings -> showMessage("Settings selected")
                R.id.menu_ask_ai -> showMessage("Ask AI selected")

                R.id.menu_logout -> {
                    lifecycleScope.launch {
                        SupabaseClient.client.auth.signOut()
                        showLogin()
                    }
                }
            }
            drawer.closeDrawer(GravityCompat.START)
            true
        }

        findViewById<android.widget.TextView>(
            R.id.dashboard_user_email
        ).text = SupabaseClient.client.auth.currentUserOrNull()?.email
            ?: "Your investment overview"

        loadDashboardData()
    }

    private fun loadDashboardData(){
        val loading = findViewById<android.widget.ProgressBar>(R.id.stocks_loading)
        val errorView = findViewById<android.widget.TextView>(R.id.market_error)

        loading.visibility = android.view.View.VISIBLE
        errorView.visibility = android.view.View.GONE

        lifecycleScope.launch {
            // Step 1: wallet and holdings come from Supabase, so show them
            // even when the market data API is unavailable.
            var holdingRows: List<Holding> = emptyList()
            try {
                val walletBalance = PortfolioRepository.getWalletBalance()
                holdingRows = PortfolioRepository.getHoldings()

                findViewById<android.widget.TextView>(R.id.wallet_balance).text = money(walletBalance)
                findViewById<android.widget.TextView>(R.id.available_cash).text = money(walletBalance)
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
                    results += fetchQuote("AAPL", "Apple Inc.")
                    results += fetchQuote("MSFT", "Microsoft Inc.")
                    results += fetchQuote("NVDA", "NVIDIA")
                    results += fetchQuote("AMZN", "Amazon")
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

                findViewById<android.widget.TextView>(R.id.portfolio_value).text = money(portfolioValue)
                findViewById<android.widget.TextView>(R.id.day_gain_loss).text = String.format(Locale.US, "Today: %s", moneyWithSign(dayGainLoss))

            } catch (exception: Exception) {
                // Fall back to what the user paid, since live prices are unavailable.
                val costBasis = holdingRows.sumOf { it.quantity * it.purchasePrice }
                findViewById<android.widget.TextView>(R.id.portfolio_value).text = money(costBasis)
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

    // Live quote from Twelve Data (https://twelvedata.com/docs/market-data/quote).
    // Costs 1 API credit per call.
    private fun fetchQuote(symbol: String, name: String): StockQuote {
        val url = URL(
            Uri.parse("https://api.twelvedata.com/quote")
                .buildUpon()
                .appendQueryParameter("symbol", symbol)
                .appendQueryParameter("apikey", BuildConfig.TWELVE_DATA_API_KEY)
                .build()
                .toString()
        )

        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000

        try {
            // Twelve Data reports most errors as JSON, sometimes with a non-2xx status.
            val stream = if (connection.responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val response = stream?.bufferedReader()?.use { it.readText() }
                ?: throw Exception("Market data request failed (HTTP ${connection.responseCode}).")

            val root = JSONObject(response)

            if (root.optString("status") == "error") {
                // Never surface the raw API message to the user.
                when (root.optInt("code")) {
                    400, 404 -> throw UnknownSymbolException(symbol)
                    401 -> throw Exception("The market data API key is missing or invalid.")
                    429 -> throw Exception("Market data rate limit reached. Try again shortly.")
                    else -> throw Exception("Market data is unavailable right now.")
                }
            }

            return StockQuote(
                symbol = symbol,
                name = root.optString("name").ifBlank { name },
                price = root.getString("close").toDouble(),
                changePercent = root.optString("percent_change").toDoubleOrNull() ?: 0.0
            )
        } finally {
            connection.disconnect()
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

    private fun formatQuantity(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

    private fun showInvest() {
        setContentView(R.layout.invest)

        findViewById<android.widget.ImageButton>(R.id.invest_back_button).setOnClickListener {
            showDashboard()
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
                investWallet = PortfolioRepository.getWalletBalance()
                ownedQuantities = PortfolioRepository.getHoldings()
                    .groupBy { it.stockSymbol }
                    .mapValues { (_, rows) -> rows.sumOf { it.quantity } }

                findViewById<TextView>(R.id.invest_wallet).text =
                    "Wallet balance: ${money(investWallet)}"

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
                val quote = withContext(Dispatchers.IO) { fetchQuote(symbol, name) }
                val total = quantity * quote.price

                if (isBuy && total > investWallet) {
                    showMessage(
                        "Insufficient wallet balance. Need ${money(total)}, you have ${money(investWallet)}."
                    )
                    return@launch
                }

                val action = if (isBuy) "Buy" else "Sell"
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setTitle("Confirm $action")
                    .setMessage(
                        "$action ${formatQuantity(quantity)} x $symbol at ${money(quote.price)}\n" +
                            "Total: ${money(total)}\n\n" +
                            if (isBuy) "This is a mock payment from your wallet."
                            else "This is a mock sale; proceeds go to your wallet."
                    )
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton(if (isBuy) "Pay ${money(total)}" else "Sell") { _, _ ->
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
                    val userName = SupabaseClient.client.auth.currentUserOrNull()?.email ?: "User"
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

        stepUpSwitch.setOnCheckedChangeListener { _, checked ->
            stepUpInput.visibility = if (checked) View.VISIBLE else View.GONE
        }

        findViewById<MaterialButton>(R.id.sip_button).setOnClickListener {
            symbolInput.error = null
            amountInput.error = null
            stepUpInput.error = null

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

            lifecycleScope.launch {
                try {
                    PortfolioRepository.createSip(
                        symbol,
                        knownStockNames[symbol] ?: symbol,
                        amount,
                        stepUp
                    )
                    showMessage("SIP started for $symbol")
                    symbolEdit.text = null
                    amountEdit.text = null
                    stepUpEdit.text = null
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
                "${sip.stockSymbol} · ${money(sip.monthlyAmount)} / month"

            val stepUpText = if (sip.stepUpPercent > 0) {
                "Step-up +${formatQuantity(sip.stepUpPercent)}% yearly"
            } else {
                "Regular SIP"
            }
            row.findViewById<TextView>(R.id.sip_detail).text =
                "$stepUpText · next: ${sip.nextRunDate}"

            row.findViewById<MaterialButton>(R.id.sip_cancel_button).setOnClickListener {
                lifecycleScope.launch {
                    try {
                        PortfolioRepository.cancelSip(sip.id)
                        refreshSips()
                    } catch (exception: Exception) {
                        showMessage(exception.message ?: "Could not cancel the SIP.")
                    }
                }
            }

            container.addView(row)
        }
    }

    // ---------------- Portfolio screen ----------------

    private fun showPortfolio() {
        setContentView(R.layout.portfolio)

        findViewById<android.widget.ImageButton>(R.id.portfolio_back_button).setOnClickListener {
            showDashboard()
        }

        loadPortfolio()
    }

    private fun loadPortfolio() {
        val loading = findViewById<android.widget.ProgressBar>(R.id.portfolio_loading)
        val message = findViewById<TextView>(R.id.portfolio_message)
        val container = findViewById<LinearLayout>(R.id.portfolio_container)

        loading.visibility = View.VISIBLE
        message.visibility = View.GONE
        container.removeAllViews()

        lifecycleScope.launch {
            try {
                val holdings = PortfolioRepository.getHoldings()
                    .sortedByDescending { it.purchaseDate }

                val totalInvested = holdings.sumOf { it.quantity * it.purchasePrice }
                findViewById<TextView>(R.id.portfolio_total_invested).text = money(totalInvested)

                if (holdings.isEmpty()) {
                    findViewById<TextView>(R.id.portfolio_total_value).text = money(0.0)
                    findViewById<TextView>(R.id.portfolio_total_pl).text = money(0.0)
                    message.text = "You don't own any stocks yet. Use Invest to buy your first one."
                    message.visibility = View.VISIBLE
                    return@launch
                }

                // One price lookup per distinct symbol (not per purchase), to save API calls.
                // Stops at the first failure, since a rate limit would fail the rest too.
                val prices = mutableMapOf<String, Double>()
                var pricesFailed = false
                withContext(Dispatchers.IO) {
                    holdings.map { it.stockSymbol }.distinct().forEach { symbol ->
                        if (pricesFailed) return@forEach
                        try {
                            prices[symbol] = fetchQuote(symbol, knownStockNames[symbol] ?: symbol).price
                        } catch (exception: Exception) {
                            pricesFailed = true
                        }
                    }
                }

                // One card per stock; its individual purchases expand underneath.
                holdings.groupBy { it.stockSymbol }.toSortedMap().forEach { (symbol, lots) ->
                    val row = LayoutInflater.from(this@MainActivity)
                        .inflate(R.layout.item_holding, container, false)

                    val totalQuantity = lots.sumOf { it.quantity }
                    val invested = lots.sumOf { it.quantity * it.purchasePrice }
                    val averagePrice = invested / totalQuantity
                    val price = prices[symbol]
                    val currentValue = price?.let { it * totalQuantity }
                    val profit = currentValue?.minus(invested)
                    val profitPercent = if (profit != null && invested > 0) profit / invested * 100 else null

                    row.findViewById<TextView>(R.id.holding_symbol).text = symbol
                    row.findViewById<TextView>(R.id.holding_name).text = lots.first().stockName
                    row.findViewById<TextView>(R.id.holding_summary).text =
                        "${formatQuantity(totalQuantity)} shares · avg ${money(averagePrice)}"
                    row.findViewById<TextView>(R.id.holding_invested).text =
                        "Purchase total ${money(invested)}"
                    row.findViewById<TextView>(R.id.holding_current_value).text =
                        currentValue?.let { money(it) } ?: "--"
                    bindProfitLoss(
                        row.findViewById(R.id.holding_pl),
                        row.findViewById(R.id.holding_pl_percent),
                        profit,
                        profitPercent
                    )

                    val lotsContainer = row.findViewById<LinearLayout>(R.id.holding_lots)
                    lots.sortedBy { it.purchaseDate }.forEach { lot ->
                        val lotRow = LayoutInflater.from(this@MainActivity)
                            .inflate(R.layout.item_lot, lotsContainer, false)

                        val lotInvested = lot.quantity * lot.purchasePrice
                        val lotValue = price?.let { it * lot.quantity }
                        val lotProfit = lotValue?.minus(lotInvested)
                        val lotPercent =
                            if (lotProfit != null && lotInvested > 0) lotProfit / lotInvested * 100 else null

                        lotRow.findViewById<TextView>(R.id.lot_date).text =
                            formatPurchaseDate(lot.purchaseDate)
                        lotRow.findViewById<TextView>(R.id.lot_detail).text =
                            "${formatQuantity(lot.quantity)} shares × ${money(lot.purchasePrice)} = ${money(lotInvested)}"
                        lotRow.findViewById<TextView>(R.id.lot_value).text =
                            lotValue?.let { money(it) } ?: "--"
                        bindProfitLoss(lotRow.findViewById(R.id.lot_pl), null, lotProfit, lotPercent)

                        lotsContainer.addView(lotRow)
                    }

                    val chevron = row.findViewById<android.widget.ImageView>(R.id.holding_chevron)
                    row.findViewById<View>(R.id.holding_header).setOnClickListener {
                        val expand = lotsContainer.visibility != View.VISIBLE
                        lotsContainer.visibility = if (expand) View.VISIBLE else View.GONE
                        chevron.animate().rotation(if (expand) 180f else 0f).setDuration(150).start()
                    }

                    container.addView(row)
                }

                val totalValueView = findViewById<TextView>(R.id.portfolio_total_value)
                val totalPlView = findViewById<TextView>(R.id.portfolio_total_pl)

                if (holdings.all { it.stockSymbol in prices }) {
                    val totalValue = holdings.sumOf { it.quantity * prices.getValue(it.stockSymbol) }
                    val totalProfit = totalValue - totalInvested
                    totalValueView.text = money(totalValue)
                    totalPlView.text = moneyWithSign(totalProfit)
                    totalPlView.setTextColor(
                        if (totalProfit >= 0) Color.rgb(8, 115, 92) else Color.rgb(190, 55, 55)
                    )
                } else {
                    totalValueView.text = "--"
                    totalPlView.text = "--"
                    message.text = "Live prices are unavailable right now (the daily API limit may have " +
                        "been reached), so current value and profit/loss can't be shown."
                    message.visibility = View.VISIBLE
                }
            } catch (exception: Exception) {
                message.text = exception.message ?: "Could not load your portfolio."
                message.visibility = View.VISIBLE
            } finally {
                loading.visibility = View.GONE
            }
        }
    }

    // Colours and formats a profit/loss figure. With no percentView, the percentage
    // is appended to the amount text; with no profit it shows "--".
    private fun bindProfitLoss(
        amountView: TextView,
        percentView: TextView?,
        profit: Double?,
        percent: Double?
    ) {
        if (profit == null || percent == null) {
            amountView.text = "--"
            amountView.setTextColor(Color.rgb(104, 119, 115))
            percentView?.text = ""
            return
        }

        val color = if (profit >= 0) Color.rgb(8, 115, 92) else Color.rgb(190, 55, 55)
        val percentText = String.format(Locale.US, "%+.2f%%", percent)
        amountView.setTextColor(color)
        if (percentView != null) {
            amountView.text = moneyWithSign(profit)
            percentView.text = percentText
            percentView.setTextColor(color)
        } else {
            amountView.text = "${moneyWithSign(profit)} ($percentText)"
        }
    }

    // "2021-12-24" -> "Dec 24, 2021"
    private fun formatPurchaseDate(date: String): String = try {
        java.time.LocalDate.parse(date)
            .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    } catch (exception: Exception) {
        date
    }

    // ---------------- Wallet screen ----------------

    private var walletScreenBalance = 0.0

    private fun showWallet() {
        setContentView(R.layout.wallet)

        findViewById<android.widget.ImageButton>(R.id.wallet_back_button).setOnClickListener {
            showDashboard()
        }

        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.wallet_mode_toggle)
        val submit = findViewById<MaterialButton>(R.id.wallet_submit_button)
        val quickAmounts = findViewById<View>(R.id.wallet_quick_amounts)
        val amountInput = findViewById<TextInputLayout>(R.id.wallet_amount_input)
        val amountEdit = findViewById<TextInputEditText>(R.id.wallet_amount_edit)

        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val adding = checkedId == R.id.wallet_mode_add
            submit.text = if (adding) "Add money" else "Withdraw"
            quickAmounts.visibility = if (adding) View.VISIBLE else View.GONE
            amountInput.error = null
        }
        toggle.check(R.id.wallet_mode_add)

        mapOf(
            R.id.quick_100 to "100",
            R.id.quick_500 to "500",
            R.id.quick_1000 to "1000"
        ).forEach { (buttonId, amount) ->
            findViewById<MaterialButton>(buttonId).setOnClickListener {
                amountEdit.setText(amount)
            }
        }

        submit.setOnClickListener {
            amountInput.error = null

            val adding = toggle.checkedButtonId == R.id.wallet_mode_add
            val amount = amountEdit.text?.toString()?.toDoubleOrNull()
                ?.let { Math.round(it * 100) / 100.0 }

            if (amount == null || amount <= 0) {
                amountInput.error = "Enter a valid amount"
                return@setOnClickListener
            }
            if (amount > 100_000) {
                amountInput.error = "Maximum is ${money(100_000.0)} per transaction"
                return@setOnClickListener
            }
            if (!adding && amount > walletScreenBalance) {
                amountInput.error = "You can withdraw up to ${money(walletScreenBalance)}"
                return@setOnClickListener
            }

            confirmWalletTransaction(adding, amount) { amountEdit.text = null }
        }

        refreshWalletBalance()
    }

    private fun refreshWalletBalance() {
        lifecycleScope.launch {
            try {
                walletScreenBalance = PortfolioRepository.getWalletBalance()
                findViewById<TextView>(R.id.wallet_screen_balance).text = money(walletScreenBalance)
            } catch (exception: Exception) {
                showMessage(exception.message ?: "Could not load your wallet.")
            }
        }
    }

    private fun confirmWalletTransaction(adding: Boolean, amount: Double, onDone: () -> Unit) {
        val title = if (adding) "Confirm payment" else "Confirm withdrawal"
        val message = if (adding) {
            "Pay ${money(amount)} to add to your wallet.\n\nThis is a mock payment, no real money is charged."
        } else {
            "Withdraw ${money(amount)} to your bank account.\n\nThis is a mock withdrawal, no real money is sent."
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (adding) "Pay ${money(amount)}" else "Withdraw") { _, _ ->
                lifecycleScope.launch {
                    try {
                        if (adding) {
                            PortfolioRepository.depositMoney(amount)
                            showMessage("${money(amount)} added to your wallet")
                        } else {
                            PortfolioRepository.withdrawMoney(amount)
                            showMessage("${money(amount)} withdrawn")
                        }
                        onDone()
                        refreshWalletBalance()
                    } catch (exception: Exception) {
                        showMessage(exception.message ?: "Transaction failed.")
                    }
                }
            }
            .show()
    }

    private fun money(value: Double): String {
        return String.format(Locale.US, "$%,.2f", value)
    }

    private fun moneyWithSign(value: Double): String {
        return String.format(Locale.US, "$%+.2f", value)
    }

    private fun showMessage(message: String) {
        android.widget.Toast.makeText(
            this,
            message,
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    private fun showLogin() {
        setContentView(R.layout.activity_main)
        setupLoginScreen()
    }

}