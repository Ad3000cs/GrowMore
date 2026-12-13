package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

// Base for the signed-in screens. For now each one shows its layout and lets MainActivity
// wire it up; the screen code moves into the fragments one screen at a time.
abstract class ScreenFragment(@LayoutRes layout: Int) : Fragment(layout) {
    protected abstract fun bind(host: MainActivity)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val host = requireActivity() as MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            // If Android restarted the app, the saved session may still be loading.
            SupabaseClient.client.auth.awaitInitialization()
            if (SupabaseClient.client.auth.currentSessionOrNull() == null) {
                host.openLogin()
            } else {
                bind(host)
            }
        }
    }
}
