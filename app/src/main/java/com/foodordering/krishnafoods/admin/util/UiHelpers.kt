package com.foodordering.krishnafoods.admin.util
// Author: Yash Kadav
// Email: yashkadav52@gmail.com


import android.widget.TextView
import androidx.core.content.ContextCompat
import com.foodordering.krishnafoods.R
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Locale

// Module: Shared Status Color Palette (Single Source of Truth)
fun resolveOrderStatusColors(status: String): Pair<Int, Int> {
    return when (status.lowercase(Locale.ROOT)) {
        "pending" -> Pair(R.color.status_pending_bg, R.color.status_pending_text)
        "accepted" -> Pair(R.color.status_accepted_bg, R.color.status_accepted_text)
        "rejected", "cancelled" -> Pair(R.color.status_rejected_bg, R.color.status_rejected_text)
        "delivered", "completed" -> Pair(R.color.status_delivered_bg, R.color.status_delivered_text)
        else -> Pair(R.color.status_default_bg, R.color.status_default_text)
    }
}

// Module: Status Coloring Logic
fun MaterialCardView.setOrderStatusColor(status: String, tvStatus: TextView) {
    val context = this.context
    val (bgColor, textColor) = resolveOrderStatusColors(status)

    this.setCardBackgroundColor(ContextCompat.getColor(context, bgColor))
    tvStatus.setTextColor(ContextCompat.getColor(context, textColor))
}

// Module: Date Formatter
fun String.formatToReadableDate(): String {
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val outputFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val date = inputFormat.parse(this)
        date?.let { outputFormat.format(it) } ?: this
    } catch (e: Exception) {
        this
    }
}