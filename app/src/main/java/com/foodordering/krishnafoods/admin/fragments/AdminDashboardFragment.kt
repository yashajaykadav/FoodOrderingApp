// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.fragments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.activity.DeliveredOrdersActivity
import com.foodordering.krishnafoods.admin.activity.ManageItemsActivity
import com.foodordering.krishnafoods.admin.activity.OrdersActivity
import com.foodordering.krishnafoods.admin.adapter.AdminOptionAdapter
import com.foodordering.krishnafoods.admin.model.AdminOption
import com.foodordering.krishnafoods.core.util.getCountOrDash
import com.foodordering.krishnafoods.databinding.FragmentAdminDashboardBinding
import com.foodordering.krishnafoods.user.activity.MainActivity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class AdminDashboardFragment : Fragment(R.layout.fragment_admin_dashboard) {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAdminDashboardBinding.bind(view)

        setupInsets()
        setupUI()
        setupStatShortcuts()
        setupRecycler()
        fetchDashboardStats()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            fetchDashboardStats()
        }
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.adminToolbar.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )
            view.updatePadding(bottom = systemBars.bottom)
            insets
        }
    }

    private fun setupUI() {
        binding.swipeRefreshDashboard.setColorSchemeResources(R.color.brand_primary)
        binding.swipeRefreshDashboard.setOnRefreshListener {
            fetchDashboardStats()
        }

        binding.btnBackToUser.setOnClickListener {
            startActivity(Intent(requireContext(), MainActivity::class.java))
            requireActivity().finish()
        }
    }

    private fun setupStatShortcuts() {
        val openPendingOrders = {
            startActivity(Intent(requireContext(), OrdersActivity::class.java).apply {
                putExtra(OrdersActivity.EXTRA_INITIAL_FILTER, "Pending")
            })
        }
        binding.pendingOrdersCard.setOnClickListener { openPendingOrders() }

        binding.statAccepted.setOnClickListener {
            startActivity(Intent(requireContext(), OrdersActivity::class.java).apply {
                putExtra(OrdersActivity.EXTRA_INITIAL_FILTER, "Accepted")
            })
        }

        binding.statDelivered.setOnClickListener {
            startActivity(Intent(requireContext(), DeliveredOrdersActivity::class.java))
        }

        binding.statProducts.setOnClickListener {
            startActivity(Intent(requireContext(), ManageItemsActivity::class.java))
        }
    }

    private fun setupRecycler() {
        val orderOptions = listOf(
            AdminOption("View Orders", R.drawable.ic_orders, R.id.nav_orders),
            AdminOption("Delivered Orders", R.drawable.ic_delivered_order, R.id.nav_delivered_orders),
            AdminOption("User Enquiries", R.drawable.ic_chat, R.id.nav_user_enquiries),
            AdminOption("Feedback", R.drawable.ic_feedback, R.id.nav_feedback)
        )
        val storeOptions = listOf(
            AdminOption("Manage Items", R.drawable.ic_food, R.id.nav_manage_items),
            AdminOption("Manage Ads", R.drawable.ic_advertise, R.id.nav_manage_ads),
            AdminOption("Settings", R.drawable.ic_admin_manage, R.id.nav_settings)
        )

        listOf(
            binding.recyclerViewOrderActions to orderOptions,
            binding.recyclerViewStoreActions to storeOptions
        ).forEach { (recyclerView, options) ->
            recyclerView.apply {
                itemAnimator = null
                layoutAnimation = android.view.animation.AnimationUtils.loadLayoutAnimation(
                    requireContext(), R.anim.layout_fall_down
                )
                layoutManager = GridLayoutManager(requireContext(), 2)
                adapter = AdminOptionAdapter(options)
                setHasFixedSize(true)
                scheduleLayoutAnimation()
            }
        }
    }

    private fun fetchDashboardStats() {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.swipeRefreshDashboard.isRefreshing = true
            try {
                val (pending, accepted, delivered, products) = coroutineScope {
                    val pendingDeferred = async {
                        firestore.collection("orders").whereEqualTo("status", "Pending").getCountOrDash()
                    }
                    val acceptedDeferred = async {
                        firestore.collection("orders").whereEqualTo("status", "Accepted").getCountOrDash()
                    }
                    val deliveredDeferred = async {
                        firestore.collection("orders").whereEqualTo("status", "Delivered").getCountOrDash()
                    }
                    val menuDeferred = async {
                        firestore.collection("foods").getCountOrDash()
                    }
                    listOf(
                        pendingDeferred.await(),
                        acceptedDeferred.await(),
                        deliveredDeferred.await(),
                        menuDeferred.await()
                    )
                }

                _binding?.apply {
                    txtPending.text = pending
                    txtAccepted.text = accepted
                    txtDelivered.text = delivered
                    txtMenuItems.text = products
                }
            } finally {
                _binding?.swipeRefreshDashboard?.isRefreshing = false
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}