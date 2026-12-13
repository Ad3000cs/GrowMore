package com.example.assignment_investai

class SettingsFragment : ScreenFragment(R.layout.settings) {
    override fun bind(host: MainActivity) = host.bindSettings()
}
