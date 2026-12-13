package com.example.assignment_investai

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment

// The only activity. It hosts the navigation graph; each screen is a Fragment with a ViewModel.
class MainActivity : AppCompatActivity() {
    private val navController: NavController
        get() = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        SipWorker.scheduleDaily(this)

        // Status/navigation bar padding for every screen, applied once on the container.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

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
}
