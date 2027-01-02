/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 * ADCET CSE 2026
 */

package com.foodordering.krishnafoods.user.fragment

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.UserFragmentMenuBinding
import com.foodordering.krishnafoods.user.adapter.BannerAdapter
import com.foodordering.krishnafoods.user.adapter.DealAdapter
import com.foodordering.krishnafoods.user.adapter.FoodAdapter
import com.foodordering.krishnafoods.user.manager.BannerManager
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.util.AppUpdateHelper
import com.foodordering.krishnafoods.user.util.GridSpacingItemDecoration
import com.foodordering.krishnafoods.user.util.fadeIn
import com.foodordering.krishnafoods.user.util.slideDownAndHide
import com.foodordering.krishnafoods.user.util.slideUpAndShow
import com.foodordering.krishnafoods.user.util.vibrateDevice
import com.foodordering.krishnafoods.user.viewmodel.FoodItem
import com.foodordering.krishnafoods.user.viewmodel.FoodViewModel
import com.foodordering.krishnafoods.user.viewmodel.SortOption
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MenuFragment : Fragment() {

    private companion object {
        const val CART_TAB_INDEX = 1
        const val GRID_SPAN = 2
        const val GRID_SPACING_DP = 12
        const val MAX_QUANTITY = 99
    }

    private var _binding: UserFragmentMenuBinding? = null
    private val binding get() = _binding!!

    private lateinit var bannerManager: BannerManager
    private lateinit var foodAdapter: FoodAdapter
    private lateinit var dealAdapter: DealAdapter
    private var gridDecoration: GridSpacingItemDecoration? = null
    private var isUpdatingChips = false
    private var isSyncingSearch = false

    private val foodViewModel: FoodViewModel by viewModels()
    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            // Optional: Handle if user cancelled the update
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = UserFragmentMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bannerManager = BannerManager(binding.heroViewPager, viewLifecycleOwner.lifecycleScope)

        parentFragmentManager.setFragmentResultListener(
            FoodDetailDialogFragment.RESULT_KEY_CART_UPDATED,
            viewLifecycleOwner
        ) { _, _ -> updateCartUI(CartManager.getCartItems()) }

        setupUI()
        applyBottomDockInsets()
        setupObservers()
        observeCart()
        loadData()
        AppUpdateHelper(requireActivity(), binding.root).checkForUpdate(updateLauncher)
    }

    override fun onStart() {
        super.onStart()
        foodViewModel.startListeningToFoodItems()
    }

    override fun onResume() {
        super.onResume()
        if (binding.heroViewPager.isVisible) {
            bannerManager.startAutoScroll()
        }
        updateCartUI(CartManager.getCartItems())
    }

    override fun onPause() {
        super.onPause()
        bannerManager.stopAutoScroll()
    }

    override fun onStop() {
        super.onStop()
        foodViewModel.stopListening()
    }

    override fun onDestroyView() {
        bannerManager.stopAutoScroll()
        bannerManager.detachPageCallback()
        binding.recyclerView.adapter = null
        binding.dealsRecyclerView.adapter = null
        binding.heroViewPager.adapter = null
        gridDecoration = null
        _binding = null
        super.onDestroyView()
    }

    private fun setupUI() {
        foodAdapter = FoodAdapter(
            foodList = mutableListOf(),
            onItemClick = { foodItem -> showFoodDetailDialog(foodItem) },
            onAddClick = { foodItem -> handleQuickAdd(foodItem) },
            onQuantityChange = { foodItem, newQty -> handleQuantityChange(foodItem, newQty) }
        )

        dealAdapter = DealAdapter(
            onItemClick = { foodItem -> showFoodDetailDialog(foodItem) },
            onAddClick = { foodItem -> handleQuickAdd(foodItem) },
            onQuantityChange = { foodItem, newQty -> handleQuantityChange(foodItem, newQty) }
        )

        val spacingPx = (GRID_SPACING_DP * resources.displayMetrics.density).roundToInt()
        gridDecoration = GridSpacingItemDecoration(GRID_SPAN, spacingPx, true)

        binding.dealsRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = dealAdapter
            setHasFixedSize(true)
        }

        binding.recyclerView.adapter = foodAdapter
        binding.recyclerView.setHasFixedSize(false)
        applyLayoutMode(foodViewModel.isGridView.value ?: true)

        // Restore search text if ViewModel already has one
        val existingQuery = foodViewModel.searchQuery.value.orEmpty()
        if (existingQuery.isNotEmpty()) {
            isSyncingSearch = true
            binding.searchInput.setText(existingQuery)
            binding.searchInput.setSelection(existingQuery.length)
            binding.btnClearSearch.isVisible = true
            isSyncingSearch = false
        }

        binding.searchInput.doAfterTextChanged { text ->
            val value = text?.toString().orEmpty()
            binding.btnClearSearch.isVisible = value.isNotEmpty()
            if (!isSyncingSearch) {
                foodViewModel.setSearchQuery(value)
                applyFilters()
            }
        }
        binding.btnClearSearch.setOnClickListener {
            binding.searchInput.text?.clear()
        }
        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                binding.searchInput.clearFocus()
                true
            } else {
                false
            }
        }

        binding.categoryChipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
            if (isUpdatingChips) return@setOnCheckedStateChangeListener
            val selectedId = checkedIds.firstOrNull()
            val chip = selectedId?.let { group.findViewById<Chip>(it) }
            val tagCategory = chip?.tag as? String
            foodViewModel.setSelectedCategory(tagCategory)
            applyFilters()
        }

        binding.btnSort.setOnClickListener { showSortMenu(it) }
        binding.btnToggleView.setOnClickListener { foodViewModel.toggleViewMode() }
        binding.viewCartBar.setOnClickListener { navigateToCart() }
    }

    private fun applyBottomDockInsets() {
        val cartParams = binding.viewCartBar.layoutParams as ViewGroup.MarginLayoutParams
        val initialCartBottom = cartParams.bottomMargin
        val initialScrollBottom = binding.menuScrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            cartParams.bottomMargin = initialCartBottom + navBottom
            binding.viewCartBar.layoutParams = cartParams
            binding.menuScrollView.updatePadding(bottom = initialScrollBottom + navBottom)
            insets
        }
    }

    private fun setupObservers() {
        foodViewModel.foodItems.observe(viewLifecycleOwner) {
            showLoading(false)
            applyFilters()
        }

        foodViewModel.categories.observe(viewLifecycleOwner) { categories ->
            setupCategoryChips(categories)
        }

        foodViewModel.sortOption.observe(viewLifecycleOwner) { option ->
            binding.tvSortLabel.text = when (option) {
                SortOption.NAME_ASC -> getString(R.string.sort)
                SortOption.PRICE_LOW_TO_HIGH -> "Low–High"
                SortOption.PRICE_HIGH_TO_LOW -> "High–Low"
                SortOption.BIGGEST_DISCOUNT -> "Savings"
                null -> getString(R.string.sort)
            }
            applyFilters()
        }

        foodViewModel.isGridView.observe(viewLifecycleOwner) { isGrid ->
            applyLayoutMode(isGrid)
        }

        foodViewModel.errorMessage.observe(viewLifecycleOwner) { errorMsg ->
            if (errorMsg != null && foodViewModel.foodItems.value.isNullOrEmpty()) {
                showLoading(false)
                showErrorState()
            }
        }
    }

    private fun observeCart() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                CartManager.cartFlow.collect { items ->
                    updateCartUI(items)
                }
            }
        }
    }

    private fun applyLayoutMode(isGrid: Boolean) {
        val rv = binding.recyclerView
        gridDecoration?.let { rv.removeItemDecoration(it) }

        if (isGrid) {
            rv.layoutManager = GridLayoutManager(requireContext(), GRID_SPAN)
            gridDecoration?.let { rv.addItemDecoration(it) }
            binding.btnToggleView.setImageResource(R.drawable.ic_list_view_24)
        } else {
            rv.layoutManager = LinearLayoutManager(requireContext())
            binding.btnToggleView.setImageResource(R.drawable.ic_grid_view_24)
        }
        foodAdapter.setGridMode(isGrid)
    }

    private fun showSortMenu(anchor: View) {
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, 1, 0, R.string.sort_name_asc)
            menu.add(0, 2, 1, R.string.sort_price_low)
            menu.add(0, 3, 2, R.string.sort_price_high)
            menu.add(0, 4, 3, R.string.sort_discount)
            setOnMenuItemClickListener { item ->
                val option = when (item.itemId) {
                    1 -> SortOption.NAME_ASC
                    2 -> SortOption.PRICE_LOW_TO_HIGH
                    3 -> SortOption.PRICE_HIGH_TO_LOW
                    4 -> SortOption.BIGGEST_DISCOUNT
                    else -> SortOption.NAME_ASC
                }
                foodViewModel.setSortOption(option)
                true
            }
            show()
        }
    }

    private fun loadData() {
        showLoading(foodViewModel.foodItems.value.isNullOrEmpty())
        fetchBanners()
    }

    private fun setBannerVisible(visible: Boolean) {
        binding.bannerContainer.isVisible = visible
        binding.heroViewPager.isVisible = visible
        binding.dotsIndicator.isVisible = visible
    }

    private fun fetchBanners() {
        if (!isNetworkAvailable()) {
            setBannerVisible(false)
            return
        }

        FirebaseFirestore.getInstance().collection("advertisements")
            .whereEqualTo("isActive", true)
            .orderBy("timestamp")
            .limit(10)
            .get()
            .addOnSuccessListener { result ->
                if (!isAdded || _binding == null) return@addOnSuccessListener
                val urls = result.documents.mapNotNull { it.getString("imageUrl") }
                if (urls.isNotEmpty()) {
                    val adapter = BannerAdapter { /* Handle banner click if needed */ }
                    binding.heroViewPager.adapter = adapter
                    adapter.submitList(urls)
                    binding.dotsIndicator.setViewPager2(binding.heroViewPager)

                    bannerManager.setupTransformer()
                    bannerManager.attachPageCallback()
                    bannerManager.startAutoScroll()

                    setBannerVisible(true)
                    binding.heroViewPager.fadeIn()
                } else {
                    setBannerVisible(false)
                }
            }
            .addOnFailureListener {
                if (isAdded && _binding != null) {
                    setBannerVisible(false)
                }
            }
    }

    private fun setupCategoryChips(categories: List<String>) {
        val group = binding.categoryChipGroup
        isUpdatingChips = true
        group.removeAllViews()

        val activeCategory = foodViewModel.selectedCategory.value

        val allChip = createCategoryChip(getString(R.string.category_all), null)
        group.addView(allChip)

        var chipToCheckId = allChip.id
        categories.forEach { category ->
            val chip = createCategoryChip(category, category)
            group.addView(chip)
            if (category == activeCategory) {
                chipToCheckId = chip.id
            }
        }

        binding.categoryScrollView.isVisible = categories.isNotEmpty()
        group.check(chipToCheckId)
        isUpdatingChips = false
    }

    private fun createCategoryChip(label: String, categoryTag: String?): Chip {
        val ctx = requireContext()
        val strokeWidthPx = resources.displayMetrics.density
        return Chip(ctx).apply {
            id = View.generateViewId()
            text = label
            tag = categoryTag
            isCheckable = true
            isCheckedIconVisible = false
            ensureAccessibleTouchTarget(0)
            minHeight = (36 * resources.displayMetrics.density).roundToInt()
            chipBackgroundColor = ContextCompat.getColorStateList(ctx, R.color.kf_chip_bg)
            setTextColor(ContextCompat.getColorStateList(ctx, R.color.kf_chip_text))
            chipStrokeColor = ContextCompat.getColorStateList(ctx, R.color.divider_subtle)
            chipStrokeWidth = strokeWidthPx
            chipCornerRadius = 18 * resources.displayMetrics.density
            textSize = 13f
        }
    }

    private fun applyFilters() {
        val allItems = foodViewModel.foodItems.value ?: return
        val filtered = foodViewModel.getFilteredItems()
        val activeCategory = foodViewModel.selectedCategory.value
        val isFiltering = !activeCategory.isNullOrBlank() ||
            foodViewModel.searchQuery.value.orEmpty().isNotBlank()

        // Hot Deals carousel shows only while browsing unfiltered catalog
        val deals = if (!isFiltering) foodViewModel.getDealItems() else emptyList()
        dealAdapter.submitList(deals)
        binding.dealsSection.isVisible = deals.isNotEmpty()

        // Update section header count
        val sectionName = activeCategory?.takeIf { it.isNotBlank() } ?: getString(R.string.all_products)
        binding.catalogTitle.text = if (filtered.size == 1) {
            getString(R.string.catalog_count_single, sectionName)
        } else {
            getString(R.string.catalog_count_format, sectionName, filtered.size)
        }

        foodAdapter.updateList(filtered)

        when {
            filtered.isNotEmpty() -> {
                binding.emptyStateView.isVisible = false
                binding.catalogHeader.isVisible = true
                binding.recyclerView.isVisible = true
                updateCartUI(CartManager.getCartItems())
            }
            allItems.isEmpty() && foodViewModel.errorMessage.value != null -> {
                showErrorState()
            }
            isFiltering -> {
                showEmptyState(
                    title = getString(R.string.no_items_found),
                    message = getString(R.string.empty_filter_hint),
                    actionLabel = getString(R.string.clear_filters)
                ) {
                    resetFilters()
                }
            }
            else -> {
                showEmptyState(
                    title = getString(R.string.no_items_found),
                    message = getString(R.string.empty_catalog_hint),
                    actionLabel = null,
                    action = null
                )
            }
        }
    }

    private fun resetFilters() {
        foodViewModel.clearFilters()
        isSyncingSearch = true
        binding.searchInput.text?.clear()
        binding.btnClearSearch.isVisible = false
        isSyncingSearch = false
        setupCategoryChips(foodViewModel.categories.value.orEmpty())
        applyFilters()
    }

    private fun handleQuickAdd(foodItem: FoodItem) {
        if (foodItem.id.isBlank()) {
            Toast.makeText(requireContext(), R.string.failed_to_add_to_cart, Toast.LENGTH_SHORT).show()
            return
        }

        val currentQty = CartManager.getCartItems().firstOrNull { it.id == foodItem.id }?.quantity ?: 0
        if (currentQty >= MAX_QUANTITY) {
            Toast.makeText(requireContext(), R.string.max_quantity_reached, Toast.LENGTH_SHORT).show()
            return
        }

        try {
            requireContext().vibrateDevice(30)
            CartManager.addToCart(requireContext(), foodItem.copy(quantity = 1))
        } catch (_: Exception) {
            Toast.makeText(requireContext(), R.string.failed_to_add_to_cart, Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleQuantityChange(foodItem: FoodItem, newQty: Int) {
        if (foodItem.id.isBlank()) return
        if (newQty > MAX_QUANTITY) {
            Toast.makeText(requireContext(), R.string.max_quantity_reached, Toast.LENGTH_SHORT).show()
            return
        }
        requireContext().vibrateDevice(25)
        CartManager.updateItemQuantity(requireContext(), foodItem.id, newQty)
    }

    private fun updateCartUI(items: List<FoodItem>) {
        if (_binding == null) return

        // Sync inline ADD / stepper controls across both adapters
        val qtyMap = items.associate { it.id to it.quantity }
        foodAdapter.updateCartQuantities(qtyMap)
        dealAdapter.updateCartQuantities(qtyMap)

        val totalQty = items.sumOf { it.quantity }
        val totalPrice = items.sumOf { it.effectivePrice * it.quantity }
        val totalSavings = items.sumOf {
            if (it.hasValidOffer) (it.originalPrice - it.offerPrice) * it.quantity else 0
        }

        if (totalQty > 0) {
            binding.cartBarCount.text = totalQty.toString()
            binding.cartBarSummary.text = getString(R.string.price_format, totalPrice)
            if (totalSavings > 0) {
                binding.cartBarSaving.text = getString(R.string.save_amount_format, totalSavings)
                binding.cartBarSaving.isVisible = true
            } else {
                binding.cartBarSaving.isVisible = false
            }
            binding.viewCartBar.slideUpAndShow()
        } else {
            binding.viewCartBar.slideDownAndHide()
        }
    }

    private fun navigateToCart() {
        activity?.findViewById<ViewPager2>(R.id.viewPager)?.setCurrentItem(CART_TAB_INDEX, true)
    }

    private fun showFoodDetailDialog(foodItem: FoodItem) {
        FoodDetailDialogFragment.newInstance(foodItem)
            .apply { setStyle(DialogFragment.STYLE_NORMAL, R.style.CustomDialogTheme) }
            .show(parentFragmentManager, "FoodDetailDialogFragment")
    }

    private fun showLoading(isLoading: Boolean) {
        binding.loadingAnimation.isVisible = isLoading
        if (isLoading) {
            binding.catalogHeader.isVisible = false
            binding.dealsSection.isVisible = false
            binding.recyclerView.isVisible = false
            binding.emptyStateView.isVisible = false
        } else {
            binding.loadingAnimation.cancelAnimation()
            updateCartUI(CartManager.getCartItems())
        }
    }

    private fun showErrorState() {
        showEmptyState(
            title = getString(R.string.error_title),
            message = getString(R.string.error_loading_products),
            actionLabel = getString(R.string.retry)
        ) {
            showLoading(true)
            foodViewModel.startListeningToFoodItems()
            fetchBanners()
        }
    }

    private fun showEmptyState(
        title: String,
        message: String,
        actionLabel: String?,
        action: (() -> Unit)?
    ) {
        binding.dealsSection.isVisible = false
        binding.recyclerView.isVisible = false
        binding.emptyStateView.isVisible = true
        binding.emptyStateTitle.text = title
        binding.emptyStateMessage.text = message

        if (actionLabel != null && action != null) {
            binding.emptyStateActionButton.text = actionLabel
            binding.emptyStateActionButton.isVisible = true
            binding.emptyStateActionButton.setOnClickListener { action() }
        } else {
            binding.emptyStateActionButton.isVisible = false
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
