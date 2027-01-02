// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserFragmentCartBinding
import com.foodordering.krishnafoods.user.activity.OrderConfirmationActivity
import com.foodordering.krishnafoods.user.adapter.CartAdapter
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.util.vibrateDevice
import com.foodordering.krishnafoods.user.viewmodel.FoodItem
import kotlinx.coroutines.launch

class CartFragment : Fragment() {

    private companion object {
        const val MENU_TAB_INDEX = 0
    }

    private var _binding: UserFragmentCartBinding? = null
    private val binding get() = _binding!!

    private lateinit var cartAdapter: CartAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = UserFragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupClickListeners()
        applyBottomDockInsets()
        observeCart()
    }

    private fun applyBottomDockInsets() {
        val checkoutParams = binding.checkoutCard.layoutParams as ViewGroup.MarginLayoutParams
        val initialCheckoutBottom = checkoutParams.bottomMargin
        val initialScrollBottom = binding.cartScrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            checkoutParams.bottomMargin = initialCheckoutBottom + navBottom
            binding.checkoutCard.layoutParams = checkoutParams
            binding.cartScrollView.updatePadding(bottom = initialScrollBottom + navBottom)
            insets
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.recyclerViewCart.adapter = null
        _binding = null
    }

    private fun setupRecyclerView() {
        cartAdapter = CartAdapter(
            cartItems = mutableListOf(),
            onRemoveClick = { updateSummaryUI(CartManager.getCartItems()) },
            onQuantityChanged = { updateSummaryUI(CartManager.getCartItems()) }
        )
        binding.recyclerViewCart.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = cartAdapter
            setHasFixedSize(false)
        }
    }

    private fun setupClickListeners() {
        binding.btnCheckout.setOnClickListener {
            if (cartAdapter.itemCount > 0) {
                startActivity(Intent(requireContext(), OrderConfirmationActivity::class.java))
            } else {
                Toast.makeText(requireContext(), getString(R.string.cart_empty), Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnStartShopping.setOnClickListener { navigateToMenu() }
        binding.btnAddMoreItems.setOnClickListener { navigateToMenu() }

        binding.btnClearCart.setOnClickListener {
            if (CartManager.getCartItems().isEmpty()) return@setOnClickListener
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.clear_cart_title)
                .setMessage(R.string.clear_cart_message)
                .setPositiveButton(R.string.clear_cart) { _, _ ->
                    requireContext().vibrateDevice(30)
                    CartManager.clearCart(requireContext())
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun navigateToMenu() {
        requireContext().vibrateDevice(25)
        activity?.findViewById<ViewPager2>(R.id.viewPager)?.setCurrentItem(MENU_TAB_INDEX, true)
    }

    private fun observeCart() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                CartManager.cartFlow.collect { items ->
                    cartAdapter.updateCartItems(items.toMutableList())
                    updateSummaryUI(items)
                }
            }
        }
    }

    private fun updateSummaryUI(items: List<FoodItem>) {
        if (_binding == null) return

        val isEmpty = items.isEmpty()
        binding.emptyGroup.isVisible = isEmpty
        binding.contentGroup.isVisible = !isEmpty
        if (isEmpty) return

        val itemCount = items.sumOf { it.quantity }
        val mrpTotal = items.sumOf { it.originalPrice * it.quantity }
        val total = items.sumOf { it.effectivePrice * it.quantity }
        val savings = (mrpTotal - total).coerceAtLeast(0)

        binding.cartItemsCount.text = resources.getQuantityString(
            R.plurals.cart_items_count, itemCount, itemCount
        )

        // Savings banner
        if (savings > 0) {
            binding.savingsBanner.isVisible = true
            binding.tvSavingsBanner.text = getString(R.string.cart_savings_banner, savings)
            binding.discountRow.isVisible = true
            binding.tvDiscountTotal.text = getString(R.string.discount_negative, savings)
            binding.checkoutSavingsText.isVisible = true
            binding.checkoutSavingsText.text = getString(R.string.save_amount_format, savings)
        } else {
            binding.savingsBanner.isVisible = false
            binding.discountRow.isVisible = false
            binding.checkoutSavingsText.isVisible = false
        }

        // Bill summary
        binding.tvMrpTotal.text = getString(R.string.price_format, mrpTotal)
        binding.tvGrandTotal.text = getString(R.string.price_format, total)
        binding.totalConfirmAmount.text = getString(R.string.price_format, total)
    }
}
