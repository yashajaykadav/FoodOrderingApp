/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 * ADCET CSE 2026
 */

package com.foodordering.krishnafoods.user.util

import android.app.Activity
import android.content.IntentSender
import android.util.Log
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.ContextCompat
import com.foodordering.krishnafoods.R
import com.google.android.material.snackbar.Snackbar
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions // IMPORT THIS
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

class AppUpdateHelper(
    private val activity: Activity,
    private val rootView: View
) {

    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity)

    fun checkForUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            val isUpdateAvailable = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
            val isUpdateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

            if (isUpdateAvailable && isUpdateAllowed) {
                showUpdateSnackbar(info, launcher)
            }
        }.addOnFailureListener {
            Log.e("AppUpdateHelper", "Failed to check: ${it.message}")
        }
    }

    private fun showUpdateSnackbar(
        info: com.google.android.play.core.appupdate.AppUpdateInfo,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        Snackbar.make(rootView, "New version available!", Snackbar.LENGTH_INDEFINITE)
            .setAction("UPDATE") {
                try {
                    // FIX: Use AppUpdateOptions instead of StartUpdateFlowOptions
                    val options = AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()

                    appUpdateManager.startUpdateFlowForResult(
                        info,
                        launcher,
                        options
                    )
                } catch (e: IntentSender.SendIntentException) {
                    Log.e("AppUpdateHelper", "Failed to start in-app update flow", e)
                }
            }
            .setActionTextColor(ContextCompat.getColor(activity, R.color.colorAccent))
            .show()
    }
}