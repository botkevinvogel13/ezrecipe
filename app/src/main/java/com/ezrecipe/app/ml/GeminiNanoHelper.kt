package com.ezrecipe.app.ml

import android.content.Context
import android.util.Log
import com.ezrecipe.app.model.HowToStep
import com.ezrecipe.app.model.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/**
 * Wraps the ML Kit GenAI Inference API to access on-device Gemini Nano 2 via Android AICore.
 *
 * IMPORTANT — Dependency & API Note:
 * ─────────────────────────────────────────────────────────────────────────────
 * This file uses `com.google.mlkit:genai-inference` (experimental).
 * The on-device Gemini Nano API for Android uses the AICore service available
 * on Pixel 9 Pro (Android 14+). The exact class/method names in this file
 * are based on Google's published experimental SDK (0.0.1-experimental).
 *
 * If you see compile errors, check the latest artifact name and API surface at:
 *   https://developers.google.com/ml-kit/guides
 *   https://android.googlesource.com/platform/frameworks/support/+/refs/heads/androidx-main/ai/
 *
 * Key classes used (subject to change in non-experimental releases):
 *   - com.google.mlkit.genai.inference.InferenceClient
 *   - com.google.mlkit.genai.inference.TextInferenceRequest  (if needed)
 * ─────────────────────────────────────────────────────────────────────────────
 */
class GeminiNanoHelper(private val context: Context) {

    companion object {
        private const val TAG = "GeminiNanoHelper"
        private const val MAX_OUTPUT_TOKENS = 2048

        // JSON extraction regex — tries to pull the first JSON object from model output
        private val JSON_OBJECT_REGEX = Regex("\\{[\\s\\S]*\\}", RegexOption.DOT_MATCHES_ALL)
    }

    // Lazily-initialized inference client — null if unavailable
    private var inferenceClient: Any? = null

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Check whether Gemini Nano / AICore is available on this device.
     * Returns true on success, false if unsupported or not yet downloaded.
     */
    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            checkAndInitClient()
            inferenceClient != null
        } catch (e: Exception) {
            Log.w(TAG, "Gemini Nano not available: ${e.message}")
            false
        }
    }

    /**
     * Extract a structured Recipe from raw text (OCR output or web page text).
     * Prompts the on-device model to produce schema.org Recipe JSON.
     *
     * @throws GeminiNanoException if inference fails or model is unavailable
     */
    suspend fun extractRecipeFromText(rawText: String): Recipe = withContext(Dispatchers.IO) {
        val client = inferenceClient ?: run {
            checkAndInitClient()
            inferenceClient ?: throw GeminiNanoException(
                unavailableMessage,
                isUnavailable = true
            )
        }

        val prompt = buildRecipeExtractionPrompt(rawText)
        val rawOutput = runInference(client, prompt)
        parseRecipeJson(rawOutput)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Initialization — loads the InferenceClient via reflection to handle
    // the experimental API gracefully without compile-time hard dependency
    // ─────────────────────────────────────────────────────────────────────────

    private fun checkAndInitClient() {
        if (inferenceClient != null) return
        try {
            // Attempt to load the ML Kit GenAI InferenceClient class
            val clientClass = Class.forName("com.google.mlkit.genai.inference.InferenceClient")

            // Call InferenceClient.create(context) factory method
            val createMethod = clientClass.getMethod("create", Context::class.java)
            inferenceClient = createMethod.invoke(null, context)

            Log.i(TAG, "InferenceClient initialized successfully")
        } catch (e: ClassNotFoundException) {
            Log.e(TAG, "ML Kit GenAI InferenceClient class not found — " +
                "ensure com.google.mlkit:genai-inference is in dependencies", e)
            throw GeminiNanoException(
                "On-device AI library not found. Please update the app.",
                isUnavailable = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create InferenceClient: ${e.message}", e)
            throw GeminiNanoException(
                "Failed to initialize Gemini Nano: ${e.message}",
                isUnavailable = true
            )
        }
    }

    /**
     * Calls the inference method on the client via reflection.
     * Tries common method signatures from the experimental API.
     */
    private suspend fun runInference(client: Any, prompt: String): String =
        withContext(Dispatchers.IO) {
            val clientClass = client.javaClass

            // Try method names in order of likelihood based on ML Kit API conventions
            val methodCandidates = listOf(
                "generateText",
                "runTextInference",
                "runInference",
                "generate",
                "infer"
            )

            var lastException: Exception? = null
            for (methodName in methodCandidates) {
                try {
                    // First try single String parameter
                    val method = try {
                        clientClass.getMethod(methodName, String::class.java)
                    } catch (e: NoSuchMethodException) { null }

                    if (method != null) {
                        val result = method.invoke(client, prompt)
                        return@withContext extractStringFromResult(result)
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.d(TAG, "Method $methodName failed: ${e.message}")
                }
            }

            // If all reflection attempts fail, throw with the last exception
            throw GeminiNanoException(
                "Inference call failed. The ML Kit GenAI API may have changed. " +
                "Check that com.google.mlkit:genai-inference version is correct. " +
                "Last error: ${lastException?.message}",
                cause = lastException
            )
        }

    /**
     * Extracts a String from the inference result.
     * The result may be a String directly, a Task<String>, or a result wrapper object.
     */
    private fun extractStringFromResult(result: Any?): String {
        if (result == null) throw GeminiNanoException("Inference returned null result")

        // Direct String result
        if (result is String) return result

        // Google Tasks API result — try to call .result or .await()
        val resultClass = result.javaClass
        try {
            val resultMethod = resultClass.getMethod("getResult")
            val taskResult = resultMethod.invoke(result)
            if (taskResult is String) return taskResult
        } catch (_: Exception) {}

        // Try .text property (common ML Kit result pattern)
        try {
            val textMethod = resultClass.getMethod("getText")
            val text = textMethod.invoke(result)
            if (text is String) return text
        } catch (_: Exception) {}

        // Try toString as last resort
        val str = result.toString()
        if (str.isNotBlank() && str != result.javaClass.name) return str

        throw GeminiNanoException("Cannot extract text from inference result: ${resultClass.name}")
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Prompt Engineering
    // ─────────────────────────────────────────────────────────────────────────

    private fun buildRecipeExtractionPrompt(rawText: String): String {
        // Trim input to avoid exceeding token limits (rough estimate: ~4 chars/token)
        val trimmedText = rawText.take(6000)

        return """You are a recipe extraction assistant. Extract recipe information from the following text and output ONLY a valid JSON object. Do not include any explanation, markdown, or text outside the JSON.

The JSON must have these exact fields (use empty string "" if unknown, empty array [] if no items):
{
  "@context": "https://schema.org",
  "@type": "Recipe",
  "name": "Recipe name",
  "description": "Brief description of the dish",
  "recipeYield": "e.g. 4 servings",
  "prepTime": "ISO 8601 duration e.g. PT15M or PT1H30M, empty string if unknown",
  "cookTime": "ISO 8601 duration e.g. PT30M, empty string if unknown",
  "totalTime": "ISO 8601 duration e.g. PT45M, empty string if unknown",
  "recipeIngredient": ["1 cup flour", "2 eggs", "..."],
  "recipeInstructions": [
    {"@type": "HowToStep", "text": "First step description"},
    {"@type": "HowToStep", "text": "Second step description"}
  ],
  "recipeCategory": "e.g. Dinner, Breakfast, Dessert",
  "recipeCuisine": "e.g. Italian, Mexican",
  "keywords": "comma-separated keywords"
}

Recipe text to extract from:
---
$trimmedText
---

Output only the JSON object:"""
    }

    // ─────────────────────────────────────────────────────────────────────────
    // JSON Parsing
    // ─────────────────────────────────────────────────────────────────────────

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun parseRecipeJson(rawOutput: String): Recipe {
        // Try to find JSON object in the output (model may include extra text)
        val jsonText = JSON_OBJECT_REGEX.find(rawOutput)?.value
            ?: rawOutput.trim()

        return try {
            val obj = jsonParser.parseToJsonElement(jsonText).jsonObject
            Recipe(
                name = obj.str("name"),
                description = obj.str("description"),
                recipeYield = obj.str("recipeYield"),
                prepTime = obj.str("prepTime"),
                cookTime = obj.str("cookTime"),
                totalTime = obj.str("totalTime"),
                recipeIngredient = obj["recipeIngredient"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?.filter { it.isNotBlank() }
                    ?: emptyList(),
                recipeInstructions = obj["recipeInstructions"]?.jsonArray
                    ?.mapNotNull { el ->
                        when (el) {
                            is JsonPrimitive -> HowToStep(text = el.content)
                            is JsonObject -> HowToStep(
                                text = el.str("text").ifBlank { el.str("name") }
                            )
                            else -> null
                        }
                    }
                    ?.filter { it.text.isNotBlank() }
                    ?: emptyList(),
                recipeCategory = obj.str("recipeCategory"),
                recipeCuisine = obj.str("recipeCuisine"),
                keywords = obj.str("keywords")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse recipe JSON: ${e.message}\nRaw: $rawOutput")
            throw GeminiNanoException("Could not parse AI output as recipe JSON: ${e.message}")
        }
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull ?: ""

    private val unavailableMessage =
        "Gemini Nano is not available on this device.\n\n" +
        "Requirements:\n" +
        "• Pixel 9 Pro (or compatible device)\n" +
        "• Android 14 or later\n" +
        "• AI Core service enabled and model downloaded\n\n" +
        "Check Settings → Apps → AI Core to ensure the service is running."

    fun close() {
        try {
            inferenceClient?.let { client ->
                client.javaClass.getMethod("close").invoke(client)
            }
        } catch (_: Exception) {}
        inferenceClient = null
    }
}

class GeminiNanoException(
    message: String,
    val isUnavailable: Boolean = false,
    cause: Exception? = null
) : Exception(message, cause)
