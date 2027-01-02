// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.activity

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.AdvertisementAdapter
import com.foodordering.krishnafoods.admin.model.Advertisement
import com.foodordering.krishnafoods.admin.util.CloudinaryHelper
import com.foodordering.krishnafoods.admin.util.loadUrl
import com.foodordering.krishnafoods.admin.viewmodel.AdvertisementViewModel
import com.foodordering.krishnafoods.core.util.applyEdgeToEdge
import com.foodordering.krishnafoods.databinding.ActivityManageAdvertismentBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ManageAdvertisementActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageAdvertismentBinding
    private val viewModel: AdvertisementViewModel by viewModels()
    private lateinit var adapter: AdvertisementAdapter

    // State
    private var selectedUri: Uri? = null
    private var currentAdId: String? = null
    private var currentUrl: String? = null

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            selectedUri = it
            binding.ivAdImage.setImageURI(it)
            binding.pickerEmptyState.visibility = View.GONE
            binding.btnRemoveImage.visibility = View.VISIBLE
            updateUploadButton()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageAdvertismentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Init Utils
        CloudinaryHelper.init(this)

        setupUI()
        setupRecycler()
        observeViewModel()
    }

    private fun setupUI() {
        applyEdgeToEdge(binding.root, binding.toolbar)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        binding.apply {
            toolbar.setNavigationOnClickListener { finish() }

            adPicker.setOnClickListener { imagePicker.launch("image/*") }

            btnRemoveImage.setOnClickListener {
                resetForm()
            }

            btnAddAd.setOnClickListener {
                viewModel.saveAdvertisement(selectedUri, currentAdId, currentUrl)
            }
        }
    }

    private fun setupRecycler() {
        adapter = AdvertisementAdapter { ad, action ->
            when (action) {
                "edit" -> fillFormForEdit(ad)
                "delete" -> confirmDelete(ad)
                "toggle" -> viewModel.setAdvertisementActive(ad.id, ad.isActive)
            }
        }
        binding.rvAdvertisements.apply {
            layoutManager = LinearLayoutManager(this@ManageAdvertisementActivity)
            adapter = this@ManageAdvertisementActivity.adapter
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Observe Ads List
                launch {
                    viewModel.ads.collectLatest { ads ->
                        adapter.submitList(ads)
                        binding.tvEmptyState.visibility = if (ads.isEmpty()) View.VISIBLE else View.GONE
                        val liveCount = ads.count { it.isActive }
                        binding.tvLiveCount.text = "$liveCount Live"
                    }
                }

                // Observe Loading State
                launch {
                    viewModel.isLoading.collectLatest { loading ->
                        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
                        binding.btnAddAd.isEnabled = !loading && (selectedUri != null || currentUrl != null)
                        binding.btnAddAd.text = if (loading) "Processing..." else
                            (if (currentAdId == null) "Upload Advertisement" else "Update Advertisement")
                    }
                }

                // Observe Success/Failure Messages
                launch {
                    viewModel.operationStatus.collectLatest { result ->
                        result?.let {
                            if (it.isSuccess) {
                                Toast.makeText(this@ManageAdvertisementActivity, it.getOrNull(), Toast.LENGTH_SHORT).show()
                                resetForm()
                            } else {
                                Toast.makeText(this@ManageAdvertisementActivity, "Error: ${it.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                            }
                            viewModel.resetStatus()
                        }
                    }
                }
            }
        }
    }

    private fun fillFormForEdit(ad: Advertisement) {
        currentAdId = ad.id
        currentUrl = ad.imageUrl
        selectedUri = null // Reset selected local file

        binding.ivAdImage.loadUrl(ad.imageUrl)
        binding.pickerEmptyState.visibility = View.GONE
        binding.btnRemoveImage.visibility = View.VISIBLE
        updateUploadButton()
        binding.scrollView.scrollTo(0, 0)
    }

    private fun updateUploadButton() {
        val canUpload = selectedUri != null || currentUrl != null
        binding.btnAddAd.isEnabled = canUpload
        binding.btnAddAd.text = if (currentAdId == null)
            "Upload Advertisement" else "Update Advertisement"
    }

    private fun confirmDelete(ad: Advertisement) {
        AlertDialog.Builder(this)
            .setTitle("Delete Ad")
            .setMessage("Are you sure?")
            .setPositiveButton("Delete") { _, _ -> viewModel.deleteAdvertisement(ad.id) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun resetForm() {
        currentAdId = null
        currentUrl = null
        selectedUri = null
        binding.ivAdImage.setImageDrawable(null)
        binding.ivAdImage.background = androidx.core.content.ContextCompat.getDrawable(this, R.drawable.dashed_border)
        binding.pickerEmptyState.visibility = View.VISIBLE
        binding.btnRemoveImage.visibility = View.GONE
        updateUploadButton()
    }
}