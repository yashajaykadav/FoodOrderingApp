// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.message

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class NotificationService() {

    companion object {
        private const val TAG = "NotificationService"

        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        // Render backend endpoint for sending FCM notifications
        private const val BACKEND_URL = "https://notification-backend-wwor.onrender.com/send-notification"
    }

    /**
     * Call this function from ViewModel when status updates.
     * Sends the signed-in admin's Firebase ID token as a Bearer header.
     */
    suspend fun sendOrderStatusNotification(
        userId: String,
        orderId: String,
        status: String,
        reason: String? = null
    ) = withContext(Dispatchers.IO) {
        try {
            // 1. Obtain the signed-in admin's Firebase ID token for backend auth
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser == null) {
                Log.e(TAG, "Cannot send notification: no signed-in admin user")
                return@withContext
            }

            val idToken = currentUser.getIdToken(false).await().token
            if (idToken.isNullOrBlank()) {
                Log.e(TAG, "Cannot send notification: Firebase ID token is empty")
                return@withContext
            }

            // 2. Skip wake-up call if user has no registered FCM token
            val db = FirebaseFirestore.getInstance()
            val userSnap = db.collection("users").document(userId).get().await()
            val fcmToken = userSnap.getString("fcmToken")
            if (fcmToken.isNullOrEmpty()) {
                Log.d(TAG, "User $userId has no FCM token; skipping notification")
                return@withContext
            }

            // 3. Prepare JSON payload (fcmToken kept for backward compatibility during backend rollout)
            val json = JSONObject().apply {
                put("userId", userId)
                put("orderId", orderId)
                put("status", status)
                put("fcmToken", fcmToken)
                if (!reason.isNullOrBlank()) put("reason", reason.trim())
            }

            // 4. Send authenticated POST request to Render
            val request = Request.Builder()
                .url(BACKEND_URL)
                .header("Authorization", "Bearer $idToken")
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> Log.d(TAG, "Notification Sent Successfully")
                    response.code == 401 || response.code == 403 ->
                        Log.e(TAG, "Notification auth rejected (${response.code}): ${response.message}")
                    response.code == 410 ->
                        Log.w(TAG, "Recipient FCM token expired/invalid (410) for user $userId")
                    else ->
                        Log.e(TAG, "Failed: ${response.code} ${response.message}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error sending notification", e)
        }
    }
}