package com.example.assignment_investai

class PortfolioFragment : ScreenFragment(R.layout.portfolio) {
    override fun bind(host: MainActivity) = host.bindPortfolio()
}
