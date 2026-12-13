package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.google.android.material.navigation.NavigationView
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

// The only activity. It hosts the navigation graph and the menu; each screen is a Fragment.
class MainActivity : AppCompatActivity() {
    private val navController: NavController
        get() = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController

    private val drawer: DrawerLayout get() = findViewById(R.id.drawer)

    // Which screen each menu item opens.
    private val menuScreens = mapOf(
        R.id.menu_home to R.id.dashboardFragment,
        R.id.menu_invest to R.id.investFragment,
        R.id.menu_portfolio to R.id.portfolioFragment,
        R.id.menu_add_money to R.id.walletFragment,
        R.id.menu_settings to R.id.settingsFragment
    )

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

        setUpMenu()
    }

    private fun setUpMenu() {
        val menu = findViewById<NavigationView>(R.id.navigation_view)
        menu.setNavigationItemSelectedListener { item ->
            drawer.closeDrawer(GravityCompat.START)
            if (item.itemId == R.id.menu_logout) {
                logout()
            } else {
                menuScreens[item.itemId]?.let { showScreen(it) }
            }
            true
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            // No menu before signing in, not even by swiping.
            drawer.setDrawerLockMode(
                if (destination.id == R.id.loginFragment) DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                else DrawerLayout.LOCK_MODE_UNLOCKED
            )
            menuScreens.entries.firstOrNull { it.value == destination.id }
                ?.let { menu.setCheckedItem(it.key) }
        }

        // While the menu is open, Back closes it. Added on opening so that it takes priority.
        var closeOnBack: OnBackPressedCallback? = null
        drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                closeOnBack = onBackPressedDispatcher.addCallback {
                    drawer.closeDrawer(GravityCompat.START)
                }
            }

            override fun onDrawerClosed(drawerView: View) {
                closeOnBack?.remove()
                closeOnBack = null
            }
        })
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        // A rotation closes the menu.
        drawer.closeDrawer(GravityCompat.START, false)
    }

    fun openMenu() {
        drawer.openDrawer(GravityCompat.START)
    }

    // Each choice is added to the history, so Back retraces the user's steps. Home clears it.
    private fun showScreen(destination: Int) {
        if (navController.currentDestination?.id == destination) return
        if (destination == R.id.dashboardFragment) {
            navController.popBackStack(R.id.dashboardFragment, false)
        } else {
            navController.navigate(destination)
        }
    }

    private fun logout() {
        lifecycleScope.launch {
            try {
                SupabaseClient.client.auth.signOut()
                openLogin()
            } catch (exception: Exception) {
                Toast.makeText(
                    this@MainActivity, R.string.dashboard_logout_failed, Toast.LENGTH_LONG
                ).show()
            }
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
