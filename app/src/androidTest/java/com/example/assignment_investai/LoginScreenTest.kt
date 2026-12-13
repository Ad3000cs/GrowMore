package com.example.assignment_investai

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.textfield.TextInputLayout
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Checks the input checks on the Login screen. Nothing is sent to Supabase.
// Running this signs you out of the app on the test device.
@RunWith(AndroidJUnit4::class)
class LoginScreenTest {
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun openLoginScreen() {
        // A saved login would skip straight to the Dashboard, so remove it.
        runBlocking {
            val auth = SupabaseClient.client.auth
            // Lets a saved login finish loading, so it can't come back after being cleared.
            // With no saved login, Supabase only reports ready once a screen is showing,
            // so this must not wait without a limit.
            withTimeoutOrNull(5_000) { auth.awaitInitialization() }
            auth.clearSession()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun closeApp() {
        scenario.close()
    }

    @Test
    fun emptyEmailIsRejected() {
        tap(R.id.continue_button)

        assertError(R.id.email_input, R.string.auth_email_required)
    }

    @Test
    fun badlyFormedEmailIsRejected() {
        fill(R.id.email_edit, "not-an-email")
        tap(R.id.continue_button)

        assertError(R.id.email_input, R.string.auth_email_invalid)
    }

    @Test
    fun missingPasswordIsRejected() {
        fill(R.id.email_edit, "test@example.com")
        tap(R.id.continue_button)

        assertError(R.id.password_input, R.string.auth_password_required)
    }

    @Test
    fun differentPasswordsAreRejectedWhenRegistering() {
        tap(R.id.register_button)
        fill(R.id.email_edit, "test@example.com")
        fill(R.id.password_edit, "secret1")
        fill(R.id.confirm_password_edit, "secret2")
        tap(R.id.continue_button)

        assertError(R.id.confirm_password_input, R.string.auth_passwords_mismatch)
    }

    @Test
    fun signUpLinkShowsTheRegisterForm() {
        tap(R.id.account_prompt_action)

        onView(withId(R.id.confirm_password_input)).check(matches(isDisplayed()))
    }

    private fun tap(id: Int) {
        onView(withId(id)).perform(click())
    }

    private fun fill(id: Int, text: String) {
        onView(withId(id)).perform(replaceText(text))
    }

    private fun assertError(inputId: Int, messageId: Int) {
        val expected = InstrumentationRegistry.getInstrumentation().targetContext.getString(messageId)
        onView(withId(inputId)).check { view, _ ->
            assertEquals(expected, (view as TextInputLayout).error?.toString())
        }
    }
}
