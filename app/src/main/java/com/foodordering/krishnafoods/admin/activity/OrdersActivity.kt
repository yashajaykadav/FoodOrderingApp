// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.activity

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.OrderAction
import com.foodordering.krishnafoods.admin.adapter.OrderAdapter
import com.foodordering.krishnafoods.admin.model.Order
import com.foodordering.krishnafoods.admin.util.formatRupees
import com.foodordering.krishnafoods.admin.util.showOrderDetailsBottomSheet
import com.foodordering.krishnafoods.admin.viewmodel.AllOrdersViewModel
import com.foodordering.krishnafoods.admin.viewmodel.OrderSortOption
import com.foodordering.krishnafoods.admin.viewmodel.OrdersUiState
import com.foodordering.krishnafoods.core.util.applyEdgeToEdge
import com.foodordering.krishnafoods.databinding.AdminActivityOrdersBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class OrdersActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INITIAL_FILTER = "INITIAL_FILTER"
    }

    private lateinit var binding: AdminActivityOrdersBinding
    private val viewModel: AllOrdersViewModel by viewModels()
    private lateinit var adapter: OrderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = AdminActivityOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        setupRecyclerView()
        setupSearchFilterAndSort()
        applyInitialFilter()
        observeViewModel()
    }

    private fun setupUI() {
        applyEdgeToEdge(binding.root, binding.toolbarOrders)

        binding.toolbarOrders.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.swipeRefreshOrders.setColorSchemeResources(R.color.brand_primary)
        binding.swipeRefreshOrders.setOnRefreshListener {
            viewModel.refresh()
        }

        // KPI cards act as quick filter shortcuts
        binding.kpiPendingCard.setOnClickListener {
            binding.chipGroupFilter.check(R.id.chipPending)
        }
        binding.kpiAcceptedCard.setOnClickListener {
            binding.chipGroupFilter.check(R.id.chipAccepted)
        }

        binding.btnResetFilters.setOnClickListener {
            binding.etSearchOrders.setText("")
            binding.chipGroupFilter.check(R.id.chipAll)
            viewModel.setSortOption(OrderSortOption.NEWEST)
        }
    }

    private fun applyInitialFilter() {
        val initialChipId = when (intent.getStringExtra(EXTRA_INITIAL_FILTER)) {
            Order.STATUS_PENDING -> R.id.chipPending
            Order.STATUS_ACCEPTED -> R.id.chipAccepted
            Order.STATUS_DELIVERED -> R.id.chipDelivered
            Order.STATUS_REJECTED -> R.id.chipRejected
            else -> R.id.chipAll
        }
        binding.chipGroupFilter.check(initialChipId)
    }

    private fun setupRecyclerView() {
        adapter = OrderAdapter(
            orderList = mutableListOf(),
            context = this,
            onAction = { order, action, reason ->
                handleOrderAction(order, action, reason)
            },
            onItemClick = { order ->
                showOrderDetailsBottomSheet(this, order) { target, action, reason ->
                    handleOrderAction(target, action, reason)
                }
            }
        )

        binding.recyclerViewOrders.apply {
            layoutManager = LinearLayoutManager(this@OrdersActivity)
            adapter = this@OrdersActivity.adapter
            setHasFixedSize(false)
        }
    }

    private fun handleOrderAction(order: Order, action: OrderAction, reason: String?) {
        val shortId = order.orderId.takeLast(6).uppercase(Locale.ROOT)
        viewModel.updateOrderStatus(order, action, reason) { success ->
            val message = if (success) {
                when (action) {
                    OrderAction.ACCEPT -> getString(R.string.order_updated_accepted, shortId)
                    OrderAction.DELIVER -> getString(R.string.order_updated_delivered, shortId)
                    OrderAction.REJECT -> getString(R.string.order_updated_rejected, shortId)
                }
            } else {
                getString(R.string.order_update_failed)
            }
            Snackbar.make(binding.rootLayout, message, Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun setupSearchFilterAndSort() {
        // 1. Chip Filtering (modern non-deprecated API)
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val status = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> Order.STATUS_PENDING
                R.id.chipAccepted -> Order.STATUS_ACCEPTED
                R.id.chipDelivered -> Order.STATUS_DELIVERED
                R.id.chipRejected -> Order.STATUS_REJECTED
                else -> null
            }
            viewModel.setStatusFilter(status)
        }

        // 2. Pill Search Bar
        binding.etSearchOrders.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString().orEmpty()
                binding.btnClearSearch.isVisible = query.isNotEmpty()
                viewModel.setSearchQuery(query)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        binding.etSearchOrders.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(v.windowToken, 0)
                v.clearFocus()
                true
            } else {
                false
            }
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearchOrders.setText("")
        }

        // 3. Sort Popup Menu
        binding.btnSortOrders.setOnClickListener { anchor ->
            val popup = PopupMenu(this, anchor)
            popup.menu.add(0, 0, 0, R.string.sort_newest)
            popup.menu.add(0, 1, 1, R.string.sort_oldest)
            popup.menu.add(0, 2, 2, R.string.sort_highest_value)
            popup.menu.add(0, 3, 3, R.string.sort_lowest_value)
            popup.setOnMenuItemClickListener { item ->
                val option = when (item.itemId) {
                    1 -> OrderSortOption.OLDEST
                    2 -> OrderSortOption.HIGHEST_VALUE
                    3 -> OrderSortOption.LOWEST_VALUE
                    else -> OrderSortOption.NEWEST
                }
                viewModel.setSortOption(option)
                true
            }
            popup.show()
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collectLatest { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.updatingOrderIds.collectLatest { ids ->
                        adapter.setUpdatingOrders(ids)
                    }
                }
            }
        }
    }

    private fun renderState(state: OrdersUiState) {
        adapter.updateList(state.orders)

        // Loading states
        val hasItems = state.orders.isNotEmpty()
        binding.loadingIndicator.isVisible = state.isLoading && !hasItems
        if (!state.isLoading) {
            binding.swipeRefreshOrders.isRefreshing = false
        }

        // Toolbar subtitle
        val formattedTotal = formatRupees(state.filteredTotalAmount)
        binding.toolbarOrders.subtitle = if (state.orders.size == 1) {
            getString(R.string.orders_count_subtitle_single, formattedTotal)
        } else {
            getString(R.string.orders_count_subtitle, state.orders.size, formattedTotal)
        }

        // KPI cards
        binding.tvKpiPending.text = state.counts.pending.toString()
        binding.tvKpiAccepted.text = state.counts.accepted.toString()
        binding.tvKpiValue.text = formattedTotal

        // Chip counts
        binding.chipAll.text = getString(R.string.chip_count_format, getString(R.string.all_orders), state.counts.all)
        binding.chipPending.text = getString(R.string.chip_count_format, getString(R.string.pending), state.counts.pending)
        binding.chipAccepted.text = getString(R.string.chip_count_format, getString(R.string.accepted), state.counts.accepted)
        binding.chipDelivered.text = getString(R.string.chip_count_format, getString(R.string.delivered), state.counts.delivered)
        binding.chipRejected.text = getString(R.string.chip_count_format, getString(R.string.reject), state.counts.rejected)

        // Sort label
        binding.tvSortLabel.text = when (state.sortOption) {
            OrderSortOption.NEWEST -> getString(R.string.sort)
            OrderSortOption.OLDEST -> getString(R.string.sort_oldest)
            OrderSortOption.HIGHEST_VALUE -> "₹ High"
            OrderSortOption.LOWEST_VALUE -> "₹ Low"
        }

        // Empty / Error State
        val showEmpty = !state.isLoading && state.orders.isEmpty()
        binding.emptyStateView.isVisible = showEmpty
        binding.recyclerViewOrders.isVisible = hasItems || state.isLoading

        if (showEmpty) {
            val hasSearch = !binding.etSearchOrders.text.isNullOrBlank()
            val hasFilter = state.selectedStatus != null
            when {
                state.errorMessage != null -> {
                    binding.emptyStateTitle.text = getString(R.string.error_title)
                    binding.emptyStateMessage.text = getString(R.string.orders_load_failed)
                    binding.btnResetFilters.isVisible = false
                }
                hasSearch -> {
                    binding.emptyStateTitle.text = getString(R.string.no_matching_orders)
                    binding.emptyStateMessage.text = getString(R.string.adjust_search_filters)
                    binding.btnResetFilters.isVisible = true
                }
                hasFilter -> {
                    binding.emptyStateTitle.text = getString(R.string.no_orders_found)
                    binding.emptyStateMessage.text = getString(R.string.no_orders_description)
                    binding.btnResetFilters.isVisible = true
                }
                else -> {
                    binding.emptyStateTitle.text = getString(R.string.no_orders_found)
                    binding.emptyStateMessage.text = getString(R.string.no_orders_description)
                    binding.btnResetFilters.isVisible = false
                }
            }
        }
    }
}
