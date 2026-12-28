/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.user.adapter

import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
            foodName.text = foodItem.name


            foodWeight.text = foodItem.weight

            // Optional: Hide weight badge if data is missing
            foodWeight.visibility = if (foodItem.weight.isBlank()) View.GONE else View.VISIBLE

            // Price Logic
            if (foodItem.offerPrice > 0 && foodItem.offerPrice < foodItem.originalPrice) {
                foodOriginalPrice.apply {
                    text = "₹${foodItem.originalPrice}"
                    paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    visibility = View.VISIBLE
                }
                foodOfferPrice.apply {
                    text = "₹${foodItem.offerPrice}"
                    setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.price_accent))
                }
            } else {
                foodOriginalPrice.visibility = View.GONE
                foodOfferPrice.apply {
                    text = "₹${foodItem.originalPrice}"
                    setTextColor(Color.BLACK)
                }
            }

            // Image Loading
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

            root.setOnClickListener { onItemClick(foodItem) }
        }
    }

    override fun getItemCount(): Int = foodList.size

    fun updateList(newList: List<FoodItem>) {
        foodList.clear()
        foodList.addAll(newList)
        notifyDataSetChanged()
    }
}