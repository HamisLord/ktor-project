package com.example

import com.example.config.AppConfig
import com.example.db.DatabaseFactory
import com.example.plugins.configureMonitoring
import com.example.plugins.configureRouting
import com.example.plugins.configureSecurity
import com.example.plugins.configureSerialization
import com.example.plugins.configureSockets
import com.example.plugins.configureStatusPages
import com.example.repository.ChatRepository
import com.example.repository.TaskRepository
import com.example.repository.UserRepository
import com.example.security.JwtService
import com.example.service.AuthService
import com.example.service.NotificationService
import com.example.websocket.ConnectionHub
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking

fun main() {
    val config = AppConfig.fromEnv()
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") { module(config) }
        .start(wait = true)
}

fun Application.module(config: AppConfig) {
    if (config.jwtSecret == AppConfig.DEFAULT_JWT_SECRET) {
        environment.log.warn("JWT_SECRET не задан — используется секрет для разработки. Задайте его в продакшене!")
    }

    // база данных
    val (database, dataSource) = DatabaseFactory.connect(config)
    monitor.subscribe(ApplicationStopped) { dataSource.close() }

    // зависимости
    val users = UserRepository(database)
    val tasks = TaskRepository(database)
    val chat = ChatRepository(database)
    val jwtService = JwtService(config)
    val authService = AuthService(users, jwtService)
    val chatHub = ConnectionHub()
    val notifications = NotificationService(ConnectionHub())

    runBlocking { authService.ensureAdmin(config.adminUsername, config.adminPassword) }

    // плагины
    configureSerialization()
    configureMonitoring()
    configureStatusPages()
    configureSecurity(jwtService, users)
    configureSockets()
    configureRouting(authService, users, tasks, chat, chatHub, notifications)
}
