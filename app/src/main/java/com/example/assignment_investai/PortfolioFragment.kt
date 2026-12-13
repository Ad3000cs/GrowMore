package com.example.assignment_investai

import android.view.View
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator

class PortfolioFragment : ScreenFragment(R.layout.portfolio) {
    private val viewModel: PortfolioViewModel by viewModels()
    override val reloading: ReloadingViewModel get() = viewModel

    override fun bind(view: View) {
        viewModel.refreshIfStale()

        val adapter = PortfolioAdapter(viewModel::isExpanded, viewModel::toggleExpanded)
        // Keeps the scroll position after rotation, once the rows are back.
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        val list = view.findViewById<RecyclerView>(R.id.portfolio_list)
        list.layoutManager = LinearLayoutManager(requireContext())
        list.adapter = adapter
        // Stops the header flashing when its numbers arrive.
        (list.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

        viewModel.items.observe(viewLifecycleOwner) { adapter.submitList(it) }
    }
}
