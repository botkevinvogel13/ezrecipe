package com.ezrecipe.app.ml

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Wraps ML Kit Text Recognition v2 for OCR on recipe photos.
 * Processes multiple images and concatenates results.
 */
class OcrHelper(private val context: Context) {

    // Use the Latin script recognizer (handles English recipes)
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * Run OCR on a list of image URIs and return all recognized text concatenated.
     * Each image's text is separated by a blank line.
     *
     * @param uris List of content URIs (from gallery or FileProvider camera)
     * @param onProgress Callback with (current, total) image counts
     */
    suspend fun recognizeTextFromUris(
        uris: List<Uri>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): OcrResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext OcrResult.Error("No images provided")

        val textParts = mutableListOf<String>()
        val errors = mutableListOf<String>()

        uris.forEachIndexed { index, uri ->
            onProgress(index + 1, uris.size)
            try {
                val image = InputImage.fromFilePath(context, uri)
                val result = recognizer.process(image).await()
                val text = result.text.trim()
                if (text.isNotBlank()) {
                    textParts.add(text)
                } else {
                    errors.add("Image ${index + 1}: no text found")
                }
            } catch (e: Exception) {
                errors.add("Image ${index + 1}: ${e.message ?: "OCR failed"}")
            }
        }

        if (textParts.isEmpty()) {
            OcrResult.Error(
                if (errors.isNotEmpty()) errors.joinToString("\n") else "No readable text found in images"
            )
        } else {
            val combined = textParts.joinToString("\n\n--- Page ${if (textParts.size > 1) "%d" else ""} ---\n\n".format(0))
                .let { if (textParts.size == 1) textParts[0] else buildPaginatedText(textParts) }
            OcrResult.Success(combined, errors)
        }
    }

    private fun buildPaginatedText(parts: List<String>): String =
        parts.mapIndexed { i, text -> "=== Photo ${i + 1} ===\n$text" }.joinToString("\n\n")

    fun close() {
        recognizer.close()
    }

    sealed class OcrResult {
        data class Success(
            val text: String,
            val warnings: List<String> = emptyList()
        ) : OcrResult()
        data class Error(val message: String) : OcrResult()
    }
}
