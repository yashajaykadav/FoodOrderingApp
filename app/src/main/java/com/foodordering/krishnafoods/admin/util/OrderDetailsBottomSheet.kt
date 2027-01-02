// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.util

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.OrderAction
import com.foodordering.krishnafoods.admin.model.Order
import com.foodordering.krishnafoods.databinding.AdminItemOrderProductBinding
import com.foodordering.krishnafoods.databinding.DialogOrderDetailsBinding
import com.foodordering.krishnafoods.databinding.DialogRejectOrderBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

fun showRejectOrderDialog(
    context: Context,
    order: Order,
    onConfirm: (reason: String) -> Unit
) {
    val rejectBinding = DialogRejectOrderBinding.inflate(LayoutInflater.from(context))
    val shortId = order.orderId.takeLast(6).uppercase(Locale.ROOT)
    rejectBinding.tvRejectSubtitle.text = context.getString(R.string.reject_subtitle, shortId)

    rejectBinding.chipGroupReasons.setOnCheckedStateChangeListener { group, checkedIds ->
        val chipId = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
        val chip = group.findViewById<Chip>(chipId) ?: return@setOnCheckedStateChangeListener
        rejectBinding.editRejectReason.setText(chip.text)
        rejectBinding.editRejectReason.setSelection(chip.text.length)
        rejectBinding.inputLayoutRejectReason.error = null
    }

    val dialog = MaterialAlertDialogBuilder(context)
        .setTitle(R.string.reject_order_title)
        .setView(rejectBinding.root)
        .setNegativeButton(R.string.cancel, null)
        .setPositiveButton(R.string.reject, null)
        .create()

    dialog.setOnShowListener {
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val reason = rejectBinding.editRejectReason.text?.toString()?.trim().orEmpty()
            if (reason.isEmpty()) {
                rejectBinding.inputLayoutRejectReason.error =
                    context.getString(R.string.reject_reason_required)
                return@setOnClickListener
            }
            dialog.dismiss()
            onConfirm(reason)
        }
    }
    dialog.show()
}

fun showOrderDetailsBottomSheet(
    context: Context,
    order: Order,
    onAction: (Order, OrderAction, String?) -> Unit
) {
    val sheet = BottomSheetDialog(context, R.style.BottomSheetDialogRounded)
    val binding = DialogOrderDetailsBinding.inflate(LayoutInflater.from(context))
    sheet.setContentView(binding.root)

    val shortId = order.orderId.takeLast(6).uppercase(Locale.ROOT)
    binding.sheetOrderId.text = context.getString(R.string.order_short_id_format, shortId)
    binding.sheetOrderDate.text = order.orderDate.formatToReadableDate()

    binding.copyOrderIdRow.setOnClickListener {
        copyToClipboard(
            context,
            "Order ID",
            order.orderId,
            context.getString(R.string.copied_order_id, shortId)
        )
    }

    // Status pill
    val (statusBg, statusText) = resolveOrderStatusColors(order.status)
    binding.sheetStatusPill.backgroundTintList =
        ColorStateList.valueOf(ContextCompat.getColor(context, statusBg))
    binding.sheetStatusDot.backgroundTintList =
        ColorStateList.valueOf(ContextCompat.getColor(context, statusText))
    binding.sheetOrderStatus.text = order.status
    binding.sheetOrderStatus.setTextColor(ContextCompat.getColor(context, statusText))

    // Timeline
    bindTimeline(context, binding, order.status)

    // Rejection banner
    val isRejected = order.isRejected()
    binding.sheetRejectionCard.isVisible = isRejected && !order.rejectionReason.isNullOrBlank()
    if (binding.sheetRejectionCard.isVisible) {
        binding.sheetRejectionText.text =
            context.getString(R.string.reason_format, order.rejectionReason)
    }

    // Customer & Shop info
    val shopDisplay = order.shopName.ifBlank { context.getString(R.string.no_shop_name) }
    binding.sheetShopAvatar.text = shopDisplay.toShopInitials()
    binding.sheetShopName.text = shopDisplay
    binding.sheetCustomerName.text = order.userName.ifBlank { context.getString(R.string.loading_message) }
    binding.sheetAddress.text = order.address.ifBlank { context.getString(R.string.no_data) }
    binding.sheetPhone.text = order.contact.ifBlank { context.getString(R.string.no_data) }

    var isSheetDismissed = false
    sheet.setOnDismissListener { isSheetDismissed = true }

    if (order.userId.isNotBlank()) {
        UserCache.getUserDetails(order.userId) { name, address ->
            if (!isSheetDismissed) {
                binding.sheetCustomerName.text = name
                if (order.address.isBlank()) {
                    binding.sheetAddress.text = address
                }
            }
        }
    }

    // Quick actions
    binding.sheetBtnCall.isEnabled = order.contact.isNotBlank()
    binding.sheetBtnCall.setOnClickListener { dialCustomer(context, order.contact) }

    binding.sheetBtnMaps.isEnabled = order.address.isNotBlank()
    binding.sheetBtnMaps.setOnClickListener { openAddressInMaps(context, order.address) }

    binding.sheetBtnShare.setOnClickListener { shareOrderSummary(context, order) }

    // Items list
    val totalUnits = order.totalItemUnits()
    binding.sheetItemCountPill.text = context.resources.getQuantityString(
        R.plurals.cart_items_count,
        totalUnits.coerceAtLeast(order.items.size),
        totalUnits.coerceAtLeast(order.items.size)
    )

    val inflater = LayoutInflater.from(context)
    binding.sheetItemsContainer.removeAllViews()
    order.items.forEach { item ->
        val row = AdminItemOrderProductBinding.inflate(inflater, binding.sheetItemsContainer, true)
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
    }

    // Bill summary
    val bill = order.computeBillBreakdown()
    binding.sheetMrpTotal.text = formatRupees(bill.mrpTotal)
    binding.sheetDiscountRow.isVisible = bill.discountTotal > 0
    if (bill.discountTotal > 0) {
        binding.sheetDiscountTotal.text =
            context.getString(R.string.discount_negative, bill.discountTotal)
    }
    binding.sheetGrandTotal.text = formatRupees(bill.finalTotal)

    // Action bar
    val isPending = order.status.equals(Order.STATUS_PENDING, ignoreCase = true)
    val isAccepted = order.status.equals(Order.STATUS_ACCEPTED, ignoreCase = true)
    binding.sheetActionBar.isVisible = isPending || isAccepted
    binding.sheetBtnAccept.isVisible = isPending
    binding.sheetBtnReject.isVisible = isPending
    binding.sheetBtnDeliver.isVisible = isAccepted

    binding.sheetBtnAccept.setOnClickListener {
        sheet.dismiss()
        onAction(order, OrderAction.ACCEPT, null)
    }
    binding.sheetBtnReject.setOnClickListener {
        showRejectOrderDialog(context, order) { reason ->
            sheet.dismiss()
            onAction(order, OrderAction.REJECT, reason)
        }
    }
    binding.sheetBtnDeliver.setOnClickListener {
        sheet.dismiss()
        onAction(order, OrderAction.DELIVER, null)
    }

    // Ensure proper height cap and expand nicely
    sheet.setOnShowListener {
        val bottomSheet =
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                ?: return@setOnShowListener
        bottomSheet.setBackgroundResource(android.R.color.transparent)
        val behavior = BottomSheetBehavior.from(bottomSheet)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        val maxHeight = (context.resources.displayMetrics.heightPixels * 0.9f).toInt()
        if (binding.root.layoutParams != null) {
            binding.root.layoutParams.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        }
        bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
            height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        }
        binding.root.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View?, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                binding.root.removeOnLayoutChangeListener(this)
                if (binding.root.height > maxHeight) {
                    binding.root.layoutParams.height = maxHeight
                    binding.root.requestLayout()
                }
            }
        })
    }

    // Handle bottom system bar inset cleanly for edge-to-edge devices
    val baseFooterPadding = (16 * context.resources.displayMetrics.density).toInt()
    ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
        val navBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
        binding.sheetActionBar.updatePadding(bottom = baseFooterPadding + navBottom)
        insets
    }

    sheet.show()
}

private fun bindTimeline(context: Context, binding: DialogOrderDetailsBinding, status: String) {
    val activeGreen = ContextCompat.getColor(context, R.color.status_delivered_text)
    val activeBlue = ContextCompat.getColor(context, R.color.status_accepted_text)
    val activeRed = ContextCompat.getColor(context, R.color.status_rejected_text)
    val inactive = ContextCompat.getColor(context, R.color.divider_subtle)
    val primaryText = ContextCompat.getColor(context, R.color.text_primary)
    val secondaryText = ContextCompat.getColor(context, R.color.text_secondary)

    when {
        status.equals(Order.STATUS_REJECTED, ignoreCase = true) -> {
            binding.stepAcceptedGroup.isVisible = false
            binding.stepLine2.isVisible = false
            binding.stepLabel3.text = context.getString(R.string.step_rejected)
            binding.stepDot1.backgroundTintList = ColorStateList.valueOf(activeRed)
            binding.stepLine1.setBackgroundColor(activeRed)
            binding.stepDot3.backgroundTintList = ColorStateList.valueOf(activeRed)
            binding.stepLabel1.setTextColor(primaryText)
            binding.stepLabel3.setTextColor(activeRed)
        }
        status.equals(Order.STATUS_DELIVERED, ignoreCase = true) -> {
            binding.stepAcceptedGroup.isVisible = true
            binding.stepLine2.isVisible = true
            binding.stepLabel3.text = context.getString(R.string.step_delivered)
            binding.stepDot1.backgroundTintList = ColorStateList.valueOf(activeGreen)
            binding.stepLine1.setBackgroundColor(activeGreen)
            binding.stepDot2.backgroundTintList = ColorStateList.valueOf(activeGreen)
            binding.stepLine2.setBackgroundColor(activeGreen)
            binding.stepDot3.backgroundTintList = ColorStateList.valueOf(activeGreen)
            binding.stepLabel1.setTextColor(primaryText)
            binding.stepLabel2.setTextColor(primaryText)
            binding.stepLabel3.setTextColor(activeGreen)
        }
        status.equals(Order.STATUS_ACCEPTED, ignoreCase = true) -> {
            binding.stepAcceptedGroup.isVisible = true
            binding.stepLine2.isVisible = true
            binding.stepLabel3.text = context.getString(R.string.step_delivered)
            binding.stepDot1.backgroundTintList = ColorStateList.valueOf(activeBlue)
            binding.stepLine1.setBackgroundColor(activeBlue)
            binding.stepDot2.backgroundTintList = ColorStateList.valueOf(activeBlue)
            binding.stepLine2.setBackgroundColor(inactive)
            binding.stepDot3.backgroundTintList = ColorStateList.valueOf(inactive)
            binding.stepLabel1.setTextColor(primaryText)
            binding.stepLabel2.setTextColor(activeBlue)
            binding.stepLabel3.setTextColor(secondaryText)
        }
        else -> {
            val activeAmber = ContextCompat.getColor(context, R.color.status_pending_text)
            binding.stepAcceptedGroup.isVisible = true
            binding.stepLine2.isVisible = true
            binding.stepLabel3.text = context.getString(R.string.step_delivered)
            binding.stepDot1.backgroundTintList = ColorStateList.valueOf(activeAmber)
            binding.stepLine1.setBackgroundColor(inactive)
            binding.stepDot2.backgroundTintList = ColorStateList.valueOf(inactive)
            binding.stepLine2.setBackgroundColor(inactive)
            binding.stepDot3.backgroundTintList = ColorStateList.valueOf(inactive)
            binding.stepLabel1.setTextColor(activeAmber)
            binding.stepLabel2.setTextColor(secondaryText)
            binding.stepLabel3.setTextColor(secondaryText)
        }
    }
}
