package com.example.routes

import com.example.exceptions.EntityNotFoundException
import com.example.exceptions.ValidationException
import com.example.models.BroadcastRequest
import com.example.models.RoleRequest
import com.example.repository.UserRepository
import com.example.security.requireAdmin
import com.example.service.NotificationService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** Маршруты только для роли admin. */
fun Route.adminRoutes(users: UserRepository, notifications: NotificationService) {
    route("/users") {
        get {
            call.requireAdmin()
            call.respond(users.all())
        }

        patch("/{id}/role") {
            val admin = call.requireAdmin()
            val id = call.idParameter()
            if (id == admin.id) throw ValidationException("Нельзя менять роль самому себе")
            val body = call.receive<RoleRequest>()
            if (!users.updateRole(id, body.role)) throw EntityNotFoundException("Пользователь $id не найден")
            call.respond(users.findById(id)!!)
        }

        delete("/{id}") {
            val admin = call.requireAdmin()
            val id = call.idParameter()
            if (id == admin.id) throw ValidationException("Нельзя удалить самого себя")
            if (!users.delete(id)) throw EntityNotFoundException("Пользователь $id не найден")
            call.respond(HttpStatusCode.NoContent)
        }
    }

    post("/notifications") {
        call.requireAdmin()
        val message = call.receive<BroadcastRequest>().message.trim()
        if (message.isEmpty()) throw ValidationException("message не может быть пустым")
        notifications.broadcast(message)
        call.respond(HttpStatusCode.Accepted, mapOf("status" to "sent"))
    }
}
