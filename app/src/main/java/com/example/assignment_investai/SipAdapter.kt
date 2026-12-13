package com.example.assignment_investai

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalDate

// The "Your SIPs" rows on the Invest screen.
class SipAdapter(private val onStop: (Sip) -> Unit) :
    ListAdapter<Sip, SipAdapter.SipViewHolder>(SipDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SipViewHolder =
        SipViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_sip, parent, false))

    override fun onBindViewHolder(holder: SipViewHolder, position: Int) =
        holder.bind(getItem(position))

    inner class SipViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val title: TextView = view.findViewById(R.id.sip_title)
        private val detail: TextView = view.findViewById(R.id.sip_detail)
        private val stop: View = view.findViewById(R.id.sip_cancel_button)

        fun bind(sip: Sip) {
            title.text = "${sip.stockSymbol} · ${AppPreferences.usd(sip.monthlyAmount)} / month"
            val kind = if (sip.stepUpPercent > 0) {
                "Step-up +${formatQuantity(sip.stepUpPercent)}% yearly"
            } else {
                "Regular SIP"
            }
            detail.text = "$kind · ${describeTerm(sip)}"
            stop.setOnClickListener { onStop(sip) }
        }
    }

    // Duration, end date and planned total; SIPs without a duration run until stopped.
    private fun describeTerm(sip: Sip): String {
        val next = formatPurchaseDate(sip.nextRunDate)
        val months = sip.durationMonths ?: return "Until stopped\nNext: $next"

        val length = if (months % 12 == 0) {
            "${months / 12} ${if (months == 12) "year" else "years"}"
        } else {
            "$months ${if (months == 1) "month" else "months"}"
        }
        // The first installment is a month after the start, so the last is N months after it.
        val end = LocalDate.parse(sip.startDate).plusMonths(months.toLong())
        val total = sipTotal(sip.monthlyAmount, sip.stepUpPercent, months)

        return "$length\nNext: $next · Ends: ${formatPurchaseDate(end.toString())}\n" +
            "Planned total: ${AppPreferences.usd(total)}"
    }
}

private object SipDiff : DiffUtil.ItemCallback<Sip>() {
    override fun areItemsTheSame(oldItem: Sip, newItem: Sip) = oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: Sip, newItem: Sip) = oldItem == newItem
}
