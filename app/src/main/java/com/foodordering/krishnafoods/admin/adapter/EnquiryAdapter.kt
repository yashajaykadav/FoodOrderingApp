/*
 * Created by Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.admin.adapter

import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.model.Enquiry
import com.foodordering.krishnafoods.databinding.AdminItemEnquiryBinding

class EnquiryAdapter(
    private val onReplyClicked: (enquiry: Enquiry, replyText: String) -> Unit
) : ListAdapter<Enquiry, EnquiryAdapter.EnquiryViewHolder>(EnquiryDiffCallback()) {

    private val replyDrafts = mutableMapOf<String, String>()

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

            tvUserName.text = enquiry.userName.ifEmpty { itemView.context.getString(R.string.user) }
            tvUserMessage.text = enquiry.message

            val hasReplied = enquiry.reply.isNotEmpty()

            if (hasReplied) {
                tvAdminReply.isVisible = true
                tvAdminReply.text = itemView.context.getString(R.string.admin_reply, enquiry.reply)
                layoutReplyInput.isVisible = false
            } else {
                tvAdminReply.isVisible = false
                layoutReplyInput.isVisible = true

                // Restore draft or empty
                etReply.setText(replyDrafts[enquiry.id].orEmpty())
            }

            // 2. Add new listener and save reference
            currentTextWatcher = etReply.doAfterTextChanged {
                replyDrafts[enquiry.id] = it.toString()
            }

            btnSendReply.setOnClickListener {
                val replyText = etReply.text.toString().trim()
                if (replyText.isNotEmpty()) {
                    // Prevent double clicks
                    btnSendReply.isEnabled = false
                    onReplyClicked(enquiry, replyText)

                    // Optional: Clear draft after sending if immediate update isn't expected
                    // replyDrafts.remove(enquiry.id) 
                } else {
                    etReply.error = itemView.context.getString(R.string.reply)
                }
            }
            // Reset button state just in case recycling messed it up
            btnSendReply.isEnabled = true
        }
    }

    class EnquiryDiffCallback : DiffUtil.ItemCallback<Enquiry>() {
        override fun areItemsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean =
            oldItem == newItem // Data classes compare fields automatically
    }
}