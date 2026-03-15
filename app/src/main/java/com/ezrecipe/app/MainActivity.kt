package com.ezrecipe.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.ezrecipe.app.ui.EzRecipeNavHost
import com.ezrecipe.app.ui.theme.EzRecipeTheme
import com.ezrecipe.app.viewmodel.RecipeViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: RecipeViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(this)[RecipeViewModel::class.java]

        // Extract any URL shared into the app from an external source
        val sharedUrl = extractSharedUrl(intent)

        // Start the local recipe server
        viewModel.startServer()

        setContent {
            EzRecipeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    EzRecipeNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        sharedUrl = sharedUrl
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Handle new share intents when app is already running
        val sharedUrl = extractSharedUrl(intent)
        if (!sharedUrl.isNullOrBlank()) {
            // Process the URL through the ViewModel
            lifecycleScope.launch {
                viewModel.processUrl(sharedUrl)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Stop the local server when app goes to background to free port
        viewModel.stopServer()
    }

    override fun onStart() {
        super.onStart()
        // Re-start the server when app comes back to foreground
        viewModel.startServer()
    }

    /**
     * Extract a URL from various intent types:
     * - ACTION_SEND with text/plain (shared from Chrome, Safari, etc.)
     * - ACTION_VIEW with http/https scheme (tapped a link that opened the app)
     */
    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent == null) return null

        return when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.trim()
                        ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                } else null
            }
            Intent.ACTION_VIEW -> {
                intent.data?.toString()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?.takeIf { !it.startsWith("http://127.0.0.1") } // Don't process our own URLs
            }
            else -> null
        }
    }
}
