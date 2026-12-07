package com.smartfileorganizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.smartfileorganizer.core.navigation.AppNavHost
import com.smartfileorganizer.core.ui.theme.SmartFileOrganizerTheme

/**
 * Main Activity serving as the application root host.
 * Configures edge-to-edge window insets, theme, and navigation host.
 * Strictly free of file I/O, business logic, and storage access.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartFileOrganizerTheme {
                AppNavHost(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
