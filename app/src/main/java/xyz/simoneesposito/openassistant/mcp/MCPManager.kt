/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.mcp

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URI
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import androidx.core.content.edit

class MCPManager(context: Context) {
    private val TAG = "MCPManager"
    private val file = File(context.filesDir, "mcp_servers.json")
    private val clients = mutableMapOf<String, MCPClient>() // id → client
    private val clientsMutex = Mutex()
    private val securePrefs: SharedPreferences = EncryptedSharedPreferences.create(
        "mcp_secure_tokens",
        MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val _servers = MutableStateFlow<List<MCPServerConfig>>(emptyList())
    val servers: StateFlow<List<MCPServerConfig>> = _servers.asStateFlow()

    private val _tools = MutableStateFlow<List<MCPTool>>(emptyList())
    val tools: StateFlow<List<MCPTool>> = _tools.asStateFlow()

    private val _connectionStatus = MutableStateFlow<Map<String, String>>(emptyMap())
    val connectionStatus: StateFlow<Map<String, String>> = _connectionStatus.asStateFlow()

    init {
        loadServers()
    }

    fun hasTools(): Boolean = _tools.value.isNotEmpty()

    fun getToolDescriptions(): String {
        return _tools.value.joinToString("\n") { tool: MCPTool ->
            "- ${tool.name}: ${tool.description}"
        }
    }

    fun findTool(name: String): MCPTool? {
        return _tools.value.firstOrNull { tool: MCPTool -> tool.name == name }
    }

    suspend fun addServer(
        name: String,
        url: String,
        apiToken: String? = null
    ): MCPServerConfig? {
        val uri = try {
            URI.create(url.trim())
        } catch (_: Exception) {
            Log.w(TAG, "Invalid server URL: malformed")
            return null
        }
        if (uri.scheme == null || uri.host == null) {
            Log.w(TAG, "Invalid server URL: missing scheme or host")
            return null
        }
        if (uri.scheme != "https") {
            Log.w(TAG, "Only HTTPS server URLs are allowed. Received scheme: ${uri.scheme}")
            return null
        }
        val token = apiToken?.takeIf { tok -> tok.isNotBlank() }
        val authType = if (token == null) "none" else "static"
        val config = MCPServerConfig(
            name = name,
            url = url,
            authType = authType,
            apiToken = token
        )
        _servers.value += config
        persistServers()
        connectServer(config)
        return config
    }

    suspend fun disconnectServer(id: String) {
        clientsMutex.withLock {
            clients[id]?.close()
            clients.remove(id)
        }
        _connectionStatus.value += (id to "disconnected")
        refreshToolList()
    }

    suspend fun removeServer(id: String) {
        clientsMutex.withLock {
            clients[id]?.close()
            clients.remove(id)
        }
        _servers.value = _servers.value.filter { srv: MCPServerConfig -> srv.id != id }
        _connectionStatus.value -= id
        clearTokens(id)
        refreshToolList()
        persistServers()
    }

    private fun storeToken(serverId: String, key: String, value: String?) {
        val prefKey = "token_${key}_$serverId"
        if (value.isNullOrBlank()) {
            securePrefs.edit { remove(prefKey) }
        } else {
            securePrefs.edit { putString(prefKey, value) }
        }
    }

    private fun loadToken(serverId: String, key: String): String? {
        return securePrefs.getString("token_${key}_$serverId", null)?.ifBlank { null }
    }

    private fun clearTokens(serverId: String) {
        securePrefs.edit {
            remove("token_api_$serverId")
                .remove("token_access_$serverId")
                .remove("token_refresh_$serverId")
        }
    }

    suspend fun connectServer(config: MCPServerConfig) {
        if (!config.enabled) return

        val bearerToken: String? = when (config.authType) {
            "oauth"   -> config.accessToken
            "static"  -> config.apiToken
            else      -> null
        }

        if (config.authType == "oauth" && bearerToken.isNullOrBlank()) {
            _connectionStatus.value += (config.id to "disconnected")
            Log.d(TAG, "Skipping connection for ${config.name}: OAuth token not yet obtained")
            return
        }

        val client = MCPClient(config.url, bearerToken)
        _connectionStatus.value += (config.id to "connecting")

        val initialized = client.initialize()
        if (initialized) {
            clientsMutex.withLock { clients[config.id] = client }
            _connectionStatus.value += (config.id to "connected")
            refreshToolList()
            Log.i(TAG, "Connected to ${config.name}")
        } else {
            clientsMutex.withLock { clients.remove(config.id) }
            _connectionStatus.value += (config.id to "error")
            Log.w(TAG, "Failed to connect to ${config.name}")
        }
    }

    suspend fun callTool(toolName: String, arguments: Map<String, String>): String {
        val tool = findTool(toolName) ?: return "Unknown MCP tool: $toolName"
        val serverConfig = _servers.value.firstOrNull { srv: MCPServerConfig ->
            srv.name == tool.serverName
        } ?: return "Server not found for tool: $toolName"
        val client = clients[serverConfig.id]
            ?: return "Not connected to server: ${serverConfig.name}"
        return client.callTool(toolName, arguments)
    }

    private suspend fun refreshToolList() {
        val allTools = mutableListOf<MCPTool>()
        for ((id, client) in clients) {
            val serverName = _servers.value.firstOrNull { srv: MCPServerConfig ->
                srv.id == id
            }?.name ?: "Unknown"
            val fetched = client.listTools()
            for (tool in fetched) {
                allTools.add(tool.copy(serverName = serverName))
            }
        }
        _tools.value = allTools
    }

    private fun loadServers() {
        if (!file.exists()) {
            _servers.value = emptyList()
            return
        }
        try {
            val arr = JSONArray(file.readText())
            val list = mutableListOf<MCPServerConfig>()
            var needsMigration = false
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.getString("id")
                val rawAuthType = obj.optString("authType", "none")
                val legacyApiToken = obj.optString("apiToken", "")
                val legacyAccessToken = obj.optString("accessToken", "")
                val legacyRefreshToken = obj.optString("refreshToken", "")
                val authType = if (rawAuthType == "none" && legacyApiToken.isNotBlank()) "static"
                               else rawAuthType

                if (legacyApiToken.isNotBlank() || legacyAccessToken.isNotBlank() || legacyRefreshToken.isNotBlank()) {
                    if (legacyApiToken.isNotBlank()) storeToken(id, "api", legacyApiToken)
                    if (legacyAccessToken.isNotBlank()) storeToken(id, "access", legacyAccessToken)
                    if (legacyRefreshToken.isNotBlank()) storeToken(id, "refresh", legacyRefreshToken)
                    needsMigration = true
                }

                list.add(
                    MCPServerConfig(
                        id            = id,
                        name          = obj.getString("name"),
                        url           = obj.getString("url"),
                        enabled       = obj.optBoolean("enabled", true),
                        authType      = authType,
                        apiToken      = loadToken(id, "api"),
                        accessToken   = loadToken(id, "access"),
                        refreshToken  = loadToken(id, "refresh"),
                        clientId      = obj.optString("clientId", "").ifBlank { null },
                        tokenEndpoint = obj.optString("tokenEndpoint", "").ifBlank { null }
                    )
                )
            }
            _servers.value = list

            if (needsMigration) {
                persistServers()
                Log.i(TAG, "Migrated tokens to encrypted storage")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load servers", e)
            _servers.value = emptyList()
        }
    }

    private fun persistServers() {
        val arr = JSONArray()
        for (server in _servers.value) {
            val obj = JSONObject()
            obj.put("id",            server.id)
            obj.put("name",          server.name)
            obj.put("url",           server.url)
            obj.put("enabled",       server.enabled)
            obj.put("authType",      server.authType)
            obj.put("clientId",      server.clientId      ?: "")
            obj.put("tokenEndpoint", server.tokenEndpoint ?: "")
            arr.put(obj)
            storeToken(server.id, "api", server.apiToken)
            storeToken(server.id, "access", server.accessToken)
            storeToken(server.id, "refresh", server.refreshToken)
        }
        try {
            file.writeText(arr.toString(2))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist servers", e)
        }
    }
}
