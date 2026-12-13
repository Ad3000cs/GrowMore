package com.example.assignment_investai

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

// Two view types: the totals header, and an expandable card for each stock.
// The layout id doubles as the view type.
class PortfolioAdapter(
    private val isExpanded: (String) -> Boolean,
    private val onToggle: (String) -> Unit
) : ListAdapter<PortfolioItem, RecyclerView.ViewHolder>(PortfolioDiff) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is PortfolioItem.Summary -> R.layout.item_portfolio_summary
        is PortfolioItem.Stock -> R.layout.item_holding
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(viewType, parent, false)
        return if (viewType == R.layout.item_holding) StockViewHolder(view) else SummaryViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is PortfolioItem.Summary -> (holder as SummaryViewHolder).bind(item)
            is PortfolioItem.Stock -> (holder as StockViewHolder).bind(item.position)
        }
    }

    private class SummaryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val value: TextView = view.findViewById(R.id.portfolio_total_value)
        private val invested: TextView = view.findViewById(R.id.portfolio_total_invested)
        private val profit: TextView = view.findViewById(R.id.portfolio_total_pl)
        private val loading: View = view.findViewById(R.id.portfolio_loading)
        private val message: TextView = view.findViewById(R.id.portfolio_message)

        fun bind(summary: PortfolioItem.Summary) {
            value.text = summary.value?.let { AppPreferences.balance(it) } ?: "--"
            invested.text = summary.invested?.let { AppPreferences.balance(it) } ?: "--"
            loading.isVisible = summary.loading
            message.text = summary.message?.resolve(itemView.context)
            message.isVisible = summary.message != null

            val ink = ContextCompat.getColor(itemView.context, R.color.invest_ink)
            val paid = summary.invested
            val worth = summary.value
            when {
                paid == null || worth == null -> {
                    profit.text = "--"
                    profit.setTextColor(ink)
                }
                paid == 0.0 -> {
                    profit.text = AppPreferences.balance(0.0)
                    profit.setTextColor(ink)
                }
                else -> {
                    profit.text = AppPreferences.signedBalance(worth - paid)
                    profit.setTextColor(profit.changeColor(worth - paid))
                }
            }
        }
    }

    private inner class StockViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val symbol: TextView = view.findViewById(R.id.holding_symbol)
        private val name: TextView = view.findViewById(R.id.holding_name)
        private val shares: TextView = view.findViewById(R.id.holding_summary)
        private val invested: TextView = view.findViewById(R.id.holding_invested)
        private val value: TextView = view.findViewById(R.id.holding_current_value)
        private val profit: TextView = view.findViewById(R.id.holding_pl)
        private val profitPercent: TextView = view.findViewById(R.id.holding_pl_percent)
        private val header: View = view.findViewById(R.id.holding_header)
        private val chevron: ImageView = view.findViewById(R.id.holding_chevron)
        private val lots: LinearLayout = view.findViewById(R.id.holding_lots)
        private val avatar: TextView = view.findViewById(R.id.holding_avatar)

        fun bind(position: Position) {
            avatar.showAvatar(position.symbol)
            symbol.text = position.symbol
            name.text = position.name
            val resources = itemView.resources
            shares.text = resources.getString(
                R.string.portfolio_shares_average,
                resources.shareCount(position.quantity),
                AppPreferences.balance(position.averagePrice)
            )
            invested.text = resources.getString(
                R.string.portfolio_purchase_total, AppPreferences.balance(position.invested)
            )
            value.text = position.value?.let { AppPreferences.balance(it) } ?: "--"
            bindProfit(profit, profitPercent, position.invested, position.value)
            bindLots(position)

            // Set directly, because a recycled card may have been left open.
            val expanded = isExpanded(position.symbol)
            lots.isVisible = expanded
            chevron.animate().cancel()
            chevron.rotation = if (expanded) 180f else 0f

            header.setOnClickListener {
                onToggle(position.symbol)
                val open = isExpanded(position.symbol)
                lots.isVisible = open
                chevron.animate().rotation(if (open) 180f else 0f).setDuration(150).start()
            }
        }

        private fun bindLots(position: Position) {
            lots.removeAllViews()
            position.lots.forEach { lot ->
                val row = LayoutInflater.from(lots.context).inflate(R.layout.item_lot, lots, false)
                val cost = lot.quantity * lot.purchasePrice
                val worth = position.price?.let { it * lot.quantity }

                row.findViewById<TextView>(R.id.lot_date).text = formatPurchaseDate(lot.purchaseDate)
                row.findViewById<TextView>(R.id.lot_detail).text = lots.resources.getString(
                    R.string.portfolio_lot_detail,
                    lots.resources.shareCount(lot.quantity),
                    AppPreferences.balance(lot.purchasePrice),
                    AppPreferences.balance(cost)
                )
                row.findViewById<TextView>(R.id.lot_value).text =
                    worth?.let { AppPreferences.balance(it) } ?: "--"
                bindProfit(row.findViewById(R.id.lot_pl), null, cost, worth)
                lots.addView(row)
            }
        }
    }

    // With no percentView, the percentage is added to the amount text.
    private fun bindProfit(amountView: TextView, percentView: TextView?, cost: Double, worth: Double?) {
        if (worth == null || cost <= 0) {
            amountView.text = "--"
            amountView.setTextColor(ContextCompat.getColor(amountView.context, R.color.invest_muted))
            percentView?.text = ""
            percentView?.hidePill()
            return
        }

        val amount = AppPreferences.signedBalance(worth - cost)
        val color = amountView.changeColor(worth - cost)
        amountView.setTextColor(color)
        if (percentView == null) {
            val percent = if (AppPreferences.isZero(worth - cost)) "0.00%"
                else String.format(Locale.US, "%+.2f%%", (worth - cost) / cost * 100)
            amountView.text =
                amountView.context.getString(R.string.portfolio_profit_percent, amount, percent)
        } else {
            amountView.text = amount
            val percent = if (AppPreferences.isZero(worth - cost)) 0.0 else (worth - cost) / cost * 100
            percentView.text = arrowPercent(percent)
            percentView.showAsPill(color)
        }
    }
}

// Lets ListAdapter update only the rows that changed.
private object PortfolioDiff : DiffUtil.ItemCallback<PortfolioItem>() {
    override fun areItemsTheSame(oldItem: PortfolioItem, newItem: PortfolioItem): Boolean = when {
        oldItem is PortfolioItem.Stock && newItem is PortfolioItem.Stock ->
            oldItem.position.symbol == newItem.position.symbol
        else -> oldItem is PortfolioItem.Summary && newItem is PortfolioItem.Summary
    }

    override fun areContentsTheSame(oldItem: PortfolioItem, newItem: PortfolioItem): Boolean =
        oldItem == newItem
}
