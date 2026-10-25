package com.example.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import kotlin.time.Duration.Companion.seconds

fun Application.configureSockets() {
    install(WebSockets) {
        // пинги не дают прокси (Heroku/Render) закрыть простаивающее соединение
        pingPeriod = 20.seconds
        timeout = 30.seconds
    }
}
