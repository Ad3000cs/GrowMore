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

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        setupLoginScreen()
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
                R.id.menu_portfolio -> showMessage("Portfolio selected")
                R.id.menu_add_money -> showMessage("Add money selected")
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
            try {
                val quotes = withContext(Dispatchers.IO){
                    val results = mutableListOf<StockQuote>()
                    results += fetchQuote("AAPL", "Apple Inc.")
                    delay(2_000)
                    results += fetchQuote("MSFT", "Microsoft Inc.")
                    delay(2_000)
                    results += fetchQuote("NVDA", "NVIDIA")
                    delay(2_000)
                    results += fetchQuote("AMZN", "Amazon")
                    results
                }
                displayQuotas(quotes)

                val walletBalance = PortfolioRepository.getWalletBalance()
                val holdings: Map<String, Double> = PortfolioRepository.getHoldings()
                    .groupBy { it.stockSymbol }
                    .mapValues  { (_, rows) -> rows.sumOf { it.quantity } }

                val portfolioValue = quotes.sumOf {
                    (holdings[it.symbol] ?: 0.0) * it.price
                }

                val dayGainLoss = quotes.sumOf {
                    val quantity = holdings[it.symbol] ?: 0.0
                    val previousPrice = it.price / (1 + it.changePercent / 100)
                    quantity * (it.price - previousPrice)
                }

                findViewById<android.widget.TextView>(R.id.portfolio_value).text = money(portfolioValue)
                findViewById<android.widget.TextView>(R.id.wallet_balance).text = money(walletBalance)
                findViewById<android.widget.TextView>(R.id.available_cash).text = money(walletBalance)
                findViewById<android.widget.TextView>(R.id.day_gain_loss).text = String.format(Locale.US, "Today: %s", moneyWithSign(dayGainLoss))

            } catch (exception: Exception) {
                errorView.text = exception.message ?: "Market data is currently unavailable."
                errorView.visibility = android.view.View.VISIBLE
            } finally {
                loading.visibility = android.view.View.GONE
            }
        }
    }

    private fun fetchQuote(symbol: String, name: String): StockQuote {
        val url = URL(
            Uri.parse("https://www.alphavantage.co/query")
                .buildUpon()
                .appendQueryParameter("function", "GLOBAL_QUOTE")
                .appendQueryParameter("symbol", symbol)
                .appendQueryParameter("apikey", BuildConfig.ALPHA_VANTAGE_API_KEY)
                .build()
                .toString()
        )

        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000

        try {
            if (connection.responseCode !in 200..299){
                throw Exception("Alpha Vantage request failed: ${connection.responseCode}")
            }

            val response = connection.inputStream.bufferedReader().use {
                it.readText()
            }

            val root = JSONObject(response)

            if (root.has("Note")) {
                throw Exception("Alpha Vantage rate limit reached. Try again later.")
            }

            if (root.has("Information")) {
                throw Exception(root.getString("Information"))
            }

            val quote = root.optJSONObject("Global Quote") ?: throw Exception("No quote returned for $symbol.")

            return StockQuote(
                symbol = symbol,
                name = name,
                price = quote.getString("05. price").toDouble(),
                changePercent = quote
                    .getString("10. change percent")
                    .replace("%", "")
                    .toDouble()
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
                        executeTrade(isBuy, symbol, name, quantity, quote.price, onDone)
                    }
                    .show()
            } catch (exception: org.json.JSONException) {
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