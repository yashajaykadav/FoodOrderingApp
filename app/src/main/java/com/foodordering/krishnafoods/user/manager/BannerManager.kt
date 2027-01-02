/*
 * Author: Yash Kadav
 * Email: yashkadav52@gmail.com
 * ADCET CSE 2026
 */

package com.foodordering.krishnafoods.user.manager

import android.util.TypedValue
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.viewpager2.widget.CompositePageTransformer
import androidx.viewpager2.widget.MarginPageTransformer
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class BannerManager(
    private val viewPager: ViewPager2,
    private val scope: LifecycleCoroutineScope
) {
    private var autoScrollJob: Job? = null
    private var pausedByUser = false

    fun setupTransformer() {
        val transformer = CompositePageTransformer()
        val marginPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 16f, viewPager.resources.displayMetrics
        ).toInt()

        transformer.addTransformer(MarginPageTransformer(marginPx))
        transformer.addTransformer { page, position ->
            // Coerce to 0..1 so off-screen pages never get negative alpha/scale
            val v = (1 - abs(position)).coerceIn(0f, 1f)
            page.scaleY = 0.85f + v * 0.13f
            page.scaleX = 0.9f + v * 0.10f
            page.alpha = 0.6f + v * 0.4f
        }
        viewPager.setPageTransformer(transformer)
        // ViewPager2 already handles page snapping itself — no SnapHelper needed
    }

    fun startAutoScroll(interval: Long = 3000L) {
        stopAutoScroll()
        pausedByUser = false
        autoScrollJob = scope.launch {
            while (isActive) {
                delay(interval)
                val adapter = viewPager.adapter ?: break
                if (adapter.itemCount > 1) {
                    val next = (viewPager.currentItem + 1) % adapter.itemCount
                    viewPager.setCurrentItem(next, true)
                }
            }
        }
    }

    fun stopAutoScroll() {
        autoScrollJob?.cancel()
        autoScrollJob = null
    }

    private var pageCallback: ViewPager2.OnPageChangeCallback? = null

    fun attachPageCallback() {
        pageCallback?.let { viewPager.unregisterOnPageChangeCallback(it) }
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrollStateChanged(state: Int) {
                when (state) {
                    ViewPager2.SCROLL_STATE_DRAGGING -> {
                        // User is swiping: pause auto-scroll
                        pausedByUser = true
                        stopAutoScroll()
                    }
                    ViewPager2.SCROLL_STATE_IDLE -> {
                        // Resume only after a user drag. Programmatic auto-advance
                        // must not cancel/restart the currently running job.
                        if (pausedByUser) startAutoScroll()
                    }
                }
            }
        }
        pageCallback = callback
        viewPager.registerOnPageChangeCallback(callback)
    }

    fun detachPageCallback() {
        stopAutoScroll()
        pageCallback?.let { viewPager.unregisterOnPageChangeCallback(it) }
        pageCallback = null
    }
}
