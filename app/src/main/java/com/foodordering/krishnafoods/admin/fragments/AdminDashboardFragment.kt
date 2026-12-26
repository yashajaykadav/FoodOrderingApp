// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.fragments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.AdminOptionAdapter
import com.foodordering.krishnafoods.admin.model.AdminOption
import com.foodordering.krishnafoods.core.util.getCountOrDash
import com.foodordering.krishnafoods.databinding.FragmentAdminDashboardBinding
import com.foodordering.krishnafoods.user.activity.MainActivity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class AdminDashboardFragment : Fragment(R.layout.fragment_admin_dashboard) {

    private lateinit var binding: FragmentAdminDashboardBinding
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding = FragmentAdminDashboardBinding.bind(view)

        setupUI()
        setupRecycler()
        fetchDashboardStats()
    }

    private fun setupUI() {
        // Toolbar handling is slightly different in Fragments if you want them to scroll
        binding.adminToolbar.setNavigationOnClickListener {
            requireActivity().onBackPressed()
        }

        binding.btnBackToUser.setOnClickListener {
            startActivity(Intent(requireContext(), MainActivity::class.java))
            requireActivity().finish()
        }
    }

    private fun setupRecycler() {
        // Map titles to the IDs we created in admin_nav_graph.xml
        val options = listOf(
            AdminOption("Manage Items", R.drawable.ic_food, R.id.nav_manage_items),
            AdminOption("View Orders", R.drawable.ic_orders, R.id.nav_view_orders),
            AdminOption("Delivered Orders", R.drawable.ic_delivered_order, R.id.nav_delivered_orders),
            AdminOption("Feedback", R.drawable.ic_feedback, R.id.nav_feedback),
            AdminOption("User Enquiries", R.drawable.ic_chat, R.id.nav_user_enquiries),
            AdminOption("Settings", R.drawable.ic_admin_manage, R.id.nav_settings),
            AdminOption("Manage Ads", R.drawable.ic_advertise, R.id.nav_manage_ads)
        )

        binding.recyclerViewAdminOptions.apply {
            layoutManager = GridLayoutManager(requireContext(), 3)
            adapter = AdminOptionAdapter(options) // Context is not passed anymore
            setHasFixedSize(true)
        }
    }

    private fun fetchDashboardStats() {
        // Use viewLifecycleOwner to avoid memory leaks
        viewLifecycleOwner.lifecycleScope.launch {
            binding.statsCard.alpha = 0f

            val pendingDeferred = async {
                firestore.collection("orders").whereEqualTo("status", "Pending").getCountOrDash()
            }
            val deliveredDeferred = async {
                firestore.collection("orders").whereEqualTo("status", "Delivered").getCountOrDash()
            }
            val menuDeferred = async {
                firestore.collection("foods").getCountOrDash()
            }

            binding.apply {
                txtPending.text = pendingDeferred.await()
                txtDelivered.text = deliveredDeferred.await()
                txtMenuItems.text = menuDeferred.await()
                statsCard.animate().alpha(1f).setDuration(400).start()
            }
        }
    }
}