/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.viewmodel.EnquiryCoreViewModel
import com.foodordering.krishnafoods.databinding.ActivityUserEnquiryBinding
import com.foodordering.krishnafoods.user.adapter.EnquiryAdapter
import com.foodordering.krishnafoods.user.util.playSound
import com.foodordering.krishnafoods.user.util.showToast
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import java.util.Locale

class UserEnquiryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserEnquiryBinding
    private val viewModel: EnquiryCoreViewModel by viewModels()
    private val adapter by lazy { EnquiryAdapter() }
    private val userId: String by lazy { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }

    private var lastImeVisible = false
    private var hasReceivedInitialSnapshot = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityUserEnquiryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (userId.isEmpty()) {
            showToast(getString(R.string.login_required))
            finish()
            return
        }

        setupInsets()
        setupUI()
        prefillOrderHelpIfPresent()
        setupObservers()
        updateSendButtonState()

        viewModel.startListening(userId)
    }

    private fun setupInsets() {
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        val baseComposerBottom = (10 * resources.displayMetrics.density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootEnquiry) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())

            binding.headerBar.updatePadding(top = systemBars.top)
            binding.inputLayout.updatePadding(
                bottom = baseComposerBottom + maxOf(systemBars.bottom, imeInsets.bottom)
            )

            // Keep latest message visible when the soft keyboard opens
            if (imeVisible && !lastImeVisible && adapter.itemCount > 0) {
                binding.recyclerViewEnquiries.post {
                    binding.recyclerViewEnquiries.scrollToPosition(adapter.itemCount - 1)
                }
            }
            lastImeVisible = imeVisible
            insets
        }
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        binding.recyclerViewEnquiries.apply {
            layoutManager = LinearLayoutManager(this@UserEnquiryActivity).apply {
                stackFromEnd = true
            }
            adapter = this@UserEnquiryActivity.adapter
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    updateScrollToBottomVisibility()
                }
            })
        }

        binding.btnScrollToBottom.setOnClickListener {
            scrollToLatest(smooth = true)
        }

        binding.btnRetry.setOnClickListener {
            viewModel.retryListening()
        }

        binding.etUserMessage.doAfterTextChanged {
            updateSendButtonState()
        }

        binding.chipQuickBulk.setOnClickListener {
            prefillPrompt(getString(R.string.enquiry_quick_bulk_msg))
        }
        binding.chipQuickDelivery.setOnClickListener {
            prefillPrompt(getString(R.string.enquiry_quick_delivery_msg))
        }
        binding.chipQuickStock.setOnClickListener {
            prefillPrompt(getString(R.string.enquiry_quick_stock_msg))
        }
        binding.chipQuickOrder.setOnClickListener {
            prefillPrompt(getString(R.string.enquiry_quick_order_msg))
        }

        binding.btnSendMessage.setOnClickListener {
            val msg = binding.etUserMessage.text?.toString()?.trim().orEmpty()
            if (msg.isEmpty()) return@setOnClickListener

            viewModel.sendEnquiry(
                userId = userId,
                message = msg,
                onSuccess = {
                    if (isFinishing || isDestroyed) return@sendEnquiry
                    binding.etUserMessage.text?.clear()
                    applicationContext.playSound(R.raw.message)
                },
                onFailure = { errorMsg ->
                    if (isFinishing || isDestroyed) return@sendEnquiry
                    Snackbar.make(binding.rootEnquiry, errorMsg, Snackbar.LENGTH_LONG)
                        .setAnchorView(binding.inputDivider)
                        .show()
                }
            )
        }
    }

    private fun prefillOrderHelpIfPresent() {
        val orderId = intent.getStringExtra(EXTRA_ORDER_ID)?.trim().orEmpty()
        if (orderId.isEmpty()) return
        val shortId = orderId.takeLast(6).uppercase(Locale.ROOT)
        prefillPrompt(getString(R.string.enquiry_prefill_order_help, shortId))
    }

    private fun prefillPrompt(text: String) {
        binding.etUserMessage.setText(text)
        binding.etUserMessage.setSelection(text.length)
        binding.etUserMessage.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(binding.etUserMessage, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun setupObservers() {
        viewModel.enquiries.observe(this) { list ->
            hasReceivedInitialSnapshot = true
            val wasAtBottom = !binding.recyclerViewEnquiries.canScrollVertically(1)
            val previousCount = adapter.itemCount

            adapter.submitEnquiries(list, this) {
                if (isFinishing || isDestroyed) return@submitEnquiries
                refreshContentVisibility()
                if (list.isNotEmpty() && (previousCount == 0 || wasAtBottom || list.size > previousCount)) {
                    scrollToLatest(smooth = previousCount > 0)
                }
                updateScrollToBottomVisibility()
            }
        }

        viewModel.loading.observe(this) {
            refreshContentVisibility()
        }

        viewModel.error.observe(this) {
            refreshContentVisibility()
        }

        viewModel.sending.observe(this) { isSending ->
            binding.sendProgress.isVisible = isSending
            binding.btnSendMessage.icon = if (isSending) {
                null
            } else {
                ContextCompat.getDrawable(this, R.drawable.ic_send)
            }
            binding.etUserMessage.isEnabled = !isSending
            updateSendButtonState()
        }

        viewModel.message.observe(this) { msg ->
            msg?.let {
                // Error banner handles listener failures cleanly; keep toast only for unexpected notices
                if (viewModel.error.value == null) {
                    showToast(it)
                }
                viewModel.clearMessage()
            }
        }
    }

    private fun refreshContentVisibility() {
        val isLoading = viewModel.loading.value == true
        val hasError = viewModel.error.value != null
        val isEmpty = adapter.itemCount == 0

        binding.initialLoadingView.isVisible = isLoading && !hasReceivedInitialSnapshot && isEmpty
        binding.errorStateEnquiries.isVisible = !isLoading && hasError && isEmpty
        binding.emptyStateEnquiries.isVisible = !isLoading && !hasError && isEmpty
        binding.recyclerViewEnquiries.isVisible = !isEmpty
        if (isEmpty) {
            binding.btnScrollToBottom.isVisible = false
        }
    }

    private fun updateSendButtonState() {
        val isSending = viewModel.sending.value == true
        val hasText = !binding.etUserMessage.text?.toString()?.trim().isNullOrEmpty()
        binding.btnSendMessage.isEnabled = hasText && !isSending
        binding.btnSendMessage.alpha = when {
            isSending -> 1f
            hasText -> 1f
            else -> 0.45f
        }
    }

    private fun updateScrollToBottomVisibility() {
        val canScrollDown = binding.recyclerViewEnquiries.canScrollVertically(1)
        binding.btnScrollToBottom.isVisible = adapter.itemCount > 0 && canScrollDown
    }

    private fun scrollToLatest(smooth: Boolean) {
        val lastIndex = adapter.itemCount - 1
        if (lastIndex < 0) return
        if (smooth) {
            binding.recyclerViewEnquiries.smoothScrollToPosition(lastIndex)
        } else {
            binding.recyclerViewEnquiries.scrollToPosition(lastIndex)
        }
    }

    companion object {
        const val EXTRA_ORDER_ID = "extra_order_id"

        fun createOrderHelpIntent(context: Context, orderId: String): Intent {
            return Intent(context, UserEnquiryActivity::class.java).apply {
                putExtra(EXTRA_ORDER_ID, orderId)
            }
        }
    }
}
