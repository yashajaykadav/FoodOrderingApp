/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.core.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.foodordering.krishnafoods.core.model.Enquiry
import com.foodordering.krishnafoods.core.repository.EnquiryRepository
import com.google.firebase.firestore.ListenerRegistration

class EnquiryCoreViewModel : ViewModel() {

    private val _enquiries = MutableLiveData<List<Enquiry>>()
    val enquiries: LiveData<List<Enquiry>> = _enquiries

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _sending = MutableLiveData(false)
    val sending: LiveData<Boolean> = _sending

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val userCache = mutableMapOf<String, String>()
    private var listener: ListenerRegistration? = null
    private var lastUserId: String? = null

    /**
     * UNIFIED LISTENER
     * - Pass `userId` for USER MODE (Only sees own chat)
     * - Pass `null` for ADMIN MODE (Sees everyone's chats)
     */
    fun startListening(userId: String? = null) {
        listener?.remove()
        lastUserId = userId

        _loading.value = true
        _error.value = null

        val query = if (userId == null) {
            EnquiryRepository.getAdminEnquiriesQuery()
        } else {
            EnquiryRepository.getUserEnquiriesQuery(userId)
        }

        listener = query.addSnapshotListener { snapshots, e ->
            _loading.value = false

            if (e != null) {
                android.util.Log.e("EnquiryError", "------------------------------------------------")
                android.util.Log.e("EnquiryError", "FIREBASE ERROR: ${e.localizedMessage}")
                android.util.Log.e("EnquiryError", "If this is a link, CLICK IT ---> ${e.message}")
                android.util.Log.e("EnquiryError", "------------------------------------------------")

                val errText = e.localizedMessage ?: "Unknown error"
                _error.value = errText
                _message.value = "Error: $errText"
                return@addSnapshotListener
            }

            if (snapshots == null) return@addSnapshotListener
            _error.value = null

            val list = snapshots.documents.mapNotNull { doc ->
                val parentUserId = doc.reference.parent.parent?.id ?: userId ?: return@mapNotNull null
                doc.toObject(Enquiry::class.java)?.copy(
                    id = doc.id,
                    userId = parentUserId
                )
            }

            val sortedList = list.sortedBy { it.timestamp }
            _enquiries.value = sortedList

            if (userId == null) {
                resolveUserNames(sortedList)
            }
        }
    }

    fun retryListening() {
        startListening(lastUserId)
    }

    /**
     * USER: Send a Message
     */
    fun sendEnquiry(
        userId: String,
        message: String,
        onSuccess: (() -> Unit)? = null,
        onFailure: ((String) -> Unit)? = null
    ) {
        if (message.isBlank()) return
        if (_sending.value == true) return

        _sending.value = true
        EnquiryRepository.sendEnquiry(
            userId,
            message,
            onSuccess = {
                _sending.value = false
                onSuccess?.invoke()
            },
            onFailure = { e ->
                _sending.value = false
                val errText = e.localizedMessage ?: "Unable to send message"
                if (onFailure != null) {
                    onFailure.invoke(errText)
                } else {
                    _message.value = "Failed to send: $errText"
                }
            }
        )
    }

    /**
     * ADMIN: Reply to a Message
     */
    fun sendReply(enquiry: Enquiry, reply: String) {
        if (reply.isBlank()) return

        EnquiryRepository.sendReply(enquiry.userId, enquiry.id, reply) { success ->
            if (success) _message.value = "Reply sent"
            else _message.value = "Failed to send reply"
        }
    }

    /**
     * ADMIN HELPER: Fetches User Names lazily
     */
    private fun resolveUserNames(list: List<Enquiry>) {
        val uniqueUserIds = list.map { it.userId }.distinct()

        uniqueUserIds.forEach { userId ->
            val cachedName = userCache[userId]
            if (cachedName != null) {
                // Apply cached name immediately
                updateLocalList(userId, cachedName)
            } else {
                // Fetch from network
                EnquiryRepository.getUserName(userId) { name ->
                    userCache[userId] = name
                    updateLocalList(userId, name)
                }
            }
        }
    }

    private fun updateLocalList(userId: String, name: String) {
        val currentList = _enquiries.value ?: return

        // Optimize: Check if any update is actually needed
        val needsUpdate = currentList.any { it.userId == userId && it.userName != name }

        if (needsUpdate) {
            val updatedList = currentList.map {
                if (it.userId == userId) it.copy(userName = name) else it
            }
            _enquiries.value = updatedList
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }
}