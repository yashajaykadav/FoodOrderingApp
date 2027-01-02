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
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.EnquiryAdapter
import com.foodordering.krishnafoods.core.viewmodel.EnquiryCoreViewModel
import com.foodordering.krishnafoods.databinding.AdminActivityEnquiryBinding
import com.foodordering.krishnafoods.core.model.Enquiry
import com.foodordering.krishnafoods.user.util.showToast

class AdminEnquiryActivity : AppCompatActivity() {

    private val viewModel: EnquiryCoreViewModel by viewModels()
    private lateinit var binding: AdminActivityEnquiryBinding
    private lateinit var adapter: EnquiryAdapter
    private var allEnquiries: List<Enquiry> = emptyList()
    private var selectedFilter = EnquiryFilter.ALL
    private var searchQuery = ""

    private enum class EnquiryFilter { ALL, UNREAD, REPLIED }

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
                showToast(getString(R.string.reply_empty_error))
            } else {
                viewModel.sendReply(enquiry, replyText)
            }
        }

        binding.searchViewEnquiries.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                searchQuery = query.orEmpty().trim()
                applyEnquiryFilter()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                searchQuery = newText.orEmpty().trim()
                applyEnquiryFilter()
                return true
            }
        })

        binding.chipGroupEnquiryFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedFilter = when (checkedIds.firstOrNull()) {
                binding.chipEnquiryUnread.id -> EnquiryFilter.UNREAD
                binding.chipEnquiryReplied.id -> EnquiryFilter.REPLIED
                else -> EnquiryFilter.ALL
            }
            applyEnquiryFilter()
        }

        binding.recyclerViewEnquiries.apply {
            layoutManager = LinearLayoutManager(this@AdminEnquiryActivity)
            adapter = this@AdminEnquiryActivity.adapter
            setHasFixedSize(true)
        }
    }

    private fun setupObservers() {
        viewModel.enquiries.observe(this) { list ->
            allEnquiries = list.sortedByDescending { it.timestamp }
            applyEnquiryFilter()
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

    private fun applyEnquiryFilter() {
        val normalizedQuery = searchQuery.lowercase()
        val filtered = allEnquiries.filter { enquiry ->
            val matchesFilter = when (selectedFilter) {
                EnquiryFilter.ALL -> true
                EnquiryFilter.UNREAD -> enquiry.reply.isBlank()
                EnquiryFilter.REPLIED -> enquiry.reply.isNotBlank()
            }

            val matchesSearch = normalizedQuery.isEmpty() ||
                enquiry.userName.lowercase().contains(normalizedQuery) ||
                enquiry.message.lowercase().contains(normalizedQuery) ||
                enquiry.reply.lowercase().contains(normalizedQuery)

            matchesFilter && matchesSearch
        }

        adapter.submitList(filtered)
        binding.emptyStateEnquiries.isVisible =
            !(viewModel.loading.value ?: false) && filtered.isEmpty()
    }
}