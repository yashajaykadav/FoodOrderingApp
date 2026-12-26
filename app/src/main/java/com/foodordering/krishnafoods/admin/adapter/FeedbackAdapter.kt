// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.model.Feedback
import com.foodordering.krishnafoods.databinding.AdminItemFeedbackBinding

class FeedbackAdapter(
    private val feedbackList: List<Feedback>,
    private val onItemClick: ((Feedback) -> Unit)? = null
) : RecyclerView.Adapter<FeedbackAdapter.FeedbackViewHolder>() {

    // 1. Use Binding in ViewHolder
    inner class FeedbackViewHolder(val binding: AdminItemFeedbackBinding) :
        RecyclerView.ViewHolder(binding.root) {

        init {
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick?.invoke(feedbackList[position])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeedbackViewHolder {
        // 2. Inflate using Binding
        val binding = AdminItemFeedbackBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return FeedbackViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FeedbackViewHolder, position: Int) {
        val feedback = feedbackList[position]

        // 3. Access views directly through 'holder.binding'
        holder.binding.apply {

            val safeName = feedback.userName?.takeIf { it.isNotBlank() } ?: "Anonymous"

            // Handle Username formatting safely
            tvUserName.text = try {
                root.context.getString(R.string.user_format, safeName)
            } catch (e: Exception) {
                safeName
            }

            // Handle Rating
            ratingBar.rating = feedback.rating.toFloat().coerceIn(0f, 5f)

            // Handle Message
            tvMessage.text = feedback.message.takeIf { it.isNotBlank() } ?: "No feedback provided."
        }
    }

    override fun getItemCount(): Int = feedbackList.size
}