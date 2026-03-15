package com.ezrecipe.app.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/**
 * Fetches the raw HTML content of a URL.
 * Runs on the IO dispatcher. Handles redirects and charset detection.
 */
object UrlFetcher {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_CONTENT_LENGTH = 5 * 1024 * 1024  // 5 MB cap

    data class FetchResult(
        val html: String,
        val finalUrl: String,
        val contentType: String
    )

    /**
     * Fetch HTML from a URL, following redirects.
     * Throws [UrlFetchException] on network or HTTP errors.
     */
    suspend fun fetchHtml(urlString: String): FetchResult = withContext(Dispatchers.IO) {
        var currentUrl = urlString.trim()
        var redirectCount = 0

        while (redirectCount < MAX_REDIRECTS) {
            val url = URL(currentUrl)
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 9 Pro) " +
                        "AppleWebKit/537.36 (KHTML, like Gecko) " +
                        "Chrome/120.0.0.0 Mobile Safari/537.36 EzRecipe/1.0")
                    setRequestProperty("Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.5")
                }

                val responseCode = connection.responseCode
                when (responseCode) {
                    in 200..299 -> {
                        val contentType = connection.contentType ?: "text/html"
                        val charset = parseCharset(contentType) ?: Charsets.UTF_8
                        val contentLength = connection.contentLength
                        if (contentLength > MAX_CONTENT_LENGTH) {
                            throw UrlFetchException("Page too large to process (${contentLength / 1024} KB)")
                        }
                        val html = connection.inputStream.use { stream ->
                            BufferedReader(InputStreamReader(stream, charset))
                                .readText()
                                .take(MAX_CONTENT_LENGTH)
                        }
                        return@withContext FetchResult(html, currentUrl, contentType)
                    }
                    in 300..399 -> {
                        val location = connection.getHeaderField("Location")
                            ?: throw UrlFetchException("Redirect with no Location header")
                        currentUrl = resolveRedirect(currentUrl, location)
                        redirectCount++
                    }
                    401, 403 -> throw UrlFetchException("Access denied (HTTP $responseCode)")
                    404 -> throw UrlFetchException("Page not found (HTTP 404)")
                    in 400..499 -> throw UrlFetchException("Client error (HTTP $responseCode)")
                    in 500..599 -> throw UrlFetchException("Server error (HTTP $responseCode)")
                    else -> throw UrlFetchException("Unexpected response (HTTP $responseCode)")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw UrlFetchException("Too many redirects (max $MAX_REDIRECTS)")
    }

    private fun parseCharset(contentType: String): Charset? {
        val match = Regex("charset=([^;\\s]+)", RegexOption.IGNORE_CASE)
            .find(contentType) ?: return null
        return try {
            Charset.forName(match.groupValues[1])
        } catch (e: Exception) {
            null
        }
    }

    private fun resolveRedirect(base: String, location: String): String {
        return if (location.startsWith("http://") || location.startsWith("https://")) {
            location
        } else {
            val baseUrl = URL(base)
            URL(baseUrl, location).toString()
        }
    }

    /**
     * Quickly checks if a string looks like a valid HTTP/HTTPS URL.
     */
    fun isValidUrl(url: String): Boolean {
        val trimmed = url.trim()
        return (trimmed.startsWith("http://") || trimmed.startsWith("https://")) &&
                trimmed.length > 10 && trimmed.contains(".")
    }
}

class UrlFetchException(message: String, cause: Throwable? = null) : Exception(message, cause)
