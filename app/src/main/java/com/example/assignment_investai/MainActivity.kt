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

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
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
                        android.widget.Toast.makeText(
                            this@MainActivity,
                            R.string.auth_login_success,
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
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
}