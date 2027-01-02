// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodordering.krishnafoods.admin.adapter.OrderAction
import com.foodordering.krishnafoods.admin.message.NotificationService
import com.foodordering.krishnafoods.admin.model.Order
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OrderSortOption {
    NEWEST,
    OLDEST,
    HIGHEST_VALUE,
    LOWEST_VALUE
}

data class OrderStatusCounts(
    val all: Int = 0,
    val pending: Int = 0,
    val accepted: Int = 0,
    val delivered: Int = 0,
    val rejected: Int = 0
)

data class OrdersUiState(
    val orders: List<Order> = emptyList(),
    val counts: OrderStatusCounts = OrderStatusCounts(),
    val selectedStatus: String? = null,
    val sortOption: OrderSortOption = OrderSortOption.NEWEST,
    val filteredTotalAmount: Int = 0,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class AllOrdersViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "AllOrdersViewModel"
    }

    private val db = FirebaseFirestore.getInstance()
    private var listener: ListenerRegistration? = null
    private val notificationService = NotificationService()

    private val _rawOrders = MutableStateFlow<List<Order>>(emptyList())
    private val _statusFilter = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(OrderSortOption.NEWEST)
    private val _isLoading = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _updatingOrderIds = MutableStateFlow<Set<String>>(emptySet())
    val updatingOrderIds: StateFlow<Set<String>> = _updatingOrderIds.asStateFlow()

    val uiState: StateFlow<OrdersUiState> = combine(
        _rawOrders,
        _statusFilter,
        _searchQuery,
        _sortOption,
        _isLoading,
        _errorMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allOrders = values[0] as List<Order>
        val selectedStatus = values[1] as String?
        val query = values[2] as String
        val sort = values[3] as OrderSortOption
        val isLoading = values[4] as Boolean
        val error = values[5] as String?

        val counts = OrderStatusCounts(
            all = allOrders.size,
            pending = allOrders.count { it.status.equals(Order.STATUS_PENDING, ignoreCase = true) },
            accepted = allOrders.count { it.status.equals(Order.STATUS_ACCEPTED, ignoreCase = true) },
            delivered = allOrders.count { it.status.equals(Order.STATUS_DELIVERED, ignoreCase = true) },
            rejected = allOrders.count { it.status.equals(Order.STATUS_REJECTED, ignoreCase = true) }
        )

        val statusFiltered = if (selectedStatus == null) {
            allOrders
        } else {
            allOrders.filter { it.status.equals(selectedStatus, ignoreCase = true) }
        }

        val trimmed = query.trim()
        val searchFiltered = if (trimmed.isEmpty()) {
            statusFiltered
        } else {
            statusFiltered.filter { order ->
                order.shopName.contains(trimmed, ignoreCase = true) ||
                    order.orderId.contains(trimmed, ignoreCase = true) ||
                    order.userName.contains(trimmed, ignoreCase = true) ||
                    order.contact.contains(trimmed, ignoreCase = true) ||
                    order.address.contains(trimmed, ignoreCase = true) ||
                    order.items.any { item -> item.name.contains(trimmed, ignoreCase = true) }
            }
        }

        val sorted = when (sort) {
            OrderSortOption.NEWEST -> searchFiltered.sortedByDescending { it.orderDate }
            OrderSortOption.OLDEST -> searchFiltered.sortedBy { it.orderDate }
            OrderSortOption.HIGHEST_VALUE -> searchFiltered.sortedByDescending { it.totalAmount }
            OrderSortOption.LOWEST_VALUE -> searchFiltered.sortedBy { it.totalAmount }
        }

        OrdersUiState(
            orders = sorted,
            counts = counts,
            selectedStatus = selectedStatus,
            sortOption = sort,
            filteredTotalAmount = sorted.sumOf { it.totalAmount },
            isLoading = isLoading,
            errorMessage = error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrdersUiState())

    init {
        attachOrdersListener()
    }

    fun refresh() {
        attachOrdersListener()
    }

    private fun attachOrdersListener() {
        listener?.remove()
        _isLoading.value = true
        _errorMessage.value = null

        listener = db.collection("orders")
            .orderBy("orderDate", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Failed to listen to orders", error)
                    _isLoading.value = false
                    _errorMessage.value = error.localizedMessage ?: "Failed to load orders"
                    return@addSnapshotListener
                }

                val parsedOrders = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Order.fromDocument(doc)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to parse order ${doc.id}", e)
                        null
                    }
                } ?: emptyList()

                _rawOrders.value = parsedOrders
                _isLoading.value = false
                _errorMessage.value = null
            }
    }

    fun setStatusFilter(status: String?) {
        _statusFilter.value = status
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: OrderSortOption) {
        _sortOption.value = option
    }

    fun updateOrderStatus(
        order: Order,
        action: OrderAction,
        reason: String?,
        onResult: (Boolean) -> Unit
    ) {
        val orderId = order.orderId
        if (orderId.isBlank() || _updatingOrderIds.value.contains(orderId)) {
            onResult(false)
            return
        }

        val newStatus = when (action) {
            OrderAction.ACCEPT -> Order.STATUS_ACCEPTED
            OrderAction.DELIVER -> Order.STATUS_DELIVERED
            OrderAction.REJECT -> Order.STATUS_REJECTED
        }

        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to System.currentTimeMillis()
        )
        if (action == OrderAction.REJECT && !reason.isNullOrBlank()) {
            updates["rejectionReason"] = reason.trim()
        }

        _updatingOrderIds.update { it + orderId }

        db.collection("orders").document(orderId)
            .update(updates)
            .addOnSuccessListener {
                _updatingOrderIds.update { it - orderId }
                onResult(true)

                viewModelScope.launch {
                    try {
                        notificationService.sendOrderStatusNotification(
                            userId = order.userId,
                            orderId = orderId,
                            status = newStatus,
                            reason = reason?.trim()
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Notification failed for order $orderId", e)
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to update order $orderId to $newStatus", e)
                _updatingOrderIds.update { it - orderId }
                onResult(false)
            }
    }

    override fun onCleared() {
        super.onCleared()
        listener?.remove()
    }
}
