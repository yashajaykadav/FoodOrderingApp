// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.util

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.util.copyToClipboard
import com.foodordering.krishnafoods.admin.util.formatRupees
import com.foodordering.krishnafoods.admin.util.formatToReadableDate
import com.foodordering.krishnafoods.admin.util.loadUrl
import com.foodordering.krishnafoods.admin.util.resolveOrderStatusColors
import com.foodordering.krishnafoods.databinding.AdminItemOrderProductBinding
import com.foodordering.krishnafoods.databinding.DialogUserOrderDetailsBinding
import com.foodordering.krishnafoods.user.viewmodel.OrderItem
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.util.Locale

data class ParsedOrderLine(
    val id: String,
    val name: String,
    val weight: String,
    val imageUrl: String,
    val originalPrice: Int,
    val offerPrice: Int,
    val quantity: Int
) {
    val effectiveUnitPrice: Int
        get() = if (offerPrice in 1 until originalPrice) offerPrice else originalPrice.coerceAtLeast(offerPrice).coerceAtLeast(0)
}

data class UserOrderSummary(
    val totalUnits: Int,
    val mrpTotal: Int,
    val discountTotal: Int,
    val finalTotal: Int
)

fun Map<String, Any>.toParsedOrderLine(): ParsedOrderLine {
    val id = (this["id"] ?: this["foodId"])?.toString().orEmpty()
    val name = this["name"]?.toString().orEmpty().ifBlank { "Item" }
    val weight = this["weight"]?.toString().orEmpty()
    val imageUrl = (this["imageUrl"] ?: this["imgUrl"])?.toString().orEmpty()
    val originalPrice = (this["originalPrice"] as? Number)?.toInt()
        ?: this["originalPrice"]?.toString()?.toIntOrNull()
        ?: 0
    val offerPrice = (this["offerPrice"] as? Number)?.toInt()
        ?: this["offerPrice"]?.toString()?.toIntOrNull()
        ?: 0
    val quantity = ((this["quantity"] as? Number)?.toInt()
        ?: this["quantity"]?.toString()?.toIntOrNull()
        ?: 1).coerceAtLeast(1)

    return ParsedOrderLine(
        id = id,
        name = name,
        weight = weight,
        imageUrl = imageUrl,
        originalPrice = originalPrice,
        offerPrice = offerPrice,
        quantity = quantity
    )
}

fun OrderItem.computeUserOrderSummary(): UserOrderSummary {
    var units = 0
    var mrp = 0
    var effective = 0
    items.forEach { raw ->
        val line = raw.toParsedOrderLine()
        val unitMrp = if (line.originalPrice > 0) line.originalPrice else line.effectiveUnitPrice
        val unitEff = line.effectiveUnitPrice
        units += line.quantity
        mrp += unitMrp * line.quantity
        effective += unitEff * line.quantity
    }
    val finalTotal = if (totalAmount > 0) totalAmount else effective
    val discount = (mrp - effective).coerceAtLeast(0)
    return UserOrderSummary(
        totalUnits = units.coerceAtLeast(items.size),
        mrpTotal = if (mrp > 0) mrp else finalTotal,
        discountTotal = discount,
        finalTotal = finalTotal
    )
}

fun showUserOrderDetailsBottomSheet(
    context: Context,
    order: OrderItem,
    onCancelClick: (OrderItem) -> Unit,
    onReorderClick: (OrderItem) -> Unit,
    onHelpClick: () -> Unit
) {
    val sheet = BottomSheetDialog(context, R.style.BottomSheetDialogRounded)
    val binding = DialogUserOrderDetailsBinding.inflate(LayoutInflater.from(context))
    sheet.setContentView(binding.root)

    val shortId = order.id.takeLast(6).uppercase(Locale.ROOT)
    binding.sheetOrderId.text = context.getString(R.string.order_short_id_format, shortId)
    binding.sheetOrderDate.text = order.orderDate.formatToReadableDate()

    binding.copyOrderIdRow.setOnClickListener {
        copyToClipboard(
            context,
            "Order ID",
            order.id,
            context.getString(R.string.copied_order_id, shortId)
        )
    }

    // Status pill
    val (statusBgRes, statusTextRes) = resolveOrderStatusColors(order.status)
    val statusBgColor = ContextCompat.getColor(context, statusBgRes)
    val statusTextColor = ContextCompat.getColor(context, statusTextRes)
    binding.sheetStatusPill.backgroundTintList = ColorStateList.valueOf(statusBgColor)
    binding.sheetStatusDot.backgroundTintList = ColorStateList.valueOf(statusTextColor)
    binding.sheetOrderStatus.text = order.status
    binding.sheetOrderStatus.setTextColor(statusTextColor)

    // Progress timeline
    bindUserTimeline(context, binding, order.status)

    // Rejection reason banner
    val isRejected = order.status.equals("Rejected", ignoreCase = true)
    val hasReason = isRejected && !order.rejectionReason.isNullOrBlank()
    binding.sheetRejectionCard.isVisible = hasReason
    if (hasReason) {
        binding.sheetRejectionText.text =
            context.getString(R.string.reason_format, order.rejectionReason)
    }

    // Delivery info card
    val hasShop = order.shopName.isNotBlank()
    val hasAddr = order.address.isNotBlank()
    val hasPhone = order.contact.isNotBlank()
    binding.deliveryInfoCard.isVisible = hasShop || hasAddr || hasPhone
    binding.sheetShopRow.isVisible = hasShop
    binding.sheetShopName.text = order.shopName
    binding.sheetAddressRow.isVisible = hasAddr
    binding.sheetAddress.text = order.address
    binding.sheetPhoneRow.isVisible = hasPhone
    binding.sheetPhone.text = order.contact

    // Items list
    val summary = order.computeUserOrderSummary()
    binding.sheetItemCountPill.text = context.resources.getQuantityString(
        R.plurals.cart_items_count,
        summary.totalUnits,
        summary.totalUnits
    )

    val inflater = LayoutInflater.from(context)
    binding.sheetItemsContainer.removeAllViews()
    order.items.forEachIndexed { idx, raw ->
        val line = raw.toParsedOrderLine()
        val row = AdminItemOrderProductBinding.inflate(inflater, binding.sheetItemsContainer, true)
        val hasImage = line.imageUrl.isNotBlank()
        row.itemImage.isVisible = hasImage
        if (hasImage) row.itemImage.loadUrl(line.imageUrl)
        row.itemName.text = line.name
        row.itemWeight.isVisible = line.weight.isNotBlank()
        row.itemWeight.text = line.weight
        row.itemUnitCalc.text = context.getString(R.string.unit_price_each, line.effectiveUnitPrice)
        row.itemQtyBadge.text = context.getString(R.string.qty_multiplier_format, line.quantity)
        row.itemPrice.text = formatRupees(line.effectiveUnitPrice * line.quantity)

        if (idx < order.items.lastIndex) {
            val divider = View(context).apply {
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1
                )
                setBackgroundColor(ContextCompat.getColor(context, R.color.divider_subtle))
            }
            binding.sheetItemsContainer.addView(divider)
        }
    }

    // Bill summary
    binding.sheetMrpTotal.text = formatRupees(summary.mrpTotal)
    binding.sheetDiscountRow.isVisible = summary.discountTotal > 0
    if (summary.discountTotal > 0) {
        binding.sheetDiscountTotal.text =
            context.getString(R.string.discount_negative, summary.discountTotal)
    }
    binding.sheetGrandTotal.text = formatRupees(summary.finalTotal)

    // Footer buttons
    val isPending = order.status.equals("Pending", ignoreCase = true)
    binding.sheetBtnCancel.isVisible = isPending
    binding.sheetBtnHelp.isVisible = !isPending
    binding.sheetBtnReorder.isVisible = true

    binding.sheetBtnCancel.setOnClickListener {
        sheet.dismiss()
        onCancelClick(order)
    }
    binding.sheetBtnHelp.setOnClickListener {
        sheet.dismiss()
        onHelpClick()
    }
    binding.sheetBtnReorder.setOnClickListener {
        sheet.dismiss()
        onReorderClick(order)
    }

    // Expand cleanly with max height cap
    sheet.setOnShowListener {
        val bottomSheet =
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                ?: return@setOnShowListener
        bottomSheet.setBackgroundResource(android.R.color.transparent)
        val behavior = BottomSheetBehavior.from(bottomSheet)
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        val maxHeight = (context.resources.displayMetrics.heightPixels * 0.9f).toInt()
        bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
            height = ViewGroup.LayoutParams.WRAP_CONTENT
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

    val baseFooterPadding = (16 * context.resources.displayMetrics.density).toInt()
    ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
        val navBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
        binding.sheetActionBar.updatePadding(bottom = baseFooterPadding + navBottom)
        insets
    }

    sheet.show()
}

private fun bindUserTimeline(
    context: Context,
    binding: DialogUserOrderDetailsBinding,
    status: String
) {
    val activeGreen = ContextCompat.getColor(context, R.color.status_delivered_text)
    val activeBlue = ContextCompat.getColor(context, R.color.status_accepted_text)
    val activeRed = ContextCompat.getColor(context, R.color.status_rejected_text)
    val activeAmber = ContextCompat.getColor(context, R.color.status_pending_text)
    val inactive = ContextCompat.getColor(context, R.color.divider_subtle)
    val primaryText = ContextCompat.getColor(context, R.color.text_primary)
    val secondaryText = ContextCompat.getColor(context, R.color.text_secondary)

    val normalized = status.lowercase(Locale.ROOT)
    when (normalized) {
        "rejected", "cancelled" -> {
            binding.stepAcceptedGroup.isVisible = false
            binding.stepLine2.isVisible = false
            binding.stepLabel3.text = context.getString(
                if (normalized == "cancelled") R.string.step_cancelled else R.string.step_rejected
            )
            binding.stepDot1.backgroundTintList = ColorStateList.valueOf(activeRed)
            binding.stepLine1.setBackgroundColor(activeRed)
            binding.stepDot3.backgroundTintList = ColorStateList.valueOf(activeRed)
            binding.stepLabel1.setTextColor(primaryText)
            binding.stepLabel3.setTextColor(activeRed)
        }
        "delivered", "completed" -> {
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
        "accepted" -> {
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
