package com.foodordering.krishnafoods.user.adapter

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserItemDealBinding
import com.foodordering.krishnafoods.user.viewmodel.FoodItem

class DealAdapter(
    private val onItemClick: (FoodItem) -> Unit,
    private val onAddClick: (FoodItem) -> Unit,
    private val onQuantityChange: (FoodItem, Int) -> Unit
) : RecyclerView.Adapter<DealAdapter.DealViewHolder>() {

    private var items: List<FoodItem> = emptyList()
    private var cartQuantities: Map<String, Int> = emptyMap()

    inner class DealViewHolder(val binding: UserItemDealBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DealViewHolder {
        val binding = UserItemDealBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return DealViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DealViewHolder, position: Int) {
        val item = items[position]
        val qty = cartQuantities[item.id] ?: 0
        val context = holder.itemView.context

        with(holder.binding) {
            dealName.text = item.name.trim().replace(Regex("\\s+"), " ")
            dealWeight.text = item.weight.trim()
            dealWeight.isVisible = item.weight.isNotBlank()

            dealDiscountBadge.text = context.getString(R.string.discount_format, item.discountPercent)
            dealDiscountBadge.isVisible = item.discountPercent > 0

            dealOfferPrice.text = context.getString(R.string.price_format, item.effectivePrice)
            if (item.hasValidOffer) {
                dealOriginalPrice.text = context.getString(R.string.price_format, item.originalPrice)
                dealOriginalPrice.paintFlags = dealOriginalPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                dealOriginalPrice.isVisible = true
            } else {
                dealOriginalPrice.isVisible = false
            }

            Glide.with(context)
                .load(item.imageUrl.ifBlank { R.drawable.default_img })
                .apply(
                    RequestOptions()
                        .placeholder(R.drawable.default_img)
                        .error(R.drawable.default_img)
                        .centerCrop()
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                )
                .into(dealImage)

            if (qty > 0) {
                btnAdd.isVisible = false
                stepperContainer.isVisible = true
                tvQuantity.text = qty.toString()
            } else {
                btnAdd.isVisible = true
                stepperContainer.isVisible = false
            }

            btnAdd.contentDescription = context.getString(R.string.quick_add_desc, item.name)
            btnAdd.setOnClickListener { onAddClick(item) }
            btnMinus.setOnClickListener { onQuantityChange(item, qty - 1) }
            btnPlus.setOnClickListener { onQuantityChange(item, qty + 1) }
            root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun getItemCount(): Int = items.size

    fun submitList(newItems: List<FoodItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun updateCartQuantities(newMap: Map<String, Int>) {
        if (cartQuantities == newMap) return
        val oldMap = cartQuantities
        cartQuantities = newMap
        items.forEachIndexed { index, item ->
            if (oldMap[item.id] != newMap[item.id]) {
                notifyItemChanged(index)
            }
        }
    }
}
