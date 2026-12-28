// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.fragments

import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.OrderItemAdapter
import com.foodordering.krishnafoods.admin.model.Order
import com.foodordering.krishnafoods.admin.util.formatToReadableDate
import com.foodordering.krishnafoods.admin.util.setOrderStatusColor
import com.foodordering.krishnafoods.admin.viewmodel.OrderDetailsViewModel
import com.foodordering.krishnafoods.databinding.FragmentOrderDetailsBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OrderDetailsFragment : Fragment(R.layout.fragment_order_details) {

    private var _binding: FragmentOrderDetailsBinding? = null
    private val binding get() = _binding!!

    // Scoped to Fragment
    private val viewModel: OrderDetailsViewModel by viewModels()
    private var currentOrder: Order? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOrderDetailsBinding.bind(view)

        // Receive Order Object Safely from Arguments (Bundle)
        currentOrder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arguments?.getParcelable("order_data", Order::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getParcelable("order_data")
        }

        if (currentOrder == null) {
            Toast.makeText(requireContext(), "Error loading order details", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack()
            return
        }

        setupUI()
        populateData(currentOrder!!)
        observeViewModel()
    }

    private fun setupUI() {
        // Handle Insets for Fragments
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.toolbar.updatePadding(top = bars.top)
            view.updatePadding(bottom = bars.bottom)
            insets
        }

        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnUpdateStatus.setOnClickListener { showStatusUpdateDialog() }
    }

    private fun populateData(order: Order) {
        binding.apply {
            tvShopName.text = order.shopName
            tvAddress.text = order.address
            tvContact.text = order.contact
            tvTotalAmount.text = order.formattedTotal
            tvStatus.text = order.status
            tvDate.text = order.orderDate.formatToReadableDate()

            // Extension function call
            statusCard.setOrderStatusColor(order.status, tvStatus)

            // Setup Items Recycler
            recyclerViewItems.layoutManager = LinearLayoutManager(requireContext())
            recyclerViewItems.adapter = OrderItemAdapter(order.items)

            // Hide update button if already Delivered/Rejected
            if (order.isDelivered() || order.isRejected()) {
                btnUpdateStatus.visibility = View.GONE
            }
        }
    }

    private fun showStatusUpdateDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_update_status, null)
        val etReason = dialogView.findViewById<EditText>(R.id.etReason)

        AlertDialog.Builder(requireContext())
            .setTitle("Update Order Status")
            .setView(dialogView)
            .setPositiveButton("Accept") { _, _ ->
                currentOrder?.let { viewModel.updateOrderStatus(it.orderId, "Accepted", null, it.userId) }
            }
            .setNegativeButton("Reject") { _, _ ->
                val reason = etReason.text.toString()
                if (reason.isBlank()) {
                    Toast.makeText(requireContext(), "Rejection reason required", Toast.LENGTH_SHORT).show()
                } else {
                    currentOrder?.let { viewModel.updateOrderStatus(it.orderId, "Rejected", reason, it.userId) }
                }
            }
            .setNeutralButton("Cancel", null)
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.statusUpdateResult.collectLatest { result ->
                        result?.onSuccess { status ->
                            Toast.makeText(requireContext(), "Status updated to $status", Toast.LENGTH_SHORT).show()
                            binding.tvStatus.text = status

                            // Update visual color immediately
                            binding.statusCard.setOrderStatusColor(status, binding.tvStatus)

                            if (status == "Rejected" || status == "Delivered") {
                                binding.btnUpdateStatus.visibility = View.GONE
                            }
                        }?.onFailure {
                            Toast.makeText(requireContext(), "Update Failed: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                launch {
                    viewModel.isLoading.collectLatest { isLoading ->
                        binding.btnUpdateStatus.isEnabled = !isLoading
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}