package com.example.service

import com.example.models.Notification
import com.example.models.Task
import com.example.plugins.AppJson
import com.example.websocket.ConnectionHub
import java.time.Instant

/** Оповещения через WebSocket /ws/notifications. */
class NotificationService(val hub: ConnectionHub) {

    /** Событие по задаче получают её владелец и все администраторы. */
    suspend fun taskEvent(type: String, message: String, task: Task) {
        val text = AppJson.encodeToString(Notification(type, message, task, Instant.now().toString()))
        hub.send(text) { it.id == task.ownerId || it.isAdmin }
    }

    /** Сообщение от администратора всем подключённым пользователям. */
    suspend fun broadcast(message: String) {
        hub.send(AppJson.encodeToString(Notification("broadcast", message, sentAt = Instant.now().toString())))
    }
}
