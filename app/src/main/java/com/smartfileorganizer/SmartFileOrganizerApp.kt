package com.smartfileorganizer

import android.app.Application

/**
 * Main Application class for Smart File Organizer.
 * Serves as the application-level entry point.
 * Avoids premature initialization of heavy components.
 */
class SmartFileOrganizerApp : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
