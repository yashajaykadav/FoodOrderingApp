// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.fragment

import android.app.Dialog
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.bumptech.glide.Glide
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.FragmentFoodDetailDialogBinding
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.util.vibrateDevice
import com.foodordering.krishnafoods.user.viewmodel.FoodItem

class FoodDetailDialogFragment : DialogFragment() {

    companion object {
        const val RESULT_KEY_CART_UPDATED = "food_detail_cart_updated"

        private const val ARG_ID = "arg_id"
        private const val ARG_NAME = "arg_name"
        private const val ARG_CATEGORY = "arg_category"
        private const val ARG_WEIGHT = "arg_weight"
        private const val ARG_DESCRIPTION = "arg_description"
        private const val ARG_IMAGE_URL = "arg_image_url"
        private const val ARG_ORIGINAL_PRICE = "arg_original_price"
        private const val ARG_OFFER_PRICE = "arg_offer_price"

        private const val KEY_QUANTITY = "quantity"
        private const val MAX_QUANTITY = 99
        private const val DEBOUNCE_DELAY_MS = 180L

        fun newInstance(foodItem: FoodItem): FoodDetailDialogFragment {
            return FoodDetailDialogFragment().apply {
                arguments = bundleOf(
                    ARG_ID to foodItem.id,
                    ARG_NAME to foodItem.name,
                    ARG_CATEGORY to foodItem.category,
                    ARG_WEIGHT to foodItem.weight,
                    ARG_DESCRIPTION to foodItem.description,
                    ARG_IMAGE_URL to foodItem.imageUrl,
                    ARG_ORIGINAL_PRICE to foodItem.originalPrice,
                    ARG_OFFER_PRICE to foodItem.offerPrice
                )
            }
        }
    }

    private var _binding: FragmentFoodDetailDialogBinding? = null
    private val binding get() = _binding!!

    private lateinit var foodItem: FoodItem
    private var quantity = 1
    private var lastClickTime = 0L

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = arguments
        foodItem = FoodItem(
            id = args?.getString(ARG_ID).orEmpty(),
            name = args?.getString(ARG_NAME).orEmpty(),
            category = args?.getString(ARG_CATEGORY).orEmpty(),
            weight = args?.getString(ARG_WEIGHT).orEmpty(),
            description = args?.getString(ARG_DESCRIPTION).orEmpty(),
            imageUrl = args?.getString(ARG_IMAGE_URL).orEmpty(),
            originalPrice = args?.getInt(ARG_ORIGINAL_PRICE, 0) ?: 0,
            offerPrice = args?.getInt(ARG_OFFER_PRICE, 0) ?: 0
        )
        quantity = savedInstanceState?.getInt(KEY_QUANTITY, 1) ?: 1

        _binding = FragmentFoodDetailDialogBinding.inflate(LayoutInflater.from(requireContext()))

        updateUI()
        updateQuantityUI()

        binding.btnClose.setOnClickListener { dismiss() }
        binding.plusButton.setOnClickListener { handleClick { handlePlusClick() } }
        binding.minusButton.setOnClickListener { handleClick { handleMinusClick() } }
        binding.addToCartButton.setOnClickListener { handleClick { handleAddToCart() } }

        return AlertDialog.Builder(requireContext())
            .setView(binding.root)
            .setCancelable(true)
            .create()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            val maxWidth = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            val maxHeight = (resources.displayMetrics.heightPixels * 0.88f).toInt()
            setLayout(maxWidth, maxHeight)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun updateUI() {
        val context = binding.root.context

        binding.foodName.text = foodItem.name.ifBlank { getString(R.string.unknown_item) }

        val categoryText = foodItem.category.trim()
        binding.foodCategory.text = categoryText
        binding.foodCategory.visibility = if (categoryText.isBlank()) View.GONE else View.VISIBLE

        val weightText = foodItem.weight.trim()
        binding.foodWeight.text = weightText
        binding.foodWeight.visibility = if (weightText.isBlank()) View.GONE else View.VISIBLE

        val descriptionText = foodItem.description.trim()
        binding.foodDescription.text = descriptionText
        binding.foodDescription.visibility = if (descriptionText.isBlank()) View.GONE else View.VISIBLE

        // Existing cart count badge
        val existingInCart = CartManager.getCartItems().firstOrNull { it.id == foodItem.id }?.quantity ?: 0
        if (existingInCart > 0) {
            binding.inCartBadge.text = context.getString(R.string.in_cart_count, existingInCart)
            binding.inCartBadge.visibility = View.VISIBLE
        } else {
            binding.inCartBadge.visibility = View.GONE
        }

        // Pricing, discount badge, and savings label (guards against offerPrice == 0)
        if (foodItem.hasValidOffer) {
            val savings = foodItem.originalPrice - foodItem.offerPrice
            val pct = foodItem.discountPercent

            binding.foodOriginalPrice.apply {
                text = context.getString(R.string.price_format, foodItem.originalPrice)
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                visibility = View.VISIBLE
            }
            binding.foodOfferPrice.apply {
                text = context.getString(R.string.price_format, foodItem.offerPrice)
                setTextColor(ContextCompat.getColor(context, R.color.price_accent))
            }
            binding.savingsLabel.apply {
                text = context.getString(R.string.save_amount_format, savings)
                visibility = if (savings > 0) View.VISIBLE else View.GONE
            }
            binding.discountBadge.apply {
                text = context.getString(R.string.discount_format, pct)
                visibility = if (pct > 0) View.VISIBLE else View.GONE
            }
        } else {
            binding.foodOriginalPrice.apply {
                paintFlags = paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                visibility = View.GONE
            }
            binding.savingsLabel.visibility = View.GONE
            binding.discountBadge.visibility = View.GONE
            binding.foodOfferPrice.apply {
                text = context.getString(R.string.price_format, foodItem.originalPrice)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            }
        }

        Glide.with(context)
            .load(foodItem.imageUrl.ifBlank { R.drawable.default_img })
            .placeholder(R.drawable.default_img)
            .error(R.drawable.ic_placeholder_image)
            .centerCrop()
            .into(binding.foodImage)
    }

    private fun updateQuantityUI() {
        if (_binding == null) return
        binding.quantityText.text = quantity.toString()
        binding.minusButton.alpha = if (quantity > 1) 1f else 0.35f
        binding.minusButton.isEnabled = quantity > 1

        val total = foodItem.effectivePrice * quantity
        binding.addToCartButton.text = if (total > 0) {
            getString(R.string.add_to_cart_with_price, total)
        } else {
            getString(R.string.add_to_cart)
        }
    }

    private fun handlePlusClick() {
        if (quantity < MAX_QUANTITY) {
            quantity++
            updateQuantityUI()
        } else {
            showToast(getString(R.string.max_quantity_reached))
        }
    }

    private fun handleMinusClick() {
        if (quantity > 1) {
            quantity--
            updateQuantityUI()
        }
    }

    private fun handleAddToCart() {
        if (foodItem.id.isBlank()) {
            showToast(getString(R.string.failed_to_add_to_cart))
            return
        }

        val existingQty = CartManager.getCartItems().firstOrNull { it.id == foodItem.id }?.quantity ?: 0
        if (existingQty >= MAX_QUANTITY) {
            showToast(getString(R.string.max_quantity_reached))
            return
        }
        val addableQty = (MAX_QUANTITY - existingQty).coerceAtMost(quantity)
        val itemToAdd = foodItem.copy(quantity = addableQty)

        try {
            CartManager.addToCart(requireContext(), itemToAdd)
            parentFragmentManager.setFragmentResult(RESULT_KEY_CART_UPDATED, Bundle.EMPTY)
            showToast(getString(R.string.item_added_to_cart, foodItem.name, addableQty))
            dismiss()
        } catch (_: Exception) {
            showToast(getString(R.string.failed_to_add_to_cart))
        }
    }

    private fun handleClick(action: () -> Unit) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastClickTime > DEBOUNCE_DELAY_MS) {
            lastClickTime = currentTime
            requireContext().vibrateDevice(35)
            action()
        }
    }

    private fun showToast(message: String) {
        context?.let {
            Toast.makeText(it, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_QUANTITY, quantity)
    }
}