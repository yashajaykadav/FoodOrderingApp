// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.adapter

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
import com.foodordering.krishnafoods.admin.util.formatRelativeOrderTime
import com.foodordering.krishnafoods.admin.util.formatRupees
import com.foodordering.krishnafoods.admin.util.loadUrl
import com.foodordering.krishnafoods.admin.util.resolveOrderStatusColors
import com.foodordering.krishnafoods.databinding.AdminItemOrderProductBinding
import com.foodordering.krishnafoods.databinding.UserItemOrderBinding
import com.foodordering.krishnafoods.user.util.computeUserOrderSummary
import com.foodordering.krishnafoods.user.util.toParsedOrderLine
import com.foodordering.krishnafoods.user.viewmodel.OrderItem
import java.util.Locale

class OrderAdapter(
    private var orders: List<OrderItem>,
    private val onCancelClick: (OrderItem) -> Unit,
    private val onReorderClick: (OrderItem) -> Unit = {},
    private val onItemClick: (OrderItem) -> Unit = {}
) : RecyclerView.Adapter<OrderAdapter.OrderViewHolder>() {

    companion object {
        private const val MAX_PREVIEW_ITEMS = 3
    }

    private var busyOrderIds: Set<String> = emptySet()

    inner class OrderViewHolder(private val binding: UserItemOrderBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val inflater: LayoutInflater = LayoutInflater.from(binding.root.context)

        fun bind(order: OrderItem) {
            val context = binding.root.context
            val shortId = order.id.takeLast(6).uppercase(Locale.ROOT)
            val isBusy = order.id in busyOrderIds
            val summary = order.computeUserOrderSummary()

            binding.apply {
                // Header: #ID + relative time + tinted status pill
                orderIdText.text = context.getString(R.string.order_short_id_format, shortId)
                orderDate.text = order.orderDate.formatRelativeOrderTime(context)

                val (statusBgRes, statusTextRes) = resolveOrderStatusColors(order.status)
                val statusBgColor = ContextCompat.getColor(context, statusBgRes)
                val statusTextColor = ContextCompat.getColor(context, statusTextRes)
                orderStatus.text = order.status
                orderStatus.setTextColor(statusTextColor)
                statusPill.backgroundTintList = ColorStateList.valueOf(statusBgColor)
                statusDot.backgroundTintList = ColorStateList.valueOf(statusTextColor)

                // Items preview (up to 3)
                orderItemsContainer.removeAllViews()
                if (order.items.isEmpty()) {
                    val emptyView = TextView(context).apply {
                        text = context.getString(R.string.no_items)
                        setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                        textSize = 12f
                        setPadding(24, 16, 24, 16)
                    }
                    orderItemsContainer.addView(emptyView)
                    textMoreItems.isVisible = false
                } else {
                    val previewItems = order.items.take(MAX_PREVIEW_ITEMS)
                    previewItems.forEachIndexed { idx, raw ->
                        val line = raw.toParsedOrderLine()
                        val row = AdminItemOrderProductBinding.inflate(
                            inflater, orderItemsContainer, true
                        )
                        val hasImage = line.imageUrl.isNotBlank()
                        row.itemImage.isVisible = hasImage
                        if (hasImage) row.itemImage.loadUrl(line.imageUrl)
                        row.itemName.text = line.name
                        row.itemWeight.isVisible = line.weight.isNotBlank()
                        row.itemWeight.text = line.weight
                        row.itemUnitCalc.text =
                            context.getString(R.string.unit_price_each, line.effectiveUnitPrice)
                        row.itemQtyBadge.text =
                            context.getString(R.string.qty_multiplier_format, line.quantity)
                        row.itemPrice.text = formatRupees(line.effectiveUnitPrice * line.quantity)

                        if (idx < previewItems.lastIndex) {
                            val divider = View(context).apply {
                                layoutParams = ViewGroup.MarginLayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, 1
                                ).apply {
                                    val h = (10 * context.resources.displayMetrics.density).toInt()
                                    marginStart = h
                                    marginEnd = h
                                }
                                setBackgroundColor(
                                    ContextCompat.getColor(context, R.color.divider_subtle)
                                )
                            }
                            orderItemsContainer.addView(divider)
                        }
                    }

                    val remaining = order.items.size - previewItems.size
                    textMoreItems.isVisible = remaining > 0
                    if (remaining > 0) {
                        textMoreItems.text = if (remaining == 1) {
                            context.getString(R.string.more_items_single)
                        } else {
                            context.getString(R.string.more_items_format, remaining)
                        }
                    }
                }

                // Rejection reason banner
                val isRejected = order.status.equals("Rejected", ignoreCase = true)
                val hasReason = isRejected && !order.rejectionReason.isNullOrBlank()
                rejectionBanner.isVisible = hasReason
                if (hasReason) {
                    rejectionReason.text =
                        context.getString(R.string.reason_format, order.rejectionReason)
                }

                // Summary totals
                totalAmount.text = formatRupees(summary.finalTotal)
                itemCountText.text = context.resources.getQuantityString(
                    R.plurals.cart_items_count,
                    summary.totalUnits,
                    summary.totalUnits
                )
                savingsBadge.isVisible = summary.discountTotal > 0
                if (summary.discountTotal > 0) {
                    savingsBadge.text =
                        context.getString(R.string.order_saved_amount, summary.discountTotal)
                }

                // Contextual footer actions
                val isPending = order.status.equals("Pending", ignoreCase = true)
                val isAccepted = order.status.equals("Accepted", ignoreCase = true)

                reorderProgress.isVisible = isBusy
                btnCancelOrder.isVisible = isPending && !isBusy
                btnViewDetails.isVisible = (isPending || isAccepted) && !isBusy
                btnReorder.isVisible = (!isPending && !isAccepted) && !isBusy

                btnCancelOrder.setOnClickListener {
                    if (!isBusy) onCancelClick(order)
                }
                btnReorder.setOnClickListener {
                    if (!isBusy) onReorderClick(order)
                }
                btnViewDetails.setOnClickListener { onItemClick(order) }
                itemsBox.setOnClickListener { onItemClick(order) }
                root.setOnClickListener { onItemClick(order) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val binding = UserItemOrderBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return OrderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(orders[position])
    }

    override fun getItemCount(): Int = orders.size

    fun updateOrders(newOrders: List<OrderItem>) {
        val diffCallback = object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = orders.size
            override fun getNewListSize(): Int = newOrders.size
            override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean =
                orders[oldPos].id == newOrders[newPos].id

            override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean =
                orders[oldPos] == newOrders[newPos]
        }
        val diffResult = DiffUtil.calculateDiff(diffCallback)
        orders = newOrders
        diffResult.dispatchUpdatesTo(this)
    }

    fun setBusyOrders(newBusyIds: Set<String>) {
        if (busyOrderIds == newBusyIds) return
        val changed = (busyOrderIds - newBusyIds) + (newBusyIds - busyOrderIds)
        busyOrderIds = newBusyIds
        orders.forEachIndexed { index, order ->
            if (order.id in changed) {
                notifyItemChanged(index)
            }
        }
    }
}
