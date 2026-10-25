package com.example.security

import com.example.exceptions.ForbiddenException
import com.example.exceptions.UnauthorizedException
import com.example.models.Role
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.principal

/** Текущий пользователь запроса. Создаётся при проверке JWT (см. plugins/Security.kt). */
data class UserPrincipal(val id: Int, val username: String, val role: Role) {
    val isAdmin get() = role == Role.ADMIN
}

fun ApplicationCall.currentUser(): UserPrincipal =
    principal<UserPrincipal>() ?: throw UnauthorizedException("Требуется авторизация")

/** Проверка роли: бросает 403, если пользователь не admin. */
fun ApplicationCall.requireAdmin(): UserPrincipal {
    val user = currentUser()
    if (!user.isAdmin) throw ForbiddenException("Доступно только для роли admin")
    return user
}
