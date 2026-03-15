package com.ezrecipe.app.server

import android.util.Log
import com.ezrecipe.app.model.Recipe
import com.ezrecipe.app.util.HtmlGenerator
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Local HTTP server using NanoHTTPD.
 *
 * Serves recipe pages at: http://127.0.0.1:{port}/recipe/{id}
 *
 * AnyList (and other recipe apps) will scrape this URL and import the
 * structured recipe data from the embedded schema.org JSON-LD.
 *
 * Lifecycle:
 *   - Call [start] when the app comes to foreground
 *   - Call [stop] when the app goes to background / is closed
 */
class LocalRecipeServer {

    companion object {
        private const val TAG = "LocalRecipeServer"
        private const val FALLBACK_PORT = 8765
        private const val ROUTE_PREFIX = "/recipe/"
    }

    private var server: RecipeNanoServer? = null
    private val recipeStore = ConcurrentHashMap<String, Recipe>()

    val port: Int get() = server?.listeningPort ?: FALLBACK_PORT
    val isRunning: Boolean get() = server?.isAlive == true

    // ─────────────────────────────────────────────────────────────────────────
    // Server lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Start the server on a random available port.
     * If already running, this is a no-op.
     * @return true if started successfully
     */
    suspend fun start(): Boolean = withContext(Dispatchers.IO) {
        if (isRunning) return@withContext true
        return@withContext try {
            val availablePort = findAvailablePort()
            val newServer = RecipeNanoServer(availablePort, recipeStore)
            newServer.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            server = newServer
            Log.i(TAG, "Server started on port $availablePort")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to start server: ${e.message}", e)
            false
        }
    }

    /**
     * Stop the server and clear stored recipes.
     */
    fun stop() {
        server?.stop()
        server = null
        Log.i(TAG, "Server stopped")
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Recipe management
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Store a recipe and return the URL that serves it.
     * The URL is suitable for sharing with AnyList via the Android share sheet.
     */
    fun storeRecipe(recipe: Recipe): String {
        // Clear old recipes to keep memory usage low
        recipeStore.clear()
        val id = UUID.randomUUID().toString().replace("-", "").take(12)
        recipeStore[id] = recipe
        return "http://127.0.0.1:$port$ROUTE_PREFIX$id"
    }

    /**
     * Update a stored recipe in place (used after review screen edits).
     * Returns the same URL it was served at.
     */
    fun updateRecipe(url: String, recipe: Recipe) {
        val id = url.substringAfterLast("/")
        if (id.isNotBlank()) {
            recipeStore[id] = recipe
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // NanoHTTPD implementation
    // ─────────────────────────────────────────────────────────────────────────

    private inner class RecipeNanoServer(
        port: Int,
        private val store: ConcurrentHashMap<String, Recipe>
    ) : NanoHTTPD(port) {

        override fun serve(session: IHTTPSession): Response {
            val uri = session.uri ?: return notFound()

            return when {
                uri.startsWith(ROUTE_PREFIX) -> {
                    val id = uri.removePrefix(ROUTE_PREFIX).trimEnd('/')
                    val recipe = store[id]
                    if (recipe != null) {
                        serveRecipe(recipe)
                    } else {
                        notFound()
                    }
                }
                uri == "/" || uri == "/health" -> {
                    newFixedLengthResponse(
                        Response.Status.OK,
                        MIME_PLAINTEXT,
                        "EzRecipe server running. Recipes: ${store.size}"
                    )
                }
                else -> notFound()
            }
        }

        private fun serveRecipe(recipe: Recipe): Response {
            val html = HtmlGenerator.generateRecipePage(recipe)
            val response = newFixedLengthResponse(
                Response.Status.OK,
                "text/html; charset=utf-8",
                html
            )
            // CORS headers so AnyList's WebView can fetch the page
            response.addHeader("Access-Control-Allow-Origin", "*")
            response.addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
            return response
        }

        private fun notFound(): Response = newFixedLengthResponse(
            Response.Status.NOT_FOUND,
            MIME_PLAINTEXT,
            "Recipe not found"
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Port discovery
    // ─────────────────────────────────────────────────────────────────────────

    private fun findAvailablePort(): Int {
        // Let the OS give us an available port
        return try {
            ServerSocket(0).use { it.localPort }
        } catch (e: IOException) {
            FALLBACK_PORT
        }
    }
}
