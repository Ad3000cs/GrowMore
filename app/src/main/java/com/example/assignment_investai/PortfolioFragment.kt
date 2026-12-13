package com.example.assignment_investai

import android.widget.ImageButton
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator

class PortfolioFragment : ScreenFragment(R.layout.portfolio) {
    private val viewModel: PortfolioViewModel by viewModels()

    override fun bind(host: MainActivity) {
        val view = requireView()
        view.findViewById<ImageButton>(R.id.portfolio_back_button).setOnClickListener {
            findNavController().popBackStack()
        }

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
