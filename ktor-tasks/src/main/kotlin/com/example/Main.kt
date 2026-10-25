package com.example

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Serializable
data class Task(val id: Int, val title: String, val done: Boolean = false)

@Serializable
data class NewTask(val title: String, val done: Boolean = false)

@Serializable
data class ErrorResponse(val error: String)

private val tasks = ConcurrentHashMap<Int, Task>()
private val nextId = AtomicInteger(1)

private fun addTask(title: String, done: Boolean): Task {
    val task = Task(nextId.getAndIncrement(), title, done)
    tasks[task.id] = task
    return task
}

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) {
        json()
    }

    addTask("Выучить Ktor", false)
    addTask("Сдать ТЗ", true)

    routing {
        route("/tasks") {

            get {
                val doneParam = call.request.queryParameters["done"]
                val limitParam = call.request.queryParameters["limit"]

                var result = tasks.values.sortedBy { it.id }

                if (doneParam != null) {
                    val done = doneParam.toBooleanStrictOrNull()
                        ?: return@get call.respond(
                            HttpStatusCode.BadRequest,
                            ErrorResponse("Параметр done должен быть true или false")
                        )
                    result = result.filter { it.done == done }
                }

                if (limitParam != null) {
                    val limit = limitParam.toIntOrNull()
                    if (limit == null || limit <= 0) {
                        return@get call.respond(
                            HttpStatusCode.BadRequest,
                            ErrorResponse("Параметр limit должен быть положительным числом")
                        )
                    }
                    result = result.take(limit)
                }

                call.respond(result)
            }

            get("{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("id должен быть числом")
                    )
                val task = tasks[id]
                    ?: return@get call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("Задача $id не найдена")
                    )
                call.respond(task)
            }

            post {
                val body = try {
                    call.receive<NewTask>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("Некорректный JSON: ожидается {\"title\": \"...\"}")
                    )
                }
                if (body.title.isBlank()) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("title не может быть пустым")
                    )
                }
                val task = addTask(body.title.trim(), body.done)
                call.respond(HttpStatusCode.Created, task)
            }

            delete("{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                    ?: return@delete call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("id должен быть числом")
                    )
                if (tasks.remove(id) == null) {
                    return@delete call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("Задача $id не найдена")
                    )
                }
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
}
