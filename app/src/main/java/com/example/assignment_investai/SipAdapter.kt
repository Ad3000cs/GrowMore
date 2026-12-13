package com.example.assignment_investai

import android.content.res.Resources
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
            val resources = itemView.resources
            val amount = sipAmount(sip.monthlyAmount, sip.stepUpPercent, sip.installmentsDone)
            title.text = resources.getString(
                R.string.sip_title, sip.stockSymbol, AppPreferences.usd(amount)
            )
            val kind = if (sip.stepUpPercent > 0) {
                resources.getString(R.string.sip_step_up, formatQuantity(sip.stepUpPercent))
            } else {
                resources.getString(R.string.sip_regular)
            }
            detail.text = resources.getString(R.string.sip_detail, kind, describeTerm(resources, sip))
            stop.setOnClickListener { onStop(sip) }
        }
    }

    // Duration, end date and planned total; SIPs without a duration run until stopped.
    private fun describeTerm(resources: Resources, sip: Sip): String {
        val next = if (sip.nextRunDate <= SipRunner.today()) {
            resources.getString(R.string.sip_due_now)
        } else {
            resources.getString(R.string.sip_next, formatPurchaseDate(sip.nextRunDate))
        }
        val months = sip.durationMonths
            ?: return resources.getString(R.string.sip_until_stopped, sip.installmentsDone, next)

        val length = if (months % 12 == 0) {
            resources.getQuantityString(R.plurals.year_count, months / 12, months / 12)
        } else {
            resources.getQuantityString(R.plurals.month_count, months, months)
        }
        // The first installment is on the start date, so the last is N - 1 months after it.
        val end = LocalDate.parse(sip.startDate).plusMonths(months - 1L)
        val total = sipTotal(sip.monthlyAmount, sip.stepUpPercent, months)

        return resources.getString(
            R.string.sip_term, length, sip.installmentsDone, months, next,
            formatPurchaseDate(end.toString()), AppPreferences.usd(total)
        )
    }
}

private object SipDiff : DiffUtil.ItemCallback<Sip>() {
    override fun areItemsTheSame(oldItem: Sip, newItem: Sip) = oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: Sip, newItem: Sip) = oldItem == newItem
}
