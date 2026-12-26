/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.model.Enquiry

class EnquiryAdapter : ListAdapter<Enquiry, EnquiryAdapter.EnquiryViewHolder>(EnquiryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EnquiryViewHolder {
        // Inflate the layout for a single "Q&A" block
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_enquiry_message, parent, false)
        return EnquiryViewHolder(view)
    }

    override fun onBindViewHolder(holder: EnquiryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class EnquiryViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        // Views
        private val tvUserMsg: TextView = view.findViewById(R.id.tvUserMessage)
        private val layoutAdminReply: LinearLayout = view.findViewById(R.id.layoutAdminReply)
        private val tvAdminMsg: TextView = view.findViewById(R.id.tvAdminMessage)

        fun bind(enquiry: Enquiry) {
            // 1. Set User Message
            tvUserMsg.text = enquiry.message

            // 2. Handle Admin Reply Visibility
            if (enquiry.reply.isNotEmpty()) {
                layoutAdminReply.isVisible = true
                tvAdminMsg.text = enquiry.reply
            } else {
                layoutAdminReply.isVisible = false
            }
        }
    }

    class EnquiryDiffCallback : DiffUtil.ItemCallback<Enquiry>() {
        override fun areItemsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean {
            // FIXED: Use the unique ID for stable lists
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Enquiry, newItem: Enquiry): Boolean {
            // Data class automatically implements equals()
            return oldItem == newItem
        }
    }
}