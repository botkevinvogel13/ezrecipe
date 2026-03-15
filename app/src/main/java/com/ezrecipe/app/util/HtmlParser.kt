package com.ezrecipe.app.util

import org.jsoup.Jsoup

/**
 * Extracts meaningful text content from HTML pages.
 * Used as a fallback when schema.org extraction fails —
 * the cleaned text is sent to Gemini Nano for AI recipe extraction.
 */
object HtmlParser {

    /**
     * Strips HTML tags and noise from a page, returning clean readable text
     * suitable for passing to Gemini Nano.
     *
     * Strategy:
     * 1. Remove boilerplate (nav, footer, ads, scripts, styles)
     * 2. Try to find the main recipe content area first
     * 3. Fall back to full body text
     */
    fun extractReadableText(html: String, maxLength: Int = 12_000): String {
        return try {
            val doc = Jsoup.parse(html)

            // Remove non-content elements
            doc.select(
                "script, style, nav, footer, header, aside, " +
                ".advertisement, .ad, .ads, .sidebar, .navigation, " +
                ".comments, .comment-section, .social-share, " +
                "[role=navigation], [role=complementary], [role=banner]"
            ).remove()

            // Try to find the main recipe content block using common selectors
            val recipeContainer = doc.selectFirst(
                "[class*=recipe], [id*=recipe], " +
                "[itemtype*=schema.org/Recipe], " +
                "article, main, [role=main], " +
                ".entry-content, .post-content, .article-content, " +
                ".wprm-recipe-container, .tasty-recipes, .mv-recipe-card"
            )

            val sourceElement = recipeContainer ?: doc.body()
            val rawText = sourceElement?.text() ?: ""

            // Clean up whitespace and limit length
            rawText
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .take(maxLength)
        } catch (e: Exception) {
            html.take(maxLength)  // Last-resort: raw truncated HTML
        }
    }

    /**
     * Extract the page title as a hint for the recipe name.
     */
    fun extractTitle(html: String): String {
        return try {
            val doc = Jsoup.parse(html)
            // Try OG title first, then regular title
            doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() }
                ?: doc.selectFirst("meta[name=twitter:title]")?.attr("content")?.takeIf { it.isNotBlank() }
                ?: doc.title().takeIf { it.isNotBlank() }
                ?: ""
        } catch (e: Exception) {
            ""
        }
    }
}
