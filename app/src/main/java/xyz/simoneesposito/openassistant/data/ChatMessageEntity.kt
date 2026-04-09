/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import xyz.simoneesposito.openassistant.chat.ChatMessage

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String = "",
    val text: String,
    val isUser: Boolean,
    val timestamp: Long,
    val actionType: String?,
    val imageUri: String? = null
)

fun ChatMessage.toEntity(conversationId: String = "") = ChatMessageEntity(
    id = id,
    conversationId = conversationId,
    text = text,
    isUser = isUser,
    timestamp = timestamp,
    actionType = actionType,
    imageUri = imageUri
)

fun ChatMessageEntity.toMessage() = ChatMessage(
    id = id,
    text = text,
    isUser = isUser,
    timestamp = timestamp,
    actionType = actionType,
    imageUri = imageUri
)
