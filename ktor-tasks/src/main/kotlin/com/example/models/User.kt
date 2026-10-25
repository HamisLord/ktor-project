package com.example.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Role {
    @SerialName("admin") ADMIN,
    @SerialName("user") USER,
}

/** Пользователь без пароля — то, что можно отдавать наружу. */
@Serializable
data class User(val id: Int, val username: String, val role: Role)

@Serializable
data class RegisterRequest(val username: String, val password: String)

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val user: User)

@Serializable
data class RoleRequest(val role: Role)
