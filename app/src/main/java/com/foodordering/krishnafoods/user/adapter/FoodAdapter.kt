/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.user.adapter

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserItemFoodBinding
import com.foodordering.krishnafoods.user.viewmodel.FoodItem

class FoodAdapter(
    private var foodList: MutableList<FoodItem>,
    private val onItemClick: (FoodItem) -> Unit,
    private val onQuickAddClick: (FoodItem) -> Unit = onItemClick
) : RecyclerView.Adapter<FoodAdapter.FoodViewHolder>() {

    inner class FoodViewHolder(val binding: UserItemFoodBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodViewHolder {
        val binding = UserItemFoodBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return FoodViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {
        val foodItem = foodList[position]
        val context = holder.itemView.context

        with(holder.binding) {
            foodName.text = foodItem.name.trim().replace(Regex("\\s+"), " ")

            foodCategory.text = foodItem.category.trim()
            foodCategory.visibility = if (foodItem.category.isBlank()) View.GONE else View.VISIBLE

            foodWeight.text = formatWeight(foodItem.weight)
            foodWeight.visibility = if (foodItem.weight.isBlank()) View.GONE else View.VISIBLE

            // Pricing and discount badge
            if (foodItem.hasValidOffer) {
                val pct = foodItem.discountPercent
                if (pct > 0) {
                    discountBadge.text = context.getString(R.string.discount_format, pct)
                    discountBadge.visibility = View.VISIBLE
                } else {
                    discountBadge.visibility = View.GONE
                }

                foodOriginalPrice.apply {
                    text = context.getString(R.string.price_format, foodItem.originalPrice)
                    paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    visibility = View.VISIBLE
                }
                foodOfferPrice.apply {
                    text = context.getString(R.string.price_format, foodItem.offerPrice)
                    setTextColor(ContextCompat.getColor(context, R.color.price_accent))
                }
            } else {
                discountBadge.visibility = View.GONE
                foodOriginalPrice.apply {
                    paintFlags = paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                    visibility = View.GONE
                }
                foodOfferPrice.apply {
                    text = context.getString(R.string.price_format, foodItem.originalPrice)
                    setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                }
            }

            // Image loading
            Glide.with(context)
                .load(foodItem.imageUrl.ifBlank { R.drawable.default_img })
                .apply(
                    RequestOptions()
                        .placeholder(R.drawable.default_img)
                        .error(R.drawable.default_img)
                        .centerCrop()
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                )
                .into(foodImage)

            quickAddButton.contentDescription = context.getString(R.string.quick_add_desc, foodItem.name)
            quickAddButton.setOnClickListener { onQuickAddClick(foodItem) }
            root.setOnClickListener { onItemClick(foodItem) }
        }
    }

    override fun getItemCount(): Int = foodList.size

    private fun formatWeight(rawWeight: String): String {
        val value = rawWeight.trim().replace(Regex("\\s+"), " ")
        return when (value.lowercase()) {
            "1pc", "1 pcs", "1 piece", "1 pieces", "pc", "pcs", "piece", "pieces" -> "1 pc"
            else -> value
        }
    }

    fun updateList(newList: List<FoodItem>) {
        val diff = DiffUtil.calculateDiff(FoodDiffCallback(foodList, newList))
        foodList.clear()
        foodList.addAll(newList)
        diff.dispatchUpdatesTo(this)
    }

    private class FoodDiffCallback(
        private val oldList: List<FoodItem>,
        private val newList: List<FoodItem>
    ) : DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            val oldId = oldList[oldItemPosition].id
            val newId = newList[newItemPosition].id
            return oldId.isNotBlank() && oldId == newId
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}
