package com.example.routes

import com.example.exceptions.EntityNotFoundException
import com.example.exceptions.ForbiddenException
import com.example.exceptions.ValidationException
import com.example.models.NewTask
import com.example.models.Task
import com.example.repository.TaskRepository
import com.example.security.UserPrincipal
import com.example.security.currentUser
import com.example.service.NotificationService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

/** user видит и меняет только свои задачи, admin — все. */
fun Route.taskRoutes(tasks: TaskRepository, notifications: NotificationService) {

    suspend fun findAllowed(id: Int, user: UserPrincipal): Task {
        val task = tasks.get(id) ?: throw EntityNotFoundException("Задача $id не найдена")
        if (task.ownerId != user.id && !user.isAdmin) throw ForbiddenException("Нет доступа к задаче $id")
        return task
    }

    fun validated(body: NewTask): NewTask {
        val title = body.title.trim()
        if (title.isEmpty()) throw ValidationException("title не может быть пустым")
        if (title.length > 200) throw ValidationException("title не длиннее 200 символов")
        return body.copy(title = title)
    }

    route("/tasks") {
        get {
            val user = call.currentUser()
            val done = call.request.queryParameters["done"]?.let {
                it.toBooleanStrictOrNull() ?: throw ValidationException("Параметр done должен быть true или false")
            }
            val limit = call.positiveIntQuery("limit")
            val ownerId = if (user.isAdmin) null else user.id
            call.respond(tasks.find(ownerId, done, limit))
        }

        get("/{id}") {
            call.respond(findAllowed(call.idParameter(), call.currentUser()))
        }

        post {
            val user = call.currentUser()
            val body = validated(call.receive<NewTask>())
            val task = tasks.add(body.title, body.done, user.id)
            notifications.taskEvent("task_created", "${user.username} создал задачу «${task.title}»", task)
            call.respond(HttpStatusCode.Created, task)
        }

        put("/{id}") {
            val user = call.currentUser()
            val task = findAllowed(call.idParameter(), user)
            val body = validated(call.receive<NewTask>())
            tasks.update(task.id, body.title, body.done)
            val updated = task.copy(title = body.title, done = body.done)
            notifications.taskEvent("task_updated", "${user.username} изменил задачу «${updated.title}»", updated)
            call.respond(updated)
        }

        delete("/{id}") {
            val user = call.currentUser()
            val task = findAllowed(call.idParameter(), user)
            tasks.delete(task.id)
            notifications.taskEvent("task_deleted", "${user.username} удалил задачу «${task.title}»", task)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
