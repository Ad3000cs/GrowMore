package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

// Base for the signed-in screens: waits for the saved session before setting a screen up.
abstract class ScreenFragment(@LayoutRes layout: Int) : Fragment(layout) {
    protected val host: MainActivity get() = requireActivity() as MainActivity

    protected abstract fun bind(view: View)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewLifecycleOwner.lifecycleScope.launch {
            // If Android restarted the app, the saved session may still be loading.
            SupabaseClient.client.auth.awaitInitialization()
            if (SupabaseClient.client.auth.currentSessionOrNull() == null) {
                host.openLogin()
            } else {
                bind(view)
            }
        }
    }
}
