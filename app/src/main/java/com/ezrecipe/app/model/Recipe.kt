package com.ezrecipe.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Schema.org Recipe data model.
 * Maps directly to the schema.org/Recipe specification.
 * Used for JSON-LD output and as the internal recipe representation.
 */
@Serializable
data class Recipe(
    @SerialName("@context") val context: String = "https://schema.org",
    @SerialName("@type") val type: String = "Recipe",
    val name: String = "",
    val description: String = "",
    val recipeYield: String = "",
    val prepTime: String = "",      // ISO 8601 duration, e.g. "PT15M"
    val cookTime: String = "",      // ISO 8601 duration, e.g. "PT30M"
    val totalTime: String = "",     // ISO 8601 duration, e.g. "PT45M"
    val recipeIngredient: List<String> = emptyList(),
    val recipeInstructions: List<HowToStep> = emptyList(),
    val recipeCategory: String = "",
    val recipeCuisine: String = "",
    val keywords: String = ""
) {
    fun isValid(): Boolean = name.isNotBlank() && recipeIngredient.isNotEmpty()

    /** Human-readable version of a duration like "PT1H30M" -> "1 hr 30 min" */
    fun formatDuration(iso: String): String {
        if (iso.isBlank() || iso == "PT") return ""
        val hourMatch = Regex("(\\d+)H").find(iso)
        val minMatch = Regex("(\\d+)M").find(iso)
        val hours = hourMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val mins = minMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return when {
            hours > 0 && mins > 0 -> "$hours hr $mins min"
            hours > 0 -> "$hours hr"
            mins > 0 -> "$mins min"
            else -> iso
        }
    }
}

@Serializable
data class HowToStep(
    @SerialName("@type") val type: String = "HowToStep",
    val text: String = ""
)

/**
 * Mutable version of Recipe for the review/edit screen.
 */
data class MutableRecipe(
    var name: String = "",
    var description: String = "",
    var recipeYield: String = "",
    var prepTime: String = "",
    var cookTime: String = "",
    var totalTime: String = "",
    var recipeIngredient: MutableList<String> = mutableListOf(),
    var recipeInstructions: MutableList<String> = mutableListOf(),
    var recipeCategory: String = "",
    var recipeCuisine: String = "",
    var keywords: String = ""
) {
    fun toRecipe(): Recipe = Recipe(
        name = name,
        description = description,
        recipeYield = recipeYield,
        prepTime = prepTime,
        cookTime = cookTime,
        totalTime = totalTime,
        recipeIngredient = recipeIngredient.toList(),
        recipeInstructions = recipeInstructions.map { HowToStep(text = it) },
        recipeCategory = recipeCategory,
        recipeCuisine = recipeCuisine,
        keywords = keywords
    )

    companion object {
        fun fromRecipe(recipe: Recipe): MutableRecipe = MutableRecipe(
            name = recipe.name,
            description = recipe.description,
            recipeYield = recipe.recipeYield,
            prepTime = recipe.prepTime,
            cookTime = recipe.cookTime,
            totalTime = recipe.totalTime,
            recipeIngredient = recipe.recipeIngredient.toMutableList(),
            recipeInstructions = recipe.recipeInstructions.map { it.text }.toMutableList(),
            recipeCategory = recipe.recipeCategory,
            recipeCuisine = recipe.recipeCuisine,
            keywords = recipe.keywords
        )
    }
}
