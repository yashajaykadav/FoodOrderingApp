// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.adapter

import android.content.Context
import android.graphics.Paint
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserItemCartBinding
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.util.CartDiffCallback
import com.foodordering.krishnafoods.user.util.vibrateDevice
import com.foodordering.krishnafoods.user.viewmodel.FoodItem

class CartAdapter(
    private var cartItems: MutableList<FoodItem>,
    private val onRemoveClick: () -> Unit,
    private val onQuantityChanged: () -> Unit
) : RecyclerView.Adapter<CartAdapter.CartViewHolder>() {

    inner class CartViewHolder(val binding: UserItemCartBinding) : RecyclerView.ViewHolder(binding.root) {
        fun clearListeners() {
            (binding.quantityText.tag as? TextWatcher)?.let {
                binding.quantityText.removeTextChangedListener(it)
            }
            binding.quantityText.onFocusChangeListener = null
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = UserItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        val foodItem = cartItems[position]
        val binding = holder.binding
        val context = binding.root.context

        holder.clearListeners()

        binding.foodName.text = foodItem.name.trim()

        val categoryText = foodItem.category.trim()
        binding.foodCategory.text = categoryText
        binding.foodCategory.isVisible = categoryText.isNotEmpty()

        val weightText = foodItem.weight.trim()
        binding.foodWeight.text = weightText
        binding.foodWeight.isVisible = weightText.isNotEmpty()

        if (foodItem.hasValidOffer && foodItem.discountPercent > 0) {
            binding.discountBadge.text = context.getString(R.string.discount_format, foodItem.discountPercent)
            binding.discountBadge.isVisible = true
        } else {
            binding.discountBadge.isVisible = false
        }

        Glide.with(context)
            .load(foodItem.imageUrl.ifBlank { R.drawable.default_img })
            .placeholder(R.drawable.default_img)
            .error(R.drawable.default_img)
            .centerCrop()
            .into(binding.foodImage)

        updatePriceViews(binding, foodItem)

        binding.quantityText.setText(foodItem.quantity.toString())
        binding.quantityText.inputType = InputType.TYPE_CLASS_NUMBER
        binding.quantityText.filters = arrayOf(InputFilter.LengthFilter(2))

        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition == RecyclerView.NO_POSITION) return

                val item = cartItems[adapterPosition]
                val input = s?.toString().orEmpty()
                if (input.isEmpty()) return

                if (input.length > 1 && input.startsWith("0")) {
                    s?.replace(0, input.length, input.substring(1))
                    return
                }

                val newQuantity = input.toIntOrNull() ?: 1
                var quantityChanged = false

                when {
                    newQuantity < 1 -> {
                        binding.quantityText.setText("1")
                        if (item.quantity != 1) {
                            item.quantity = 1
                            quantityChanged = true
                        }
                    }
                    newQuantity > 99 -> {
                        binding.quantityText.setText("99")
                        if (item.quantity != 99) {
                            item.quantity = 99
                            quantityChanged = true
                        }
                        Toast.makeText(context, R.string.msg_max_quantity, Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        if (newQuantity != item.quantity) {
                            item.quantity = newQuantity
                            quantityChanged = true
                        }
                    }
                }

                if (quantityChanged) {
                    CartManager.updateItemQuantity(context, item.id, item.quantity)
                    updatePriceViews(binding, item)
                    onQuantityChanged()
                }
            }
        }

        binding.quantityText.addTextChangedListener(textWatcher)
        binding.quantityText.tag = textWatcher

        binding.quantityText.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && binding.quantityText.text.toString().isEmpty()) {
                val adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    val item = cartItems[adapterPosition]
                    if (item.quantity != 1) {
                        item.quantity = 1
                        binding.quantityText.setText("1")
                        CartManager.updateItemQuantity(context, item.id, item.quantity)
                        updatePriceViews(binding, item)
                        onQuantityChanged()
                    }
                }
            }
        }

        binding.btnIncrease.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition == RecyclerView.NO_POSITION) return@setOnClickListener
            val item = cartItems[adapterPosition]

            if (item.quantity < 99) {
                context.vibrateDevice(25)
                item.quantity++
                binding.quantityText.setText(item.quantity.toString())
                CartManager.updateItemQuantity(context, item.id, item.quantity)
                updatePriceViews(binding, item)
                onQuantityChanged()
                animateQuantityChange(binding.quantityText)
            } else {
                Toast.makeText(context, R.string.msg_max_quantity_reached, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnDecrease.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition == RecyclerView.NO_POSITION) return@setOnClickListener
            val item = cartItems[adapterPosition]

            context.vibrateDevice(25)
            if (item.quantity > 1) {
                item.quantity--
                binding.quantityText.setText(item.quantity.toString())
                CartManager.updateItemQuantity(context, item.id, item.quantity)
                updatePriceViews(binding, item)
                onQuantityChanged()
                animateQuantityChange(binding.quantityText)
            } else {
                removeItem(context, adapterPosition)
            }
        }

        binding.btnRemove.setOnClickListener {
            val adapterPosition = holder.bindingAdapterPosition
            if (adapterPosition != RecyclerView.NO_POSITION) {
                context.vibrateDevice(30)
                removeItem(context, adapterPosition)
            }
        }
    }

    override fun getItemCount(): Int = cartItems.size

    fun updateCartItems(newItems: MutableList<FoodItem>) {
        val diffCallback = CartDiffCallback(cartItems, newItems)
        val diffResult = DiffUtil.calculateDiff(diffCallback)

        cartItems.clear()
        cartItems.addAll(newItems)
        diffResult.dispatchUpdatesTo(this)
    }

    fun removeItem(context: Context, position: Int) {
        if (position in cartItems.indices) {
            val removedItem = cartItems.removeAt(position)
            CartManager.removeFromCart(context, removedItem)
            notifyItemRemoved(position)
            onRemoveClick()
        }
    }

    fun getTotalAmount(): Int = cartItems.sumOf { it.effectivePrice * it.quantity }

    fun getMrpTotal(): Int = cartItems.sumOf { it.originalPrice * it.quantity }

    fun getTotalSavings(): Int = (getMrpTotal() - getTotalAmount()).coerceAtLeast(0)

    private fun animateQuantityChange(view: View) {
        view.animate()
            .scaleX(1.18f)
            .scaleY(1.18f)
            .setDuration(90)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(90)
                    .start()
            }
            .start()
    }

    private fun updatePriceViews(binding: UserItemCartBinding, item: FoodItem) {
        val context = binding.root.context
        val lineTotal = item.effectivePrice * item.quantity
        val lineMrp = item.originalPrice * item.quantity

        binding.foodOfferPrice.text = context.getString(R.string.price_format, lineTotal)
        binding.unitPriceText.text = context.getString(R.string.unit_price_each, item.effectivePrice)

        if (item.hasValidOffer) {
            binding.foodOriginalPrice.apply {
                isVisible = true
                text = context.getString(R.string.price_format, lineMrp)
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            binding.foodOfferPrice.setTextColor(ContextCompat.getColor(context, R.color.price_accent))
        } else {
            binding.foodOriginalPrice.apply {
                isVisible = false
                paintFlags = paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            binding.foodOfferPrice.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
        }
    }
}
