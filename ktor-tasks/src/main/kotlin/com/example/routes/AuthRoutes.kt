package com.example.routes

import com.example.exceptions.EntityNotFoundException
import com.example.models.LoginRequest
import com.example.models.RegisterRequest
import com.example.plugins.JWT_AUTH
import com.example.repository.UserRepository
import com.example.security.currentUser
import com.example.service.AuthService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.authRoutes(authService: AuthService, users: UserRepository) {
    route("/auth") {
        post("/register") {
            val body = call.receive<RegisterRequest>()
            call.respond(HttpStatusCode.Created, authService.register(body.username, body.password))
        }

        post("/login") {
            val body = call.receive<LoginRequest>()
            call.respond(authService.login(body.username, body.password))
        }

        authenticate(JWT_AUTH) {
            get("/me") {
                val me = call.currentUser()
                call.respond(users.findById(me.id) ?: throw EntityNotFoundException("Пользователь не найден"))
            }
        }
    }
}
