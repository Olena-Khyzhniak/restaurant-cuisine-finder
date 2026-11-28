package com.example.myapplication.main

import android.app.Application
import androidx.preference.PreferenceManager
import com.example.myapplication.AppData
import org.osmdroid.config.Configuration

// Application subclass — created once when the app process starts.
// Initialises AppData and configures osmdroid User-Agent process-wide.
class MainApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Configure osmdroid User-Agent BEFORE loading configuration
        val config = Configuration.getInstance()
        config.userAgentValue = "com.example.myapplication/2.0 (Android; RestaurantFinder)"
        config.load(this, PreferenceManager.getDefaultSharedPreferences(this))

        // Load restaurants from disk (or create an empty store if first run)
        AppData.initialize(this)
    }
}
