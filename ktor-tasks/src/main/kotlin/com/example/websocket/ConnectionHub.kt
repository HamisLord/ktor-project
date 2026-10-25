package com.example.websocket

import com.example.security.UserPrincipal
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import java.util.concurrent.ConcurrentHashMap

/** Список открытых WebSocket-сессий с их пользователями и рассылка сообщений по ним. */
class ConnectionHub {
    private val sessions = ConcurrentHashMap<WebSocketSession, UserPrincipal>()

    fun add(session: WebSocketSession, user: UserPrincipal) {
        sessions[session] = user
    }

    fun remove(session: WebSocketSession) {
        sessions.remove(session)
    }

    fun onlineUsers(): List<String> = sessions.values.map { it.username }.distinct().sorted()

    /** Отправляет текст всем сессиям, пользователи которых подходят под [filter]. */
    suspend fun send(text: String, filter: (UserPrincipal) -> Boolean = { true }) {
        for ((session, user) in sessions) {
            if (filter(user)) {
                // закрытая сессия не должна ломать рассылку остальным
                runCatching { session.send(Frame.Text(text)) }
            }
        }
    }
}
