/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.admin.activity

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.admin.adapter.EnquiryAdapter
import com.foodordering.krishnafoods.core.viewmodel.EnquiryCoreViewModel
import com.foodordering.krishnafoods.databinding.AdminActivityEnquiryBinding
import com.foodordering.krishnafoods.user.util.showToast

class AdminEnquiryActivity : AppCompatActivity() {

    private val viewModel: EnquiryCoreViewModel by viewModels()
    private lateinit var binding: AdminActivityEnquiryBinding
    private lateinit var adapter: EnquiryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Enable Full Screen (Edge-to-Edge)
        enableEdgeToEdge()

        binding = AdminActivityEnquiryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 2. SMART INSETS:
        // Apply 'Top' padding to Toolbar (so it stays colored behind status bar)
        // Apply 'Bottom' padding to Root (so list doesn't get hidden by nav bar)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            // Pad the Toolbar down so content isn't covered by Status Bar
            binding.enquiryToolbar.updatePadding(top = bars.top)

            // Pad the Root view up so List isn't covered by Navigation Bar
            view.updatePadding(bottom = bars.bottom, left = bars.left, right = bars.right)

            insets
        }

        setupUI()
        setupObservers()

        viewModel.startListening(userId = null)
    }

    private fun setupUI() {
        // Light Text (White) for Status Bar because Toolbar is Colored (Accent)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        binding.enquiryToolbar.setNavigationOnClickListener { finish() }

        adapter = EnquiryAdapter { enquiry, replyText ->
            if (replyText.isBlank()) {
                showToast("Reply cannot be empty")
            } else {
                viewModel.sendReply(enquiry, replyText)
            }
        }

        binding.recyclerViewEnquiries.apply {
            layoutManager = LinearLayoutManager(this@AdminEnquiryActivity)
            adapter = this@AdminEnquiryActivity.adapter
            setHasFixedSize(true)
        }
    }

    private fun setupObservers() {
        viewModel.enquiries.observe(this) { list ->
            adapter.submitList(list)
        }

        viewModel.loading.observe(this) { isLoading ->
            binding.progressBar.isVisible = isLoading
        }

        viewModel.message.observe(this) { msg ->
            msg?.let {
                showToast(it)
                viewModel.clearMessage()
            }
        }
    }
}