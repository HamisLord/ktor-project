package com.example.models

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val error: String)

/** Сообщение чата, которое хранится в БД и отдаётся в истории. */
@Serializable
data class ChatMessage(val id: Int, val username: String, val text: String, val sentAt: String)

/** Событие в WebSocket-чате: type = message | system | error. */
@Serializable
data class ChatEvent(
    val type: String,
    val text: String,
    val username: String? = null,
    val id: Int? = null,
    val sentAt: String,
)

/** Оповещение: type = connected | task_created | task_updated | task_deleted | broadcast. */
@Serializable
data class Notification(
    val type: String,
    val message: String,
    val task: Task? = null,
    val sentAt: String,
)

@Serializable
data class BroadcastRequest(val message: String)
