// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.fragment

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.FragmentOrdersBinding
import com.foodordering.krishnafoods.user.activity.UserEnquiryActivity
import com.foodordering.krishnafoods.user.adapter.OrderAdapter
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.repository.FoodRepository
import com.foodordering.krishnafoods.user.util.showUserOrderDetailsBottomSheet
import com.foodordering.krishnafoods.user.util.toParsedOrderLine
import com.foodordering.krishnafoods.user.viewmodel.OrderItem
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round

class OrdersFragment : Fragment() {

    companion object {
        private const val TAG = "OrdersFragment"
    }

    private enum class OrderFilter { ALL, ACTIVE, DELIVERED, CANCELLED }

    private var _binding: FragmentOrdersBinding? = null
    private val binding get() = _binding!!

    private lateinit var orderAdapter: OrderAdapter
    private val foodRepo = FoodRepository()

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var orderListenerRegistration: ListenerRegistration? = null
    private var isFirstLoad = true

    private var allOrders: List<OrderItem> = emptyList()
    private var currentFilter: OrderFilter = OrderFilter.ALL
    private val busyOrderIds = mutableSetOf<String>()
    private var isErrorState = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOrdersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupListeners()
        applyBottomDockInsets()
        loadOrders()
    }

    private fun applyBottomDockInsets() {
        val initialListBottom = binding.recyclerViewOrders.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            binding.recyclerViewOrders.updatePadding(bottom = initialListBottom + navBottom)
            insets
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        orderListenerRegistration?.remove()
        _binding = null
    }

    private fun setupRecyclerView() {
        orderAdapter = OrderAdapter(
            orders = emptyList(),
            onCancelClick = { order -> showCancelConfirmationDialog(order) },
            onReorderClick = { order -> reorderItems(order) },
            onItemClick = { order ->
                showUserOrderDetailsBottomSheet(
                    context = requireContext(),
                    order = order,
                    onCancelClick = { target -> showCancelConfirmationDialog(target) },
                    onReorderClick = { target -> reorderItems(target) },
                    onHelpClick = {
                        startActivity(UserEnquiryActivity.createOrderHelpIntent(requireContext(), order.id))
                    }
                )
            }
        )

        binding.recyclerViewOrders.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = orderAdapter
            setHasFixedSize(false)
        }
    }

    private fun setupListeners() {
        binding.swipeRefreshLayout.setColorSchemeResources(R.color.brand_primary)
        binding.swipeRefreshLayout.setOnRefreshListener {
            loadOrders()
        }

        binding.chipGroupOrderFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipOrdersActive -> OrderFilter.ACTIVE
                R.id.chipOrdersDelivered -> OrderFilter.DELIVERED
                R.id.chipOrdersCancelled -> OrderFilter.CANCELLED
                else -> OrderFilter.ALL
            }
            applyFilterAndRender()
        }

        binding.btnAction.setOnClickListener {
            when {
                isErrorState -> loadOrders()
                allOrders.isNotEmpty() && currentFilter != OrderFilter.ALL -> {
                    binding.chipGroupOrderFilter.check(R.id.chipOrdersAll)
                }
                else -> {
                    // Navigate to Menu/Home tab (Index 0)
                    requireActivity().findViewById<ViewPager2>(R.id.viewPager)
                        ?.setCurrentItem(0, true)
                }
            }
        }
    }

    private fun loadOrders() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            showErrorState(getString(R.string.user_not_logged_in))
            binding.swipeRefreshLayout.isRefreshing = false
            return
        }

        if (isFirstLoad) {
            showLoadingState()
            isFirstLoad = false
        }

        orderListenerRegistration?.remove()

        orderListenerRegistration = db.collection("orders")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { documents, e ->
                if (!isAdded || _binding == null) return@addSnapshotListener
                binding.swipeRefreshLayout.isRefreshing = false

                if (e != null) {
                    Log.e(TAG, "Failed to listen to user orders", e)
                    showErrorState(getString(R.string.orders_load_failed))
                    return@addSnapshotListener
                }

                if (documents != null) {
                    allOrders = documents.mapNotNull { mapDocumentToOrder(it) }
                        .sortedByDescending { it.orderDate }
                    applyFilterAndRender()
                }
            }
    }

    private fun applyFilterAndRender() {
        if (!isAdded || _binding == null) return
        isErrorState = false

        val activeCount = allOrders.count { isOrderActive(it.status) }
        val deliveredCount = allOrders.count { isOrderDelivered(it.status) }
        val cancelledCount = allOrders.count { isOrderCancelled(it.status) }

        binding.ordersCountPill.isVisible = allOrders.isNotEmpty()
        binding.ordersCountPill.text = resources.getQuantityString(
            R.plurals.orders_count, allOrders.size, allOrders.size
        )

        binding.scrollOrderChips.isVisible = allOrders.isNotEmpty()
        binding.chipOrdersAll.text =
            getString(R.string.chip_count_format, getString(R.string.category_all), allOrders.size)
        binding.chipOrdersActive.text =
            getString(R.string.chip_count_format, getString(R.string.order_filter_active), activeCount)
        binding.chipOrdersDelivered.text =
            getString(R.string.chip_count_format, getString(R.string.delivered), deliveredCount)
        binding.chipOrdersCancelled.text =
            getString(R.string.chip_count_format, getString(R.string.order_filter_cancelled), cancelledCount)

        if (allOrders.isEmpty()) {
            showEmptyState(filteredEmpty = false)
            return
        }

        val filtered = when (currentFilter) {
            OrderFilter.ALL -> allOrders
            OrderFilter.ACTIVE -> allOrders.filter { isOrderActive(it.status) }
            OrderFilter.DELIVERED -> allOrders.filter { isOrderDelivered(it.status) }
            OrderFilter.CANCELLED -> allOrders.filter { isOrderCancelled(it.status) }
        }

        if (filtered.isEmpty()) {
            showEmptyState(filteredEmpty = true)
        } else {
            showContentState(filtered)
        }
    }

    private fun isOrderActive(status: String): Boolean {
        val s = status.lowercase(Locale.ROOT)
        return s == "pending" || s == "accepted"
    }

    private fun isOrderDelivered(status: String): Boolean {
        val s = status.lowercase(Locale.ROOT)
        return s == "delivered" || s == "completed"
    }

    private fun isOrderCancelled(status: String): Boolean {
        val s = status.lowercase(Locale.ROOT)
        return s == "cancelled" || s == "rejected"
    }

    private fun mapDocumentToOrder(doc: DocumentSnapshot): OrderItem? {
        return try {
            val totalAmount = (doc.get("totalAmount") as? Number)?.toDouble()
                ?.let { round(it).toInt() } ?: 0

            OrderItem(
                id = doc.id,
                userId = doc.getString("userId") ?: "",
                shopName = doc.getString("shopName") ?: "",
                address = doc.getString("address") ?: "",
                contact = doc.getString("contact") ?: "",
                orderDate = doc.getString("orderDate") ?: "",
                totalAmount = totalAmount,
                status = doc.getString("status") ?: "Pending",
                rejectionReason = doc.getString("rejectionReason"),
                items = parseOrderItems(doc.get("items"))
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse order ${doc.id}", e)
            null
        }
    }

    private fun parseOrderItems(items: Any?): List<Map<String, Any>> {
        @Suppress("UNCHECKED_CAST")
        return (items as? List<*>)?.mapNotNull { it as? Map<String, Any> } ?: emptyList()
    }

    private fun showCancelConfirmationDialog(order: OrderItem) {
        if (!order.status.equals("Pending", ignoreCase = true)) {
            Snackbar.make(binding.root, R.string.order_only_pending_cancel, Snackbar.LENGTH_SHORT).show()
            return
        }

        val shortId = order.id.takeLast(6).uppercase(Locale.ROOT)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.cancel_order_confirm_title)
            .setMessage(getString(R.string.cancel_order_confirm_message, shortId))
            .setNegativeButton(R.string.cancel_order_keep, null)
            .setPositiveButton(R.string.action_cancel_order) { _, _ -> cancelOrder(order) }
            .show()
    }

    private fun cancelOrder(order: OrderItem) {
        val currentUserId = auth.currentUser?.uid
        if (currentUserId.isNullOrBlank() || order.userId != currentUserId) {
            Snackbar.make(binding.root, R.string.order_cancel_failed, Snackbar.LENGTH_SHORT).show()
            return
        }
        if (!order.status.equals("Pending", ignoreCase = true) || order.id in busyOrderIds) {
            return
        }

        setOrderBusy(order.id, true)
        val shortId = order.id.takeLast(6).uppercase(Locale.ROOT)
        val updates = mapOf(
            "status" to "Cancelled",
            "updatedAt" to System.currentTimeMillis()
        )
        db.collection("orders").document(order.id)
            .update(updates)
            .addOnSuccessListener {
                setOrderBusy(order.id, false)
                if (isAdded && _binding != null) {
                    Snackbar.make(
                        binding.root,
                        getString(R.string.order_cancelled_success, shortId),
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to cancel order ${order.id}", e)
                setOrderBusy(order.id, false)
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, R.string.order_cancel_failed, Snackbar.LENGTH_LONG).show()
                }
            }
    }

    private fun reorderItems(order: OrderItem) {
        if (order.id in busyOrderIds) return
        val lines = order.items.map { it.toParsedOrderLine() }.filter { it.id.isNotBlank() }
        if (lines.isEmpty()) {
            Snackbar.make(binding.root, R.string.reorder_unavailable, Snackbar.LENGTH_SHORT).show()
            return
        }

        setOrderBusy(order.id, true)
        val appContext = requireContext().applicationContext

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val ids = lines.map { it.id }.distinct()
                val freshFoods = foodRepo.fetchFoodsByIds(ids).associateBy { it.id }

                var addedCount = 0
                var skippedCount = 0
                lines.forEach { line ->
                    val fresh = freshFoods[line.id]
                    if (fresh != null) {
                        CartManager.addToCart(
                            appContext,
                            fresh.copy(quantity = line.quantity.coerceIn(1, 99))
                        )
                        addedCount++
                    } else {
                        skippedCount++
                    }
                }

                if (!isAdded || _binding == null) return@launch
                if (addedCount == 0) {
                    Snackbar.make(binding.root, R.string.reorder_unavailable, Snackbar.LENGTH_SHORT).show()
                } else {
                    val message = if (skippedCount > 0) {
                        getString(R.string.reorder_partial_cart, addedCount, skippedCount)
                    } else {
                        getString(R.string.reorder_added_cart, addedCount)
                    }
                    Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
                    // Jump straight to Cart tab (Index 1)
                    requireActivity().findViewById<ViewPager2>(R.id.viewPager)
                        ?.setCurrentItem(1, true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Reorder failed for order ${order.id}", e)
                if (isAdded && _binding != null) {
                    Snackbar.make(binding.root, R.string.reorder_failed, Snackbar.LENGTH_SHORT).show()
                }
            } finally {
                setOrderBusy(order.id, false)
            }
        }
    }

    private fun setOrderBusy(orderId: String, busy: Boolean) {
        if (busy) busyOrderIds.add(orderId) else busyOrderIds.remove(orderId)
        if (::orderAdapter.isInitialized) {
            orderAdapter.setBusyOrders(busyOrderIds.toSet())
        }
    }

    private fun showLoadingState() {
        binding.apply {
            loadingState.isVisible = true
            progressBar.isVisible = true
            emptyState.isVisible = false
            swipeRefreshLayout.isVisible = false
        }
    }

    private fun showErrorState(error: String) {
        isErrorState = true
        binding.apply {
            loadingState.isVisible = false
            emptyState.isVisible = true
            swipeRefreshLayout.isVisible = false

            emptyIcon.setImageResource(R.drawable.ic_error)
            emptyTitle.text = getString(R.string.error_loading_orders_title)
            emptyDescription.text = error
            btnAction.text = getString(R.string.retry)
        }
    }

    private fun showEmptyState(filteredEmpty: Boolean) {
        isErrorState = false
        binding.apply {
            loadingState.isVisible = false
            emptyState.isVisible = true
            swipeRefreshLayout.isVisible = false

            emptyIcon.setImageResource(R.drawable.ic_empty_orders)
            if (filteredEmpty) {
                emptyTitle.text = getString(R.string.no_filtered_orders)
                emptyDescription.text = getString(R.string.no_filtered_orders_hint)
                btnAction.text = getString(R.string.clear_filters)
            } else {
                emptyTitle.text = getString(R.string.no_orders_found)
                emptyDescription.text = getString(R.string.you_dont_orders_yet)
                btnAction.text = getString(R.string.start_shopping)
            }
        }
    }

    private fun showContentState(orders: List<OrderItem>) {
        binding.apply {
            loadingState.isVisible = false
            emptyState.isVisible = false
            swipeRefreshLayout.isVisible = true
            orderAdapter.updateOrders(orders)
        }
    }
}
