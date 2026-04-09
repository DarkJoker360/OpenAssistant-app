/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.mcp

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

class MCPClient(private val serverUrl: String, private val apiToken: String? = null) {
    private val TAG = "MCPClient"
    private val TIMEOUT_MS = 10000
    private val MAX_RESPONSE_BYTES = 1_048_576 // 1 MB
    private var sessionId: String? = null

    init {
        val uri = URI.create(serverUrl)
        require(uri.scheme == "https") {
            "Only HTTPS connections are allowed. Received scheme: ${uri.scheme}"
        }
    }

    private fun sanitizedUrl(): String = try {
        val uri = URI.create(serverUrl)
        "${uri.scheme}://${uri.host}${uri.path ?: ""}"
    } catch (_: Exception) { "<invalid-url>" }

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = sendJsonRpc("initialize", JSONObject().apply {
                put("protocolVersion", "2024-11-05")
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().apply {
                    put("name", "OpenAssistant")
                    put("version", "0.1.0")
                })
            })
            response != null
        } catch (e: Exception) {
            Log.e(TAG, "Initialize failed for ${sanitizedUrl()}", e)
            false
        }
    }

    suspend fun listTools(): List<MCPTool> = withContext(Dispatchers.IO) {
        try {
            val response = sendJsonRpc("tools/list", JSONObject())
            val result = response?.optJSONObject("result") ?: return@withContext emptyList()
            val toolsArray = result.optJSONArray("tools") ?: return@withContext emptyList()

            val tools = mutableListOf<MCPTool>()
            for (i in 0 until toolsArray.length()) {
                val tool = toolsArray.getJSONObject(i)
                tools.add(
                    MCPTool(
                        serverName = "",
                        name = tool.getString("name"),
                        description = tool.optString("description", ""),
                        inputSchema = emptyMap() // Simplified — we pass args as-is
                    )
                )
            }
            tools
        } catch (e: Exception) {
            Log.e(TAG, "listTools failed for ${sanitizedUrl()}", e)
            emptyList()
        }
    }

    suspend fun callTool(name: String, arguments: Map<String, String>): String = withContext(Dispatchers.IO) {
        try {
            val argsJson = JSONObject()
            arguments.forEach { (k, v) -> argsJson.put(k, v) }

            val params = JSONObject().apply {
                put("name", name)
                put("arguments", argsJson)
            }
            val response = sendJsonRpc("tools/call", params)
            val result = response?.optJSONObject("result") ?: return@withContext "Tool call failed: no result"

            val content = result.optJSONArray("content")
            if (content != null && content.length() > 0) {
                val texts = mutableListOf<String>()
                for (i in 0 until content.length()) {
                    val item = content.getJSONObject(i)
                    if (item.optString("type") == "text") {
                        texts.add(item.getString("text"))
                    }
                }
                texts.joinToString("\n").ifBlank { "Tool executed successfully" }
            } else {
                result.toString()
            }
        } catch (e: Exception) {
            Log.e(TAG, "callTool '$name' failed", e)
            "Tool call failed: ${e.message}"
        }
    }

    private fun sendJsonRpc(method: String, params: JSONObject): JSONObject? {
        val requestBody = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", System.currentTimeMillis())
            put("method", method)
            put("params", params)
        }

        val url = URI.create(serverUrl).toURL()
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            apiToken?.let { setRequestProperty("Authorization", "Bearer $it") }
            sessionId?.let { setRequestProperty("Mcp-Session-Id", it) }
            doOutput = true
        }

        try {
            connection.outputStream.use { os ->
                os.write(requestBody.toString().toByteArray())
            }

            if (connection.responseCode != 200) {
                Log.w(TAG, "HTTP ${connection.responseCode} from ${sanitizedUrl()} for $method")
                return null
            }

            val responseText = connection.inputStream.bufferedReader().use { reader ->
                val sb = StringBuilder()
                val buffer = CharArray(8192)
                var totalRead = 0
                var charsRead: Int
                while (reader.read(buffer).also { charsRead = it } != -1) {
                    totalRead += charsRead
                    if (totalRead > MAX_RESPONSE_BYTES) {
                        throw IOException("Response exceeds ${MAX_RESPONSE_BYTES / 1024}KB limit")
                    }
                    sb.appendRange(buffer, 0, charsRead)
                }
                sb.toString()
            }
            val response = JSONObject(responseText)

            connection.getHeaderField("Mcp-Session-Id")?.let { sessionId = it }

            if (response.has("error")) {
                Log.w(TAG, "JSON-RPC error: ${response.getJSONObject("error")}")
                return null
            }

            return response
        } finally {
            connection.disconnect()
        }
    }

    fun close() {
        sessionId = null
    }
}
