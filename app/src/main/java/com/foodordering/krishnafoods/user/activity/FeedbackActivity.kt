package com.foodordering.krishnafoods.user.activity

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.widget.doAfterTextChanged
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.util.applyEdgeToEdge
import com.foodordering.krishnafoods.databinding.ActivityFeedbackBinding
import com.foodordering.krishnafoods.user.util.showToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class FeedbackActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFeedbackBinding
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFeedbackBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWindow()
        setupListeners()
        binding.feedbackInputLayout.isErrorEnabled = true
    }

    private fun setupWindow() {
        supportActionBar?.hide()
        applyEdgeToEdge(binding.root, binding.toolbar)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
    }

    private fun setupListeners() {
        binding.apply {
            toolbar.setNavigationOnClickListener { finish() }
            btnSubmitFeedback.setOnClickListener { validateAndSubmit() }
            btnSkipFeedback.setOnClickListener { showSkipDialog() }
            // Clear the error as soon as the user starts fixing the input
            feedbackInput.doAfterTextChanged { feedbackInputLayout.error = null }
        }
    }

    private fun validateAndSubmit() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            showToast(getString(R.string.login_to_submit_feedback))
            return
        }

        val rating = binding.ratingBar.rating
        val feedbackText = binding.feedbackInput.text.toString().trim()

        binding.feedbackInputLayout.error = null

        if (rating == 0f) {
            showToast(getString(R.string.please_provide_rating))
            binding.ratingBar.requestFocus()
            return
        }
        if (feedbackText.isEmpty()) {
            binding.feedbackInputLayout.error = getString(R.string.feedback_empty_error)
            showToast(getString(R.string.please_provide_feedback))
            return
        }

        val feedbackData = hashMapOf<String, Any>(
            "userId" to userId,
            "rating" to rating.toInt().coerceIn(1, 5),
            "feedback" to feedbackText,
            "timestamp" to System.currentTimeMillis(),
            "device" to android.os.Build.MODEL
        )

        sendToFirestore(feedbackData)
    }

    // FIX: Changed parameter from 'HashMap' to 'Map' to be more flexible
    private fun sendToFirestore(data: Map<String, Any>) {
        setLoadingState(true)

        firestore.collection("feedback")
            .add(data)
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    setLoadingState(false)
                    showToast(getString(R.string.feedback_submitted))
                    finish()
                }
            }
            .addOnFailureListener { e ->
                if (!isDestroyed && !isFinishing) {
                    setLoadingState(false)
                    showToast(getString(R.string.feedback_failed, e.localizedMessage.orEmpty()))
                }
            }
    }

    private fun setLoadingState(isLoading: Boolean) {
        binding.apply {
            progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            btnSubmitFeedback.isEnabled = !isLoading
            btnSkipFeedback.isEnabled = !isLoading
            feedbackInput.isEnabled = !isLoading
            ratingBar.isEnabled = !isLoading
            btnSubmitFeedback.text = if (isLoading) getString(R.string.submitting) else getString(R.string.submit)
        }
    }

    private fun showSkipDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.skip_feedback_title)
            .setMessage(R.string.skip_feedback_message)
            .setPositiveButton(R.string.yes) { _, _ -> finish() }
            .setNegativeButton(android.R.string.no, null)
            .show()
    }
}
