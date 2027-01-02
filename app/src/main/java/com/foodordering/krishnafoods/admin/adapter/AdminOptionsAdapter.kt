package com.foodordering.krishnafoods.admin.adapter

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.navigation.findNavController
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.NO_POSITION
import com.foodordering.krishnafoods.admin.model.AdminOption
import com.foodordering.krishnafoods.databinding.ItemAdminOptionBinding

class AdminOptionAdapter(
    private val options: List<AdminOption>
) : RecyclerView.Adapter<AdminOptionAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemAdminOptionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAdminOptionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val option = options[position]

        holder.binding.apply {
            tvOptionTitle.text = option.title
            ivOptionIcon.setImageResource(option.iconResId)
            ivOptionIcon.contentDescription = option.title

            root.setOnClickListener { view ->
                if (holder.bindingAdapterPosition == NO_POSITION) return@setOnClickListener
                root.animate()
                    .scaleX(0.97f)
                    .scaleY(0.97f)
                    .setDuration(70)
                    .withEndAction {
                        root.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    }
                    .start()
                try {
                    view.findNavController().navigate(option.destinationId)
                } catch (e: Exception) {
                    Log.e("AdminOptionAdapter", "Navigation failed for destination ${option.destinationId}", e)
                    Toast.makeText(view.context, "Unable to open ${option.title}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun getItemCount(): Int = options.size
}