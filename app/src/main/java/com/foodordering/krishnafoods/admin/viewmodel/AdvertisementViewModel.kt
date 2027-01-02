/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.admin.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foodordering.krishnafoods.admin.model.Advertisement
import com.foodordering.krishnafoods.admin.util.CloudinaryHelper
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdvertisementViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val TAG = "AdDebug"
    private var adsListener: ListenerRegistration? = null

    private val _ads = MutableStateFlow<List<Advertisement>>(emptyList())
    val ads = _ads.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _operationStatus = MutableStateFlow<Result<String>?>(null)
    val operationStatus = _operationStatus.asStateFlow()

    init {
        loadAdvertisements()
    }

    private fun loadAdvertisements() {
        Log.d(TAG, "1. Starting to load advertisements...")
        _isLoading.value = true

        adsListener?.remove()
        adsListener = db.collection("advertisements")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, error ->

                // --- ERROR HANDLING ---
                if (error != null) {
                    _isLoading.value = false
                    Log.e(TAG, "!!! FIREBASE ERROR !!!")
                    Log.e(TAG, "Code: ${error.code}")
                    Log.e(TAG, "Message: ${error.message}")
                    _operationStatus.value = Result.failure(error)
                    return@addSnapshotListener
                }

                // --- EMPTY STATE ---
                if (snapshots == null || snapshots.isEmpty) {
                    _isLoading.value = false
                    Log.d(TAG, "2. Success but LIST IS EMPTY. No ads found in 'advertisements' collection.")
                    _ads.value = emptyList()
                    return@addSnapshotListener
                }

                // --- SUCCESS ---
                Log.d(TAG, "2. Success! Found ${snapshots.size()} documents.")

                try {
                    val adList = snapshots.toObjects(Advertisement::class.java)
                    Log.d(TAG, "3. Mapped ${adList.size} items successfully.")
                    adList.forEach { Log.d(TAG, " - Ad: ${it.imageUrl}") }
                    _ads.value = adList
                } catch (e: Exception) {
                    Log.e(TAG, "3. MAPPING ERROR: ${e.message}", e)
                } finally {
                    _isLoading.value = false
                }
            }
    }

    fun saveAdvertisement(uri: Uri?, currentId: String?, currentUrl: String?) {
        if (uri == null && currentUrl == null) {
            _operationStatus.value = Result.failure(Exception("Please select an image"))
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val finalUrl = when {
                    uri != null -> CloudinaryHelper.uploadImage(uri, prefix = "ad")
                    currentUrl != null -> currentUrl
                    else -> throw IllegalStateException("Please select an image")
                }

                val adId = currentId ?: db.collection("advertisements").document().id
                val adData = Advertisement(
                    id = adId,
                    imageUrl = finalUrl,
                    isActive = true,
                    timestamp = System.currentTimeMillis()
                )

                db.collection("advertisements").document(adId).set(adData).await()
                _operationStatus.value = Result.success("Advertisement Saved")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Upload Failed: ${e.message}")
                _operationStatus.value = Result.failure(e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun setAdvertisementActive(adId: String, isCurrentlyActive: Boolean) {
        viewModelScope.launch {
            try {
                db.collection("advertisements").document(adId)
                    .update("isActive", !isCurrentlyActive)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _operationStatus.value = Result.failure(e)
            }
        }
    }

    fun deleteAdvertisement(adId: String) {
        viewModelScope.launch {
            try {
                db.collection("advertisements").document(adId).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Delete Failed: ${e.message}")
                _operationStatus.value = Result.failure(e)
            }
        }
    }

    fun resetStatus() { _operationStatus.value = null }

    override fun onCleared() {
        super.onCleared()
        adsListener?.remove()
    }
}