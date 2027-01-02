/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.util.copyToClipboard
import com.foodordering.krishnafoods.core.model.Enquiry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class EnquiryRow(
    val enquiry: Enquiry,
    val showDateHeader: Boolean,
    val dateLabel: String
)

class EnquiryAdapter : ListAdapter<EnquiryRow, EnquiryAdapter.EnquiryViewHolder>(EnquiryRowDiffCallback()) {

    fun submitEnquiries(list: List<Enquiry>, context: Context, commitCallback: (() -> Unit)? = null) {
        val rows = buildRows(list, context)
        submitList(rows) {
            commitCallback?.invoke()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EnquiryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_enquiry_message, parent, false)
        return EnquiryViewHolder(view)
    }

    override fun onBindViewHolder(holder: EnquiryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class EnquiryViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val tvDateHeader: TextView = view.findViewById(R.id.tvDateHeader)
        private val layoutUserBubble: LinearLayout = view.findViewById(R.id.layoutUserBubble)
        private val tvUserMsg: TextView = view.findViewById(R.id.tvUserMessage)
        private val tvUserTime: TextView = view.findViewById(R.id.tvUserTime)
        private val ivStatusIcon: ImageView = view.findViewById(R.id.ivStatusIcon)
        private val tvStatusLabel: TextView = view.findViewById(R.id.tvStatusLabel)
        private val layoutAdminReply: LinearLayout = view.findViewById(R.id.layoutAdminReply)
        private val tvAdminMsg: TextView = view.findViewById(R.id.tvAdminMessage)

        fun bind(row: EnquiryRow) {
            val context = itemView.context
            val enquiry = row.enquiry

            tvDateHeader.isVisible = row.showDateHeader
            if (row.showDateHeader) {
                tvDateHeader.text = row.dateLabel
            }

            tvUserMsg.text = enquiry.message
            tvUserTime.isVisible = enquiry.timestamp > 0L
            if (enquiry.timestamp > 0L) {
                tvUserTime.text = formatMessageTime(enquiry.timestamp)
            }

            val hasReply = enquiry.reply.isNotBlank()
            if (hasReply) {
                ivStatusIcon.setImageResource(R.drawable.ic_check_24)
                tvStatusLabel.setText(R.string.enquiry_replied)
            } else {
                ivStatusIcon.setImageResource(R.drawable.ic_clock_24)
                tvStatusLabel.setText(R.string.enquiry_waiting_reply)
            }

            layoutUserBubble.setOnLongClickListener {
                copyToClipboard(
                    context = context,
                    label = "Enquiry",
                    text = enquiry.message,
                    toastMessage = context.getString(R.string.enquiry_copied_toast)
                )
                true
            }

            layoutAdminReply.isVisible = hasReply
            if (hasReply) {
                tvAdminMsg.text = enquiry.reply
                tvAdminMsg.setOnLongClickListener {
                    copyToClipboard(
                        context = context,
                        label = "Support Reply",
                        text = enquiry.reply,
                        toastMessage = context.getString(R.string.enquiry_copied_toast)
                    )
                    true
                }
            } else {
                tvAdminMsg.setOnLongClickListener(null)
            }
        }
    }

    class EnquiryRowDiffCallback : DiffUtil.ItemCallback<EnquiryRow>() {
        override fun areItemsTheSame(oldItem: EnquiryRow, newItem: EnquiryRow): Boolean {
            return oldItem.enquiry.id == newItem.enquiry.id
        }

        override fun areContentsTheSame(oldItem: EnquiryRow, newItem: EnquiryRow): Boolean {
            return oldItem == newItem
        }
    }

    companion object {
        private fun buildRows(list: List<Enquiry>, context: Context): List<EnquiryRow> {
            var previousDayKey: String? = null
            return list.map { enquiry ->
                val dayKey = if (enquiry.timestamp > 0L) dayKey(enquiry.timestamp) else null
                val showHeader = dayKey != null && dayKey != previousDayKey
                if (dayKey != null) previousDayKey = dayKey
                val label = if (showHeader) formatDayLabel(context, enquiry.timestamp) else ""
                EnquiryRow(
                    enquiry = enquiry,
                    showDateHeader = showHeader,
                    dateLabel = label
                )
            }
        }

        private fun dayKey(timestamp: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
        }

        private fun formatDayLabel(context: Context, timestamp: Long): String {
            val today = Calendar.getInstance()
            val target = Calendar.getInstance().apply { timeInMillis = timestamp }

            if (today.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
            ) {
                return context.getString(R.string.enquiry_today)
            }

            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            if (yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
            ) {
                return context.getString(R.string.yesterday)
            }

            val pattern = if (today.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
                "dd MMM"
            } else {
                "dd MMM yyyy"
            }
            return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
        }

        private fun formatMessageTime(timestamp: Long): String {
            return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
        }
    }
}
