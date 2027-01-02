// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.model.FoodItem
import com.foodordering.krishnafoods.admin.model.Order
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class OrderBillBreakdown(
    val mrpTotal: Int,
    val discountTotal: Int,
    val finalTotal: Int
)

fun Order.computeBillBreakdown(): OrderBillBreakdown {
    var mrp = 0
    var effective = 0
    items.forEach { item ->
        val qty = item.quantity.coerceAtLeast(1)
        val unitMrp = item.originalPrice.coerceAtLeast(0)
        val unitEffective = item.offerPrice?.takeIf { it > 0 && it < unitMrp } ?: unitMrp
        mrp += unitMrp * qty
        effective += unitEffective * qty
    }
    val finalTotal = if (totalAmount > 0) totalAmount else effective
    val discount = (mrp - effective).coerceAtLeast(0)
    return OrderBillBreakdown(
        mrpTotal = if (mrp > 0) mrp else finalTotal,
        discountTotal = discount,
        finalTotal = finalTotal
    )
}

fun FoodItem.effectiveUnitPrice(): Int {
    return offerPrice?.takeIf { it > 0 && it < originalPrice } ?: originalPrice.coerceAtLeast(0)
}

fun Order.totalItemUnits(): Int {
    return items.sumOf { it.quantity.coerceAtLeast(0) }
}

fun formatRupees(amount: Int): String {
    val formatter = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"))
    return "₹${formatter.format(amount)}"
}

fun String.toShopInitials(): String {
    val parts = trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "KF"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
        else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.getDefault())
    }
}

fun String.formatRelativeOrderTime(context: Context): String {
    if (isBlank()) return context.getString(R.string.no_data)
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val date = inputFormat.parse(this) ?: return this
        val now = System.currentTimeMillis()
        val diffMs = now - date.time

        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val shortDateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        when {
            diffMs in 0..TimeUnit.MINUTES.toMillis(1) ->
                context.getString(R.string.just_now)
            diffMs in 0..TimeUnit.HOURS.toMillis(1) ->
                context.getString(R.string.minutes_ago, TimeUnit.MILLISECONDS.toMinutes(diffMs).coerceAtLeast(1))
            diffMs in 0..TimeUnit.HOURS.toMillis(6) ->
                context.getString(R.string.hours_ago, TimeUnit.MILLISECONDS.toHours(diffMs).coerceAtLeast(1))
            isSameDay(date.time, now) ->
                context.getString(R.string.today_time, timeFormat.format(date))
            isYesterday(date.time, now) ->
                context.getString(R.string.yesterday_time, timeFormat.format(date))
            else -> shortDateFormat.format(date)
        }
    } catch (_: Exception) {
        this
    }
}

private fun isSameDay(t1: Long, t2: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = t1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = t2 }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun isYesterday(t1: Long, now: Long): Boolean {
    val yesterday = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val c1 = Calendar.getInstance().apply { timeInMillis = t1 }
    return c1.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)
}

fun dialCustomer(context: Context, phone: String) {
    val cleaned = phone.trim()
    if (cleaned.isEmpty()) return
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_dialer, Toast.LENGTH_SHORT).show()
    }
}

fun openAddressInMaps(context: Context, address: String) {
    val cleaned = address.trim()
    if (cleaned.isEmpty()) return
    try {
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(cleaned)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_maps, Toast.LENGTH_SHORT).show()
    }
}

fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

fun shareOrderSummary(context: Context, order: Order) {
    val shortId = order.orderId.takeLast(6).uppercase(Locale.ROOT)
    val sb = StringBuilder().apply {
        appendLine("Krishna Foods — Order #$shortId")
        appendLine("Status: ${order.status}")
        if (order.shopName.isNotBlank()) appendLine("Shop: ${order.shopName}")
        if (order.userName.isNotBlank()) appendLine("Customer: ${order.userName}")
        if (order.contact.isNotBlank()) appendLine("Phone: ${order.contact}")
        if (order.address.isNotBlank()) appendLine("Address: ${order.address}")
        if (order.orderDate.isNotBlank()) appendLine("Date: ${order.orderDate.formatToReadableDate()}")
        appendLine()
        appendLine("Items:")
        order.items.forEach { item ->
            val unit = item.effectiveUnitPrice()
            val qty = item.quantity.coerceAtLeast(1)
            val weight = if (item.weight.isNotBlank()) " (${item.weight})" else ""
            appendLine("• ${item.name}$weight × $qty = ${formatRupees(unit * qty)}")
        }
        appendLine()
        append("Total: ${formatRupees(order.totalAmount)}")
        if (order.isRejected() && !order.rejectionReason.isNullOrBlank()) {
            append("\nRejection Reason: ${order.rejectionReason}")
        }
    }

    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Krishna Foods Order #$shortId")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_order)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_share, Toast.LENGTH_SHORT).show()
    }
}
