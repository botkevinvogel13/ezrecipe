package com.ezrecipe.app

import android.app.Application
import android.util.Log

/**
 * Application class for EzRecipe.
 * Handles app-level initialization.
 */
class EzRecipeApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Log.i("EzRecipe", "Application started")
    }
}
