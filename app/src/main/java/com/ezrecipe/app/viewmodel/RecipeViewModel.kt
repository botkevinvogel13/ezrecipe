package com.ezrecipe.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ezrecipe.app.ml.GeminiNanoException
import com.ezrecipe.app.ml.GeminiNanoHelper
import com.ezrecipe.app.ml.OcrHelper
import com.ezrecipe.app.model.MutableRecipe
import com.ezrecipe.app.model.Recipe
import com.ezrecipe.app.model.RecipeSource
import com.ezrecipe.app.model.RecipeUiState
import com.ezrecipe.app.server.LocalRecipeServer
import com.ezrecipe.app.util.HtmlParser
import com.ezrecipe.app.util.SchemaOrgExtractor
import com.ezrecipe.app.util.UrlFetchException
import com.ezrecipe.app.util.UrlFetcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ezrecipe_settings")

class RecipeViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "RecipeViewModel"
        private val KEY_REVIEW_BEFORE_SEND = booleanPreferencesKey("review_before_send")
    }

    private val context: Context get() = getApplication()

    // ─────────────────────────────────────────────────────────────────────────
    // Dependencies
    // ─────────────────────────────────────────────────────────────────────────

    private val ocrHelper = OcrHelper(context)
    val geminiHelper = GeminiNanoHelper(context)
    val recipeServer = LocalRecipeServer()

    // ─────────────────────────────────────────────────────────────────────────
    // State flows
    // ─────────────────────────────────────────────────────────────────────────

    private val _uiState = MutableStateFlow<RecipeUiState>(RecipeUiState.Idle)
    val uiState: StateFlow<RecipeUiState> = _uiState.asStateFlow()

    /** Settings: whether to show the review screen before sharing */
    val reviewBeforeSend: StateFlow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[KEY_REVIEW_BEFORE_SEND] ?: false }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // Holds the current server URL for sharing
    private var currentServerUrl: String = ""

    // ─────────────────────────────────────────────────────────────────────────
    // Server lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    fun startServer() {
        viewModelScope.launch {
            val started = recipeServer.start()
            if (!started) {
                Log.e(TAG, "Failed to start local recipe server")
            }
        }
    }

    fun stopServer() {
        recipeServer.stop()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Photo processing flow
    // ─────────────────────────────────────────────────────────────────────────

    fun processPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) {
            _uiState.update { RecipeUiState.Error("No photos selected") }
            return
        }
        viewModelScope.launch {
            try {
                // Step 1: OCR all photos
                _uiState.update { RecipeUiState.Processing("Reading text from ${uris.size} photo(s)…") }
                val ocrResult = ocrHelper.recognizeTextFromUris(uris) { current, total ->
                    _uiState.update { RecipeUiState.Processing("Reading photo $current of $total…") }
                }

                when (ocrResult) {
                    is OcrHelper.OcrResult.Error -> {
                        _uiState.update { RecipeUiState.Error(ocrResult.message) }
                        return@launch
                    }
                    is OcrHelper.OcrResult.Success -> {
                        // Step 2: AI structuring
                        structureWithGemini(ocrResult.text, RecipeSource.CAMERA)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "processPhotos failed", e)
                _uiState.update { RecipeUiState.Error("Photo processing failed: ${e.message}") }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // URL processing flow
    // ─────────────────────────────────────────────────────────────────────────

    fun processUrl(url: String) {
        if (!UrlFetcher.isValidUrl(url)) {
            _uiState.update { RecipeUiState.Error("Please enter a valid URL starting with http:// or https://") }
            return
        }

        viewModelScope.launch {
            try {
                // Step 1: Fetch the page
                _uiState.update { RecipeUiState.Processing("Fetching recipe page…") }
                val fetchResult = try {
                    UrlFetcher.fetchHtml(url)
                } catch (e: UrlFetchException) {
                    _uiState.update { RecipeUiState.Error("Could not load page: ${e.message}") }
                    return@launch
                }

                // Step 2: Try fast path — extract existing schema.org JSON-LD
                _uiState.update { RecipeUiState.Processing("Looking for structured recipe data…") }
                val directRecipe = SchemaOrgExtractor.extractFromHtml(fetchResult.html)

                if (directRecipe != null && directRecipe.isValid()) {
                    Log.i(TAG, "Schema.org recipe found directly — skipping AI")
                    publishRecipe(directRecipe)
                } else {
                    // Step 3: AI fallback — extract from raw HTML text
                    Log.i(TAG, "No schema.org found — falling back to Gemini Nano")
                    val pageText = HtmlParser.extractReadableText(fetchResult.html)
                    val titleHint = HtmlParser.extractTitle(fetchResult.html)
                    val combined = if (titleHint.isNotBlank()) "Page title: $titleHint\n\n$pageText" else pageText
                    structureWithGemini(combined, RecipeSource.URL_TYPED)
                }
            } catch (e: Exception) {
                Log.e(TAG, "processUrl failed", e)
                _uiState.update { RecipeUiState.Error("URL processing failed: ${e.message}") }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Shared AI structuring step
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun structureWithGemini(text: String, source: RecipeSource) {
        _uiState.update { RecipeUiState.Processing("Structuring recipe with Gemini Nano…") }
        try {
            val recipe = geminiHelper.extractRecipeFromText(text)
            publishRecipe(recipe)
        } catch (e: GeminiNanoException) {
            _uiState.update {
                RecipeUiState.Error(
                    message = e.message ?: "AI processing failed",
                    isGeminiUnavailable = e.isUnavailable
                )
            }
        } catch (e: Exception) {
            _uiState.update { RecipeUiState.Error("AI structuring failed: ${e.message}") }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Recipe publishing
    // ─────────────────────────────────────────────────────────────────────────

    private suspend fun publishRecipe(recipe: Recipe) {
        // Ensure server is running
        if (!recipeServer.isRunning) {
            recipeServer.start()
        }
        val url = recipeServer.storeRecipe(recipe)
        currentServerUrl = url
        _uiState.update {
            RecipeUiState.Success(
                recipe = recipe,
                serverUrl = url,
                readyToShare = true
            )
        }
    }

    /**
     * Update the recipe (called from review screen) and refresh the server.
     */
    fun updateRecipe(mutableRecipe: MutableRecipe) {
        val recipe = mutableRecipe.toRecipe()
        recipeServer.updateRecipe(currentServerUrl, recipe)
        _uiState.update { current ->
            if (current is RecipeUiState.Success) {
                current.copy(recipe = recipe)
            } else {
                RecipeUiState.Success(recipe = recipe, serverUrl = currentServerUrl, readyToShare = true)
            }
        }
    }

    /**
     * Returns the current localhost URL for sharing.
     */
    fun getCurrentShareUrl(): String = currentServerUrl

    // ─────────────────────────────────────────────────────────────────────────
    // Settings
    // ─────────────────────────────────────────────────────────────────────────

    fun setReviewBeforeSend(value: Boolean) {
        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                prefs[KEY_REVIEW_BEFORE_SEND] = value
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Misc
    // ─────────────────────────────────────────────────────────────────────────

    fun resetState() {
        _uiState.update { RecipeUiState.Idle }
    }

    override fun onCleared() {
        super.onCleared()
        ocrHelper.close()
        geminiHelper.close()
        recipeServer.stop()
    }
}
