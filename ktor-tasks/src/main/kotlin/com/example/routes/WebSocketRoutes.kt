package com.example.routes

import com.example.models.ChatEvent
import com.example.models.Notification
import com.example.plugins.AppJson
import com.example.repository.ChatRepository
import com.example.security.currentUser
import com.example.service.NotificationService
import com.example.websocket.ConnectionHub
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import java.time.Instant

private const val MAX_MESSAGE_LENGTH = 1000

fun Route.chatRoutes(chat: ChatRepository, chatHub: ConnectionHub, notifications: NotificationService) {

    // История чата (REST)
    get("/chat/messages") {
        call.currentUser()
        val limit = call.positiveIntQuery("limit") ?: 50
        call.respond(chat.last(minOf(limit, 200)))
    }

    // Кто сейчас в чате
    get("/chat/online") {
        call.currentUser()
        call.respond(chatHub.onlineUsers())
    }

    // Чат: каждый текстовый кадр от клиента — сообщение, сервер рассылает его всем участникам
    webSocket("/ws/chat") {
        val user = call.currentUser()
        chatHub.add(this, user)
        chatHub.send(systemEvent("${user.username} вошёл в чат"))
        try {
            for (frame in incoming) {
                if (frame !is Frame.Text) continue
                val text = frame.readText().trim()
                when {
                    text.isEmpty() -> continue
                    text.length > MAX_MESSAGE_LENGTH ->
                        send(Frame.Text(event("error", "Сообщение длиннее $MAX_MESSAGE_LENGTH символов")))
                    else -> {
                        val message = chat.add(user.username, text)
                        chatHub.send(
                            AppJson.encodeToString(
                                ChatEvent("message", message.text, message.username, message.id, message.sentAt)
                            )
                        )
                    }
                }
            }
        } finally {
            chatHub.remove(this)
            runCatching { chatHub.send(systemEvent("${user.username} вышел из чата")) }
        }
    }

    // Оповещения: только сервер пишет клиенту (события по задачам и рассылки администратора)
    webSocket("/ws/notifications") {
        val user = call.currentUser()
        notifications.hub.add(this, user)
        try {
            val hello = Notification("connected", "Подключено к оповещениям как ${user.username}", sentAt = now())
            send(Frame.Text(AppJson.encodeToString(hello)))
            for (frame in incoming) {
                // входящие кадры не нужны, просто держим соединение открытым
            }
        } finally {
            notifications.hub.remove(this)
        }
    }
}

private fun now() = Instant.now().toString()

private fun event(type: String, text: String) = AppJson.encodeToString(ChatEvent(type, text, sentAt = now()))

private fun systemEvent(text: String) = event("system", text)
