package com.example

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.calllogging.processingTimeMillis
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receive
import io.ktor.server.request.uri
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import org.slf4j.event.Level

@Serializable
data class Task(val id: Int, val title: String, val done: Boolean = false)

@Serializable
data class NewTask(val title: String, val done: Boolean = false)

@Serializable
data class ErrorResponse(val error: String)

class ValidationException(message: String) : RuntimeException(message)

class TaskNotFoundException(id: Int) : RuntimeException("Задача $id не найдена")

fun main() {
    val repository = TaskRepository()
    repository.add("Выучить Ktor", false)
    repository.add("Сдать ТЗ", true)

    embeddedServer(Netty, port = 8080, host = "0.0.0.0") { module(repository) }
        .start(wait = true)
}

fun Application.module(repository: TaskRepository) {
    install(ContentNegotiation) {
        json()
    }

    install(CallLogging) {
        level = Level.INFO
        format { call ->
            "${call.request.httpMethod.value} ${call.request.uri} -> " +
                "${call.response.status()?.value} (${call.processingTimeMillis()} ms)"
        }
    }

    install(StatusPages) {
        exception<ValidationException> { call, e ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(e.message ?: "Некорректный запрос"))
        }
        exception<TaskNotFoundException> { call, e ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(e.message ?: "Не найдено"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некорректный JSON: ожидается {\"title\": \"...\"}"))
        }
        exception<UnsupportedMediaTypeException> { call, _ ->
            call.respond(HttpStatusCode.UnsupportedMediaType, ErrorResponse("Ожидается Content-Type: application/json"))
        }
        exception<Throwable> { call, e ->
            call.application.environment.log.error("Необработанная ошибка", e)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Внутренняя ошибка сервера"))
        }
        status(HttpStatusCode.NotFound) { call, status ->
            call.respond(status, ErrorResponse("Маршрут ${call.request.uri} не найден"))
        }
    }

    routing {
        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
        // плагин отдаёт UI по /swagger, привычный адрес /swagger/index.html перенаправляем туда
        get("/swagger/index.html") { call.respondRedirect("/swagger") }

        route("/tasks") {
            get {
                val doneParam = call.request.queryParameters["done"]
                val limitParam = call.request.queryParameters["limit"]

                var result = repository.all()

                if (doneParam != null) {
                    val done = doneParam.toBooleanStrictOrNull()
                        ?: throw ValidationException("Параметр done должен быть true или false")
                    result = result.filter { it.done == done }
                }

                if (limitParam != null) {
                    val limit = limitParam.toIntOrNull()
                    if (limit == null || limit <= 0) {
                        throw ValidationException("Параметр limit должен быть положительным числом")
                    }
                    result = result.take(limit)
                }

                call.respond(result)
            }

            get("{id}") {
                val id = parseId(call.parameters["id"])
                val task = repository.get(id) ?: throw TaskNotFoundException(id)
                call.respond(task)
            }

            post {
                val body = call.receive<NewTask>()
                if (body.title.isBlank()) {
                    throw ValidationException("title не может быть пустым")
                }
                val task = repository.add(body.title.trim(), body.done)
                call.respond(HttpStatusCode.Created, task)
            }

            delete("{id}") {
                val id = parseId(call.parameters["id"])
                if (!repository.delete(id)) {
                    throw TaskNotFoundException(id)
                }
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}

private fun parseId(value: String?): Int =
    value?.toIntOrNull() ?: throw ValidationException("id должен быть числом")
