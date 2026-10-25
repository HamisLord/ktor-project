package com.example.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.calllogging.processingTimeMillis
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import org.slf4j.event.Level

fun Application.configureMonitoring() {
    install(CallLogging) {
        level = Level.INFO
        // путь без query-строки, чтобы JWT из ?token=... не попадал в логи
        format { call ->
            "${call.request.httpMethod.value} ${call.request.path()} -> " +
                "${call.response.status()?.value} (${call.processingTimeMillis()} ms)"
        }
    }
}
