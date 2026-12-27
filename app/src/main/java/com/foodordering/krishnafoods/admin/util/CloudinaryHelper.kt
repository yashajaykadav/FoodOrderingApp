package com.foodordering.krishnafoods.admin.util

// Author: Yash Kadav
// Email: yashkadav52@gmail.com

import android.content.Context
import android.net.Uri
import android.util.Log
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.foodordering.krishnafoods.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object CloudinaryHelper {

    private const val TAG = "CloudinaryHelper"

    @Volatile
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        try {
            val config = mapOf(
                "cloud_name" to BuildConfig.CLOUDINARY_CLOUD_NAME.trim(),
                "api_key" to BuildConfig.CLOUDINARY_API_KEY.trim()
            )
            MediaManager.init(context.applicationContext, config)
            isInitialized = true
        } catch (e: IllegalStateException) {
            // MediaManager throws IllegalStateException if already initialized
            isInitialized = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Cloudinary MediaManager", e)
        }
    }

    suspend fun uploadImage(uri: Uri, prefix: String = "img"): String = suspendCancellableCoroutine { continuation ->
        val requestId = MediaManager.get().upload(uri)
            .option("public_id", "${prefix}_${System.currentTimeMillis()}")
            .unsigned(BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim())
            .callback(object : UploadCallback {
                override fun onStart(requestId: String) {}
                override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}

                override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                    if (!continuation.isActive) return
                    val url = resultData["secure_url"] as? String
                    if (url != null) {
                        continuation.resume(url)
                    } else {
                        continuation.resumeWithException(Exception("Upload successful but URL is null"))
                    }
                }

                override fun onError(requestId: String, error: ErrorInfo) {
                    if (!continuation.isActive) return
                    continuation.resumeWithException(Exception(error.description))
                }

                override fun onReschedule(requestId: String, error: ErrorInfo) {
                    if (!continuation.isActive) return
                    Log.w(TAG, "Upload rescheduled: ${error.description}")
                }
            })
            .dispatch()

        continuation.invokeOnCancellation {
            MediaManager.get().cancelRequest(requestId)
        }
    }
}