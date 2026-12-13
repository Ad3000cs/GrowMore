package com.example.assignment_investai

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

// The "Top stocks" rows on the Dashboard.
class StockAdapter : ListAdapter<StockQuote, StockAdapter.StockViewHolder>(StockDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StockViewHolder =
        StockViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_stock, parent, false)
        )

    override fun onBindViewHolder(holder: StockViewHolder, position: Int) =
        holder.bind(getItem(position))

    class StockViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val symbol: TextView = view.findViewById(R.id.stock_symbol)
        private val name: TextView = view.findViewById(R.id.stock_name)
        private val price: TextView = view.findViewById(R.id.stock_price)
        private val change: TextView = view.findViewById(R.id.stock_change)
        private val avatar: TextView = view.findViewById(R.id.stock_avatar)

        fun bind(quote: StockQuote) {
            avatar.showAvatar(quote.symbol)
            symbol.text = quote.symbol
            name.text = quote.name
            price.text = AppPreferences.money(quote.price)
            change.text = arrowPercent(quote.changePercent)
            change.showAsPill(change.changeColor(quote.changePercent))
        }
    }
}

private object StockDiff : DiffUtil.ItemCallback<StockQuote>() {
    override fun areItemsTheSame(oldItem: StockQuote, newItem: StockQuote) =
        oldItem.symbol == newItem.symbol

    override fun areContentsTheSame(oldItem: StockQuote, newItem: StockQuote) =
        oldItem == newItem
}
