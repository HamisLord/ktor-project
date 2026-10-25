package com.example.plugins

import com.example.repository.ChatRepository
import com.example.repository.TaskRepository
import com.example.repository.UserRepository
import com.example.routes.adminRoutes
import com.example.routes.authRoutes
import com.example.routes.chatRoutes
import com.example.routes.taskRoutes
import com.example.service.AuthService
import com.example.service.NotificationService
import com.example.websocket.ConnectionHub
import io.ktor.server.application.Application
import io.ktor.server.auth.authenticate
import io.ktor.server.http.content.staticResources
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun Application.configureRouting(
    authService: AuthService,
    users: UserRepository,
    tasks: TaskRepository,
    chat: ChatRepository,
    chatHub: ConnectionHub,
    notifications: NotificationService,
) {
    routing {
        // --- публичные маршруты ---
        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
        // плагин отдаёт UI по /swagger, привычный адрес /swagger/index.html перенаправляем туда
        get("/swagger/index.html") { call.respondRedirect("/swagger") }

        get("/health") { call.respond(mapOf("status" to "ok")) }

        // демо-страница с чатом и оповещениями: src/main/resources/static/index.html
        staticResources("/", "static")

        authRoutes(authService, users)

        // --- маршруты с JWT ---
        authenticate(JWT_AUTH) {
            taskRoutes(tasks, notifications)
            adminRoutes(users, notifications)
            chatRoutes(chat, chatHub, notifications)
        }
    }
}
