package com.riseup.werisedfw.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.riseup.werisedfw.R
import com.riseup.werisedfw.ServiceDetailActivity
import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.Service
import com.riseup.werisedfw.databinding.FragmentServiceListBinding
import kotlinx.coroutines.launch

/**
 * One tab's worth of provider list. Observes [MainViewModel.uiState] using its
 * [ARG_CATEGORY] argument and renders either a prompt, empty-state message, or list.
 */
class ServiceListFragment : Fragment() {

    private var _binding: FragmentServiceListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: ServiceListAdapter

    private val category: Category by lazy {
        val raw = arguments?.getString(ARG_CATEGORY)
        Category.entries.find { it.name == raw } ?: Category.FOOD
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentServiceListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = ServiceListAdapter(::openDetail)
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    override fun onDestroyView() {
        binding.recyclerView.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private fun render(state: MainUiState) {
        val items = state.resultsByCategory[category].orEmpty()
        adapter.submitList(items)

        when {
            !state.hasSearched -> {
                binding.emptyState.setText(R.string.prompt_tap_search)
                binding.emptyState.visibility = View.VISIBLE
                binding.recyclerView.visibility = View.GONE
            }
            items.isEmpty() -> {
                binding.emptyState.setText(R.string.no_results)
                binding.emptyState.visibility = View.VISIBLE
                binding.recyclerView.visibility = View.GONE
            }
            else -> {
                binding.emptyState.visibility = View.GONE
                binding.recyclerView.visibility = View.VISIBLE
            }
        }
    }

    /** Launches [ServiceDetailActivity] for the given [service]. */
    private fun openDetail(service: Service) {
        val intent = Intent(requireContext(), ServiceDetailActivity::class.java)
            .putExtra(ServiceDetailActivity.EXTRA_SERVICE_ID, service.id)
        startActivity(intent)
    }

    companion object {
        private const val ARG_CATEGORY = "category"

        /**
         * Creates a new [ServiceListFragment] pre-configured for [category].
         *
         * @param category The service category this fragment should display.
         */
        fun newInstance(category: Category): ServiceListFragment =
            ServiceListFragment().apply {
                arguments = Bundle().apply { putString(ARG_CATEGORY, category.name) }
            }
    }
}
