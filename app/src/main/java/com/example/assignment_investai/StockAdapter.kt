package com.example.assignment_investai

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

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

        fun bind(quote: StockQuote) {
            symbol.text = quote.symbol
            name.text = quote.name
            price.text = AppPreferences.money(quote.price)
            change.text = String.format(Locale.US, "%+.2f%%", quote.changePercent)
            change.setTextColor(
                if (quote.changePercent >= 0) Color.rgb(8, 115, 92) else Color.rgb(190, 55, 55)
            )
        }
    }
}

private object StockDiff : DiffUtil.ItemCallback<StockQuote>() {
    override fun areItemsTheSame(oldItem: StockQuote, newItem: StockQuote) =
        oldItem.symbol == newItem.symbol

    override fun areContentsTheSame(oldItem: StockQuote, newItem: StockQuote) =
        oldItem == newItem
}
