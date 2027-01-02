// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.adapter

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.model.FoodItem
import com.foodordering.krishnafoods.admin.model.Order
import com.foodordering.krishnafoods.admin.util.UserCache
import com.foodordering.krishnafoods.admin.util.copyToClipboard
import com.foodordering.krishnafoods.admin.util.dialCustomer
import com.foodordering.krishnafoods.admin.util.effectiveUnitPrice
import com.foodordering.krishnafoods.admin.util.formatRelativeOrderTime
import com.foodordering.krishnafoods.admin.util.formatRupees
import com.foodordering.krishnafoods.admin.util.loadUrl
import com.foodordering.krishnafoods.admin.util.openAddressInMaps
import com.foodordering.krishnafoods.admin.util.resolveOrderStatusColors
import com.foodordering.krishnafoods.admin.util.shareOrderSummary
import com.foodordering.krishnafoods.admin.util.showRejectOrderDialog
import com.foodordering.krishnafoods.admin.util.toShopInitials
import com.foodordering.krishnafoods.admin.util.totalItemUnits
import com.foodordering.krishnafoods.databinding.AdminItemOrderBinding
import com.foodordering.krishnafoods.databinding.AdminItemOrderProductBinding
import java.util.Locale

// Define Actions clearly
enum class OrderAction { ACCEPT, REJECT, DELIVER }

class OrderAdapter(
    private var orderList: MutableList<Order>,
    private val context: Context,
    private val onAction: (Order, OrderAction, String?) -> Unit,
    private val onItemClick: (Order) -> Unit
) : RecyclerView.Adapter<OrderAdapter.OrderViewHolder>() {

    companion object {
        private const val MAX_PREVIEW_ITEMS = 3
    }

    private var updatingOrderIds: Set<String> = emptySet()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val binding = AdminItemOrderBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return OrderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(orderList[position])
    }

    override fun getItemCount(): Int = orderList.size

    fun updateList(newOrders: List<Order>) {
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = orderList.size
            override fun getNewListSize() = newOrders.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                orderList[oldItemPosition].orderId == newOrders[newItemPosition].orderId

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                orderList[oldItemPosition] == newOrders[newItemPosition]
        })
        orderList.clear()
        orderList.addAll(newOrders)
        diff.dispatchUpdatesTo(this)
    }

    fun setUpdatingOrders(newUpdatingIds: Set<String>) {
        if (updatingOrderIds == newUpdatingIds) return
        val changedIds = (updatingOrderIds - newUpdatingIds) + (newUpdatingIds - updatingOrderIds)
        updatingOrderIds = newUpdatingIds
        orderList.forEachIndexed { index, order ->
            if (order.orderId in changedIds) {
                notifyItemChanged(index)
            }
        }
    }

    inner class OrderViewHolder(private val binding: AdminItemOrderBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val inflater: LayoutInflater = LayoutInflater.from(context)

        fun bind(order: Order) {
            binding.apply {
                root.tag = order.orderId
                val shortId = order.orderId.takeLast(6).uppercase(Locale.ROOT)
                val isUpdating = order.orderId in updatingOrderIds

                // 1. Header: ID + relative time + status pill
                textOrderId.text = context.getString(R.string.order_short_id_format, shortId)
                textOrderDate.text = order.orderDate.formatRelativeOrderTime(context)
                orderIdContainer.setOnClickListener {
                    copyToClipboard(
                        context,
                        "Order ID",
                        order.orderId,
                        context.getString(R.string.copied_order_id, shortId)
                    )
                }

                val (statusBgRes, statusTextRes) = resolveOrderStatusColors(order.status)
                val statusBgColor = ContextCompat.getColor(context, statusBgRes)
                val statusTextColor = ContextCompat.getColor(context, statusTextRes)
                textOrderStatus.text = order.status
                textOrderStatus.setTextColor(statusTextColor)
                statusPillContainer.backgroundTintList = ColorStateList.valueOf(statusBgColor)
                statusDot.backgroundTintList = ColorStateList.valueOf(statusTextColor)

                // 2. Shop, customer & amount
                val shopDisplay = order.shopName.ifBlank { context.getString(R.string.no_shop_name) }
                shopAvatar.text = shopDisplay.toShopInitials()
                textShopName.text = shopDisplay

                val totalUnits = order.totalItemUnits().coerceAtLeast(order.items.size)
                textTotalAmount.text = formatRupees(order.totalAmount)
                textItemCount.text = context.resources.getQuantityString(
                    R.plurals.cart_items_count, totalUnits, totalUnits
                )

                // Show user name + phone subtitle cleanly, hydrating from UserCache when blank
                fun renderCustomerSubtitle(name: String) {
                    val phonePart = order.contact.takeIf { it.isNotBlank() }
                    textUserName.text = listOfNotNull(
                        name.takeIf { it.isNotBlank() },
                        phonePart
                    ).joinToString(" · ").ifBlank { context.getString(R.string.no_data) }
                }

                renderCustomerSubtitle(order.userName)
                textUserAddress.text = order.address.ifBlank { context.getString(R.string.no_data) }
                addressRow.isVisible = order.address.isNotBlank()

                if (order.userId.isNotBlank() && (order.userName.isBlank() || order.address.isBlank())) {
                    UserCache.getUserDetails(order.userId) { name, address ->
                        if (root.tag == order.orderId) {
                            if (order.userName.isBlank()) {
                                renderCustomerSubtitle(name)
                            }
                            if (order.address.isBlank() && address.isNotBlank()) {
                                textUserAddress.text = address
                                addressRow.isVisible = true
                            }
                        }
                    }
                }

                // 3. Compact item preview rows (up to 3)
                populateFoodItems(order.items)

                // 4. Rejection Reason Banner
                val isRejected = order.isRejected()
                val hasReason = isRejected && !order.rejectionReason.isNullOrBlank()
                rejectionBanner.isVisible = hasReason
                if (hasReason) {
                    textRejectionReason.text =
                        context.getString(R.string.reason_format, order.rejectionReason)
                }

                // 5. Quick utility icons
                val hasPhone = order.contact.isNotBlank()
                btnCall.isEnabled = hasPhone
                btnCall.alpha = if (hasPhone) 1f else 0.4f
                btnCall.setOnClickListener { dialCustomer(context, order.contact) }

                val hasAddress = order.address.isNotBlank()
                btnMaps.isEnabled = hasAddress
                btnMaps.alpha = if (hasAddress) 1f else 0.4f
                btnMaps.setOnClickListener { openAddressInMaps(context, order.address) }

                btnShare.setOnClickListener { shareOrderSummary(context, order) }

                // 6. Contextual Action Buttons + Updating State
                setupButtons(order, isUpdating)

                root.setOnClickListener { onItemClick(order) }
                itemsBox.setOnClickListener { onItemClick(order) }
                viewDetailsPill.setOnClickListener { onItemClick(order) }
            }
        }

        private fun populateFoodItems(items: List<FoodItem>) {
            binding.itemsTableContainer.removeAllViews()
            if (items.isEmpty()) {
                val emptyView = TextView(context).apply {
                    text = context.getString(R.string.no_items)
                    setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                    textSize = 12f
                    setPadding(24, 16, 24, 16)
                }
                binding.itemsTableContainer.addView(emptyView)
                binding.textMoreItems.isVisible = false
                return
            }

            val previewItems = items.take(MAX_PREVIEW_ITEMS)
            previewItems.forEachIndexed { idx, item ->
                val row = AdminItemOrderProductBinding.inflate(
                    inflater, binding.itemsTableContainer, true
                )
                val unitPrice = item.effectiveUnitPrice()
                val qty = item.quantity.coerceAtLeast(1)

                val hasImage = !item.imgUrl.isNullOrBlank()
                row.itemImage.isVisible = hasImage
                if (hasImage) row.itemImage.loadUrl(item.imgUrl)
                row.itemName.text = item.name.ifBlank { context.getString(R.string.unknown_item) }
                row.itemWeight.isVisible = item.weight.isNotBlank()
                row.itemWeight.text = item.weight
                row.itemUnitCalc.text = context.getString(R.string.unit_price_each, unitPrice)
                row.itemQtyBadge.text = context.getString(R.string.qty_multiplier_format, qty)
                row.itemPrice.text = formatRupees(unitPrice * qty)

                if (idx < previewItems.lastIndex) {
                    val divider = View(context).apply {
                        layoutParams = ViewGroup.MarginLayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, 1
                        ).apply {
                            val h = (10 * context.resources.displayMetrics.density).toInt()
                            marginStart = h
                            marginEnd = h
                        }
                        setBackgroundColor(ContextCompat.getColor(context, R.color.divider_subtle))
                    }
                    binding.itemsTableContainer.addView(divider)
                }
            }

            val remaining = items.size - previewItems.size
            binding.textMoreItems.isVisible = remaining > 0
            if (remaining > 0) {
                binding.textMoreItems.text = if (remaining == 1) {
                    context.getString(R.string.more_items_single)
                } else {
                    context.getString(R.string.more_items_format, remaining)
                }
            }
        }

        private fun setupButtons(order: Order, isUpdating: Boolean) {
            binding.apply {
                val isPending = order.status.equals(Order.STATUS_PENDING, ignoreCase = true)
                val isAccepted = order.status.equals(Order.STATUS_ACCEPTED, ignoreCase = true)
                val hasActions = isPending || isAccepted

                orderActionProgress.isVisible = isUpdating
                btnContainer.isVisible = hasActions && !isUpdating
                viewDetailsPill.isVisible = !hasActions && !isUpdating

                btnAcceptOrder.isVisible = isPending
                btnRejectOrder.isVisible = isPending
                btnDeliverOrder.isVisible = isAccepted

                btnAcceptOrder.setOnClickListener {
                    if (!isUpdating) onAction(order, OrderAction.ACCEPT, null)
                }
                btnDeliverOrder.setOnClickListener {
                    if (!isUpdating) onAction(order, OrderAction.DELIVER, null)
                }
                btnRejectOrder.setOnClickListener {
                    if (!isUpdating) {
                        showRejectOrderDialog(context, order) { reason ->
                            onAction(order, OrderAction.REJECT, reason)
                        }
                    }
                }
            }
        }
    }
}
