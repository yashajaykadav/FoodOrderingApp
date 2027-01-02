/*
 * Created by Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.admin.adapter

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.model.Enquiry
import com.foodordering.krishnafoods.databinding.AdminItemEnquiryBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class EnquiryAdapter(
    private val onReplyClicked: (enquiry: Enquiry, replyText: String) -> Unit
) : ListAdapter<Enquiry, EnquiryAdapter.EnquiryViewHolder>(EnquiryDiffCallback()) {

    private val replyDrafts = mutableMapOf<String, String>()
    private val expandedIds = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EnquiryViewHolder {
        val binding = AdminItemEnquiryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return EnquiryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EnquiryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class EnquiryViewHolder(
        private val binding: AdminItemEnquiryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        // Track the current watcher to remove it later
        private var currentTextWatcher: TextWatcher? = null

        fun bind(enquiry: Enquiry) = with(binding) {

            // 1. Remove previous listener to prevent duplicates during scrolling
            etReply.removeTextChangedListener(currentTextWatcher)

            val context = itemView.context
            tvUserName.text = enquiry.userName.ifEmpty { context.getString(R.string.user) }
            tvUserMessage.text = enquiry.message
            tvTimestamp.text = formatTimestamp(enquiry.timestamp)

            val hasReplied = enquiry.reply.isNotBlank()
            unreadIndicator.isVisible = !hasReplied

            if (hasReplied) {
                expandedIds.remove(enquiry.id)
                tvAdminReply.isVisible = true
                tvAdminReply.text = buildReplyText(enquiry.reply)
                layoutReplyInput.isVisible = false
                ivChevron.isVisible = false
            } else {
                tvAdminReply.isVisible = false
                val expanded = expandedIds.contains(enquiry.id)
                layoutReplyInput.isVisible = expanded
                ivChevron.isVisible = true
                ivChevron.rotation = if (expanded) 180f else 0f

                // Restore draft or empty
                etReply.setText(replyDrafts[enquiry.id].orEmpty())
            }

            // 2. Add new listener and save reference
            currentTextWatcher = etReply.doAfterTextChanged {
                replyDrafts[enquiry.id] = it.toString()
            }

            // Tap card to expand/collapse the reply panel (unreplied enquiries only)
            itemView.setOnClickListener {
                if (enquiry.reply.isNotBlank()) return@setOnClickListener
                val expanding = !expandedIds.contains(enquiry.id)
                if (expanding) expandedIds.add(enquiry.id) else expandedIds.remove(enquiry.id)
                layoutReplyInput.isVisible = expanding
                ivChevron.rotation = if (expanding) 180f else 0f
            }

            btnSendReply.setOnClickListener {
                val replyText = etReply.text.toString().trim()
                if (replyText.isNotEmpty()) {
                    replyDrafts.remove(enquiry.id)
                    onReplyClicked(enquiry, replyText)
                } else {
                    etReply.error = context.getString(R.string.reply_empty_error)
                }
            }
            // Reset button state just in case recycling messed it up
            btnSendReply.isEnabled = true
        }

        private fun buildReplyText(reply: String): SpannableString {
            val context = itemView.context
            val label = context.getString(R.string.you_label)
            val spannable = SpannableString("$label $reply")
            spannable.setSpan(
                ForegroundColorSpan(ContextCompat.getColor(context, R.color.bubble_admin_label)),
                0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannable.setSpan(
                StyleSpan(Typeface.BOLD),
                0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            return spannable
        }

        private fun formatTimestamp(timestamp: Long): String {
            if (timestamp <= 0L) return ""

            val now = Calendar.getInstance()
            val date = Calendar.getInstance().apply { timeInMillis = timestamp }
            val sameDay = now.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)

            if (sameDay) {
                return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(timestamp)
            }

            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val isYesterday = yesterday.get(Calendar.YEAR) == date.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == date.get(Calendar.DAY_OF_YEAR)
            if (isYesterday) return itemView.context.getString(R.string.yesterday)

            return SimpleDateFormat("dd MMM", Locale.getDefault()).format(timestamp)
        }
    }

    class EnquiryDiffCallback : DiffUtil.ItemCallback<Enquiry>() {
        override fun areItemsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean =
            oldItem == newItem // Data classes compare fields automatically
    }
}
