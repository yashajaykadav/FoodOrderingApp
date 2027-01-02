package com.foodordering.krishnafoods.admin.fragments

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.FeedbackAdapter
import com.foodordering.krishnafoods.admin.model.Feedback
import com.foodordering.krishnafoods.admin.repository.FeedbackRepository
import com.foodordering.krishnafoods.core.util.EndlessScrollListener
import com.foodordering.krishnafoods.databinding.FragmentAdminFeedbackBinding // FIXED: Matches fragment_admin_feedback.xml
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.launch

class FeedbackFragment : Fragment(R.layout.fragment_admin_feedback) {

    // Standard Fragment ViewBinding Pattern (Prevents Memory Leaks)
    private var _binding: FragmentAdminFeedbackBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: FeedbackAdapter
    private lateinit var scrollListener: EndlessScrollListener

    private val repository = FeedbackRepository()
    private val feedbackList = mutableListOf<Feedback>()
    private var lastVisible: DocumentSnapshot? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAdminFeedbackBinding.bind(view)

        setupUI()
        setupRecyclerView()
        loadFeedbackData(isLoadMore = false)
    }

    private fun setupUI() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.feedToolbar.updatePadding(top = bars.top)
            view.updatePadding(bottom = bars.bottom)
            insets
        }

        binding.feedToolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun setupRecyclerView() {
        val layoutManager = LinearLayoutManager(requireContext())
        adapter = FeedbackAdapter(feedbackList)

        // Make sure your EndlessScrollListener class accepts this lambda
        scrollListener = EndlessScrollListener(layoutManager) {
            loadFeedbackData(isLoadMore = true)
        }

        binding.recyclerViewFeedback.apply {
            this.layoutManager = layoutManager
            this.adapter = adapter
            addOnScrollListener(scrollListener)
            setHasFixedSize(true)
        }
    }

    private fun loadFeedbackData(isLoadMore: Boolean) {
        if (!isLoadMore) {
            showLoading(true)
            lastVisible = null
            scrollListener.resetState()
        }

        // Use viewLifecycleOwner to stop updates if user leaves screen
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (isLoadMore) scrollListener.setLoading(true)

                // Ensure repository.getFeedback returns a Pair<List<Feedback>, DocumentSnapshot?>
                val (newItems, newLastDoc) = repository.getFeedback(if (isLoadMore) lastVisible else null)

                if (!isLoadMore) {
                    feedbackList.clear()
                }

                if (newItems.isNotEmpty()) {
                    val start = feedbackList.size
                    feedbackList.addAll(newItems)
                    lastVisible = newLastDoc

                    if (isLoadMore) {
                        adapter.notifyItemRangeInserted(start, newItems.size)
                    } else {
                        adapter.notifyDataSetChanged()
                    }
                } else {
                    scrollListener.setLastPage(true)
                }

                if (newItems.size < 10) {
                    scrollListener.setLastPage(true)
                }

                showEmptyState(feedbackList.isEmpty())

            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                scrollListener.setLoading(false)
                showLoading(false)
            }
        }
    }

    private fun showLoading(isLoading: Boolean) {
        // If loading MORE (pagination), do NOT hide the Recycler View
        if (isLoading && adapter.itemCount > 0) {
            return
        }

        binding.apply {
            if (isLoading) {
                lottieLoadingFeedback.visibility = View.VISIBLE
                recyclerViewFeedback.visibility = View.GONE
            } else {
                lottieLoadingFeedback.visibility = View.GONE
                recyclerViewFeedback.visibility = View.VISIBLE
            }
        }
    }

    private fun showEmptyState(isEmpty: Boolean) {
        binding.apply {
            if (isEmpty) {
                tvEmptyFeedback.visibility = View.VISIBLE
                ivEmptyFeedback.visibility = View.VISIBLE
                recyclerViewFeedback.visibility = View.GONE
            } else {
                tvEmptyFeedback.visibility = View.GONE
                ivEmptyFeedback.visibility = View.GONE
                recyclerViewFeedback.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // Important cleanup
    }
}