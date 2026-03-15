package com.ezrecipe.app.model

import android.net.Uri

/**
 * Sealed class hierarchy for the recipe processing state machine.
 * Drives the UI and reflects each stage of the workflow.
 */
sealed class RecipeUiState {
    /** Initial state — nothing happening */
    object Idle : RecipeUiState()

    /** Processing in progress with a human-readable status message */
    data class Processing(val message: String) : RecipeUiState()

    /**
     * Recipe successfully extracted.
     * [serverUrl] is the localhost URL served by NanoHTTPD.
     * [readyToShare] is true when the server is up and ready to receive AnyList.
     */
    data class Success(
        val recipe: Recipe,
        val serverUrl: String,
        val readyToShare: Boolean = false
    ) : RecipeUiState()

    /** A recoverable or fatal error occurred */
    data class Error(
        val message: String,
        val isGeminiUnavailable: Boolean = false
    ) : RecipeUiState()
}

/**
 * State for the Photo input screen — tracks URIs of chosen photos.
 */
data class PhotoInputState(
    val photoUris: List<Uri> = emptyList(),
    val cameraUri: Uri? = null   // URI prepared for the camera capture intent
)

/**
 * Source of the recipe input, used for analytics/logging.
 */
enum class RecipeSource {
    CAMERA, GALLERY, URL_SHARED, URL_TYPED
}
