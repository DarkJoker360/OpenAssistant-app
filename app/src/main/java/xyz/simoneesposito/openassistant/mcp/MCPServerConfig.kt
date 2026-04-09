/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.mcp

import java.util.UUID

data class MCPServerConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val authType: String = "none",
    val apiToken: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val clientId: String? = null,
    val tokenEndpoint: String? = null
)

data class MCPTool(
    val serverName: String,
    val name: String,
    val description: String,
    val inputSchema: Map<String, Any> = emptyMap()
)
