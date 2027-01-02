package com.foodordering.krishnafoods.core.util

import android.app.Application

class KrishnaFoodsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemePreference.applySavedMode(this)
    }
}
