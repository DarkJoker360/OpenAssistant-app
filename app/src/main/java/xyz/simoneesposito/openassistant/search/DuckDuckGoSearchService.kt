/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.search

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.io.IOException
import java.net.URLEncoder

data class SearchResult(
    val query: String,
    val instantAnswer: String? = null,
    val snippets: List<String> = emptyList()
)

object DuckDuckGoSearchService {
    private const val TIMEOUT_MS = 8000
    private const val MAX_RESPONSE_BYTES = 524_288 // 512 KB

    private fun readBounded(connection: HttpURLConnection): String {
        return connection.inputStream.bufferedReader().use { reader ->
            val sb = StringBuilder()
            val buffer = CharArray(8192)
            var totalRead = 0
            var charsRead: Int
            while (reader.read(buffer).also { charsRead = it } != -1) {
                totalRead += charsRead
                if (totalRead > MAX_RESPONSE_BYTES) throw IOException("Response exceeds size limit")
                sb.appendRange(buffer, 0, charsRead)
            }
            sb.toString()
        }
    }

    suspend fun search(query: String): SearchResult = withContext(Dispatchers.IO) {
        val instantResult = tryInstantAnswerApi(query)
        if (instantResult != null && (instantResult.instantAnswer != null || instantResult.snippets.isNotEmpty())) {
            return@withContext instantResult
        }
        tryHtmlScrape(query)
    }

    private fun tryInstantAnswerApi(query: String): SearchResult? {
        return try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = URI.create("https://api.duckduckgo.com/?q=$encodedQuery&format=json&no_html=1&skip_disambig=1").toURL()

            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
            }

            if (connection.responseCode != 200) return null

            val json = JSONObject(readBounded(connection))

            val answer = json.optString("Answer").takeIf { it.isNotBlank() }
            val abstractText = json.optString("AbstractText").takeIf { it.isNotBlank() }
            val instantAnswer = answer ?: abstractText

            val snippets = mutableListOf<String>()
            val relatedTopics = json.optJSONArray("RelatedTopics")
            if (relatedTopics != null) {
                for (i in 0 until minOf(relatedTopics.length(), 3)) {
                    val topic = relatedTopics.optJSONObject(i) ?: continue
                    val text = topic.optString("Text").takeIf { it.isNotBlank() } ?: continue
                    snippets.add(text)
                }
            }

            SearchResult(query = query, instantAnswer = instantAnswer, snippets = snippets)
        } catch (_: Exception) {
            null
        }
    }

    private fun tryHtmlScrape(query: String): SearchResult {
        return try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = URI.create("https://html.duckduckgo.com/html/?q=$encodedQuery").toURL()

            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }

            if (connection.responseCode != 200) return SearchResult(query = query)

            val html = readBounded(connection)

            val snippetRegex = Regex("""class="result__snippet"[^>]*>(.*?)</""", RegexOption.DOT_MATCHES_ALL)
            val snippets = snippetRegex.findAll(html)
                .map { match ->
                    match.groupValues[1]
                        .replace(Regex("<[^>]+>"), "")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&#x27;", "'")
                        .replace("&nbsp;", " ")
                        .trim()
                }
                .filter { it.length > 20 }
                .take(3)
                .toList()

            if (snippets.isEmpty()) {
                Log.w("DuckDuckGo", "HTML scraping returned no results for query: ${query.take(50)}")
            }
            SearchResult(query = query, snippets = snippets)
        } catch (e: Exception) {
            Log.w("DuckDuckGo", "HTML scrape failed", e)
            SearchResult(query = query)
        }
    }
}
