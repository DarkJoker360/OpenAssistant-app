/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.chat

import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String? = null,
    val isProcessing: Boolean = false,
    val revealedLength: Int? = null,
    val imageUri: String? = null
) {
    val displayText: String get() = if (revealedLength != null) text.take(revealedLength) else text
    val isRevealing: Boolean get() = revealedLength != null && revealedLength < text.length
}
