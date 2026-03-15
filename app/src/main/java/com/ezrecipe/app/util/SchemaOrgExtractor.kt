package com.ezrecipe.app.util

import com.ezrecipe.app.model.HowToStep
import com.ezrecipe.app.model.Recipe
import kotlinx.serialization.json.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Extracts schema.org Recipe JSON-LD from HTML pages.
 * This is the "fast path" — if a recipe page already has structured data,
 * we can import it directly without running Gemini Nano.
 */
object SchemaOrgExtractor {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Parse a full HTML page and try to find a schema.org Recipe.
     * Returns null if no valid recipe is found.
     */
    fun extractFromHtml(html: String): Recipe? {
        return try {
            val doc: Document = Jsoup.parse(html)
            // Look for all <script type="application/ld+json"> blocks
            val scripts = doc.select("script[type=application/ld+json]")
            for (script in scripts) {
                val jsonText = script.data().trim()
                val recipe = parseJsonLdBlock(jsonText)
                if (recipe != null) return recipe
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Attempt to parse a raw JSON-LD text block.
     * Handles single objects, arrays, and @graph containers.
     */
    private fun parseJsonLdBlock(jsonText: String): Recipe? {
        return try {
            val element = json.parseToJsonElement(jsonText)
            when {
                element is JsonObject -> parseJsonLdObject(element)
                element is JsonArray -> element.filterIsInstance<JsonObject>()
                    .firstNotNullOfOrNull { parseJsonLdObject(it) }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Parse a single JSON-LD object. Handles @graph wrapper and direct Recipe types.
     */
    private fun parseJsonLdObject(obj: JsonObject): Recipe? {
        val type = obj["@type"]?.let { typeEl ->
            when (typeEl) {
                is JsonPrimitive -> typeEl.content
                is JsonArray -> typeEl.filterIsInstance<JsonPrimitive>()
                    .map { it.content }.firstOrNull()
                else -> null
            }
        }

        return when {
            type == "Recipe" -> extractRecipeFields(obj)
            // Handle @graph containers
            obj.containsKey("@graph") -> {
                val graph = obj["@graph"] as? JsonArray
                graph?.filterIsInstance<JsonObject>()
                    ?.firstNotNullOfOrNull { parseJsonLdObject(it) }
            }
            else -> null
        }
    }

    /**
     * Extract all Recipe fields from a schema.org Recipe JSON-LD object.
     */
    private fun extractRecipeFields(obj: JsonObject): Recipe? {
        val name = obj.getString("name") ?: return null
        if (name.isBlank()) return null

        val recipeIngredient = obj["recipeIngredient"]?.toStringList() ?: emptyList()
        val recipeInstructions = extractInstructions(obj["recipeInstructions"])

        return Recipe(
            name = name,
            description = obj.getString("description") ?: "",
            recipeYield = obj["recipeYield"]?.let {
                when (it) {
                    is JsonPrimitive -> it.content
                    is JsonArray -> it.firstOrNull()?.jsonPrimitive?.content ?: ""
                    else -> ""
                }
            } ?: "",
            prepTime = obj.getString("prepTime") ?: "",
            cookTime = obj.getString("cookTime") ?: "",
            totalTime = obj.getString("totalTime") ?: "",
            recipeIngredient = recipeIngredient,
            recipeInstructions = recipeInstructions,
            recipeCategory = obj["recipeCategory"]?.let {
                when (it) {
                    is JsonPrimitive -> it.content
                    is JsonArray -> it.filterIsInstance<JsonPrimitive>().joinToString(", ") { p -> p.content }
                    else -> ""
                }
            } ?: "",
            recipeCuisine = obj["recipeCuisine"]?.let {
                when (it) {
                    is JsonPrimitive -> it.content
                    is JsonArray -> it.filterIsInstance<JsonPrimitive>().joinToString(", ") { p -> p.content }
                    else -> ""
                }
            } ?: "",
            keywords = obj["keywords"]?.let {
                when (it) {
                    is JsonPrimitive -> it.content
                    is JsonArray -> it.filterIsInstance<JsonPrimitive>().joinToString(", ") { p -> p.content }
                    else -> ""
                }
            } ?: ""
        )
    }

    /**
     * Handle the many forms recipeInstructions can take:
     * - Array of strings
     * - Array of HowToStep objects
     * - Array of HowToSection objects containing HowToStep arrays
     * - A single string
     */
    private fun extractInstructions(element: JsonElement?): List<HowToStep> {
        if (element == null) return emptyList()
        return when (element) {
            is JsonPrimitive -> listOf(HowToStep(text = element.content))
            is JsonArray -> element.flatMap { item ->
                when (item) {
                    is JsonPrimitive -> listOf(HowToStep(text = item.content))
                    is JsonObject -> {
                        val itemType = item.getString("@type")
                        when (itemType) {
                            "HowToStep" -> listOf(
                                HowToStep(text = item.getString("text") ?: item.getString("name") ?: "")
                            )
                            "HowToSection" -> {
                                // Flatten HowToSection items
                                val sectionItems = item["itemListElement"] as? JsonArray
                                sectionItems?.filterIsInstance<JsonObject>()?.map { step ->
                                    HowToStep(text = step.getString("text") ?: step.getString("name") ?: "")
                                } ?: emptyList()
                            }
                            else -> {
                                val text = item.getString("text") ?: item.getString("name") ?: ""
                                if (text.isNotBlank()) listOf(HowToStep(text = text)) else emptyList()
                            }
                        }
                    }
                    else -> emptyList()
                }
            }.filter { it.text.isNotBlank() }
            else -> emptyList()
        }
    }

    // Extension helpers
    private fun JsonObject.getString(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonElement.toStringList(): List<String> = when (this) {
        is JsonArray -> filterIsInstance<JsonPrimitive>().map { it.content }.filter { it.isNotBlank() }
        is JsonPrimitive -> if (content.isNotBlank()) listOf(content) else emptyList()
        else -> emptyList()
    }
}
