/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.engine

data class AssistantResult(
    val response: String,
    val action: AssistantAction,
    val success: Boolean
)
