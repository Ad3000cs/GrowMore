package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val host = requireActivity() as MainActivity
        // Hidden until we know whether someone is already signed in.
        view.visibility = View.INVISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            SupabaseClient.client.auth.awaitInitialization()
            if (SupabaseClient.client.auth.currentSessionOrNull() != null) {
                host.openDashboard()
            } else {
                view.visibility = View.VISIBLE
                host.setupLoginScreen()
            }
        }
    }
}
