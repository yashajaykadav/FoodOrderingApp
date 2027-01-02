package com.foodordering.krishnafoods.core.util

// Author: Yash Kadav
// Email: yashkadav52@gmail.com

import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge // Requires androidx.activity:activity:1.8.0+
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.core.content.ContextCompat
import com.foodordering.krishnafoods.R
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

// Module: UI Helper to handle Edge-to-Edge logic (Android 15 ready)
fun ComponentActivity.applyEdgeToEdge(rootView: View, toolbar: View? = null) {
    // 1. Enable Edge-to-Edge (Handles Status/Nav bar transparency automatically)
    this.enableEdgeToEdge()
    this.window.statusBarColor = ContextCompat.getColor(this, R.color.brand_primary)
    WindowInsetsControllerCompat(this.window, this.window.decorView)
        .isAppearanceLightStatusBars = false

    // 2. Apply Padding to prevent content overlap
    ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

        // If a toolbar is provided, apply top padding to it. Otherwise, apply to root.
        if (toolbar != null) {
            toolbar.updatePadding(top = systemBars.top)
            view.updatePadding(bottom = systemBars.bottom)
        } else {
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
        }

        insets
    }
}

// Module: Firestore server-side aggregation count (1 read per 1,000 index entries; CollectionReference extends Query)
suspend fun Query.getCountOrDash(): String {
    return try {
        this.count().get(AggregateSource.SERVER).await().count.toString()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        "-"
    }
}