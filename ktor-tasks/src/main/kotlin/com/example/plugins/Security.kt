package com.example.plugins

import com.example.models.ErrorResponse
import com.example.repository.UserRepository
import com.example.security.JwtService
import com.example.security.UserPrincipal
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.parseAuthorizationHeader
import io.ktor.server.response.respond

const val JWT_AUTH = "jwt"

fun Application.configureSecurity(jwtService: JwtService, users: UserRepository) {
    install(Authentication) {
        jwt(JWT_AUTH) {
            realm = "ktor-tasks"
            verifier(jwtService.verifier)

            // Токен берём из заголовка Authorization: Bearer ... или из ?token=...
            // (браузерный WebSocket не умеет отправлять свои заголовки)
            authHeader { call ->
                call.request.queryParameters["token"]?.let { HttpAuthHeader.Single("Bearer", it) }
                    ?: runCatching { call.request.parseAuthorizationHeader() }.getOrNull()
            }

            // Роль берём из БД, а не из токена: смена роли и удаление пользователя действуют сразу
            validate { credential ->
                val id = credential.payload.getClaim(JwtService.USER_ID_CLAIM).asInt()
                id?.let { users.findById(it) }?.let { UserPrincipal(it.id, it.username, it.role) }
            }

            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Требуется действительный JWT-токен"))
            }
        }
    }
}
