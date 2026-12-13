package com.example.assignment_investai

import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout

class DashboardFragment : ScreenFragment(R.layout.dashboard) {
    private var closeDrawerOnBack: OnBackPressedCallback? = null

    override fun bind(host: MainActivity) = host.bindDashboard()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // While the menu is open, Back closes it instead of leaving the app. NavigationView
        // already does this on newer Android versions; this covers older ones.
        val drawer = view.findViewById<DrawerLayout>(R.id.dashboard_drawer)
        val callback = requireActivity().onBackPressedDispatcher
            .addCallback(viewLifecycleOwner, enabled = false) {
                drawer.closeDrawer(GravityCompat.START)
            }
        drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                callback.isEnabled = slideOffset > 0
            }
        })
        closeDrawerOnBack = callback
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // A menu left open across a rotation doesn't report a slide.
        val drawer = view?.findViewById<DrawerLayout>(R.id.dashboard_drawer) ?: return
        closeDrawerOnBack?.isEnabled = drawer.isDrawerOpen(GravityCompat.START)
    }

    override fun onDestroyView() {
        (activity as? MainActivity)?.cancelDashboardLoading()
        closeDrawerOnBack = null
        super.onDestroyView()
    }
}
