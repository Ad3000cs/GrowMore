package com.example.assignment_investai

class WalletFragment : ScreenFragment(R.layout.wallet) {
    override fun bind(host: MainActivity) = host.bindWallet()
}
