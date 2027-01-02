/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.user.adapter

import android.content.Context
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserItemFoodBinding
import com.foodordering.krishnafoods.databinding.UserItemFoodListBinding
import com.foodordering.krishnafoods.user.viewmodel.FoodItem

class FoodAdapter(
    private var foodList: MutableList<FoodItem>,
    private val onItemClick: (FoodItem) -> Unit,
    private val onAddClick: (FoodItem) -> Unit,
    private val onQuantityChange: (FoodItem, Int) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val VIEW_TYPE_GRID = 0
        const val VIEW_TYPE_LIST = 1
    }

    private var isGridMode: Boolean = true
    private var cartQuantities: Map<String, Int> = emptyMap()

    inner class GridViewHolder(val binding: UserItemFoodBinding) :
        RecyclerView.ViewHolder(binding.root)

    inner class ListViewHolder(val binding: UserItemFoodListBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int =
        if (isGridMode) VIEW_TYPE_GRID else VIEW_TYPE_LIST

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_GRID) {
            GridViewHolder(UserItemFoodBinding.inflate(inflater, parent, false))
        } else {
            ListViewHolder(UserItemFoodListBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = foodList[position]
        val qty = cartQuantities[item.id] ?: 0
        val context = holder.itemView.context

        when (holder) {
            is GridViewHolder -> with(holder.binding) {
                bindShared(
                    context = context,
                    item = item,
                    qty = qty,
                    image = foodImage,
                    name = foodName,
                    category = foodCategory,
                    weight = foodWeight,
                    discountBadge = discountBadge,
                    offerPrice = foodOfferPrice,
                    originalPrice = foodOriginalPrice,
                    btnAdd = btnAdd,
                    stepperContainer = stepperContainer,
                    btnMinus = btnMinus,
                    btnPlus = btnPlus,
                    tvQuantity = tvQuantity,
                    rootView = root
                )
            }
            is ListViewHolder -> with(holder.binding) {
                bindShared(
                    context = context,
                    item = item,
                    qty = qty,
                    image = foodImage,
                    name = foodName,
                    category = foodCategory,
                    weight = foodWeight,
                    discountBadge = discountBadge,
                    offerPrice = foodOfferPrice,
                    originalPrice = foodOriginalPrice,
                    btnAdd = btnAdd,
                    stepperContainer = stepperContainer,
                    btnMinus = btnMinus,
                    btnPlus = btnPlus,
                    tvQuantity = tvQuantity,
                    rootView = root
                )
            }
        }
    }

    private fun bindShared(
        context: Context,
        item: FoodItem,
        qty: Int,
        image: ImageView,
        name: TextView,
        category: TextView,
        weight: TextView,
        discountBadge: TextView,
        offerPrice: TextView,
        originalPrice: TextView,
        btnAdd: TextView,
        stepperContainer: LinearLayout,
        btnMinus: ImageButton,
        btnPlus: ImageButton,
        tvQuantity: TextView,
        rootView: View
    ) {
        name.text = item.name.trim().replace(Regex("\\s+"), " ")

        val categoryText = item.category.trim()
        category.text = categoryText
        category.isVisible = categoryText.isNotEmpty()

        val formattedWeight = formatWeight(item.weight)
        weight.text = formattedWeight
        weight.isVisible = formattedWeight.isNotEmpty()

        if (item.hasValidOffer) {
            val pct = item.discountPercent
            if (pct > 0) {
                discountBadge.text = context.getString(R.string.discount_format, pct)
                discountBadge.isVisible = true
            } else {
                discountBadge.isVisible = false
            }

            originalPrice.apply {
                text = context.getString(R.string.price_format, item.originalPrice)
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                isVisible = true
            }
            offerPrice.apply {
                text = context.getString(R.string.price_format, item.offerPrice)
                setTextColor(ContextCompat.getColor(context, R.color.price_accent))
            }
        } else {
            discountBadge.isVisible = false
            originalPrice.apply {
                paintFlags = paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                isVisible = false
            }
            offerPrice.apply {
                text = context.getString(R.string.price_format, item.originalPrice)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }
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
            .into(image)

        // Blinkit / Zepto style ADD <-> stepper toggle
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
        rootView.setOnClickListener { onItemClick(item) }
    }

    override fun getItemCount(): Int = foodList.size

    fun setGridMode(grid: Boolean) {
        if (isGridMode != grid) {
            isGridMode = grid
            notifyDataSetChanged()
        }
    }

    fun updateCartQuantities(newMap: Map<String, Int>) {
        if (cartQuantities == newMap) return
        val oldMap = cartQuantities
        cartQuantities = newMap
        foodList.forEachIndexed { index, item ->
            if (oldMap[item.id] != newMap[item.id]) {
                notifyItemChanged(index)
            }
        }
    }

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
