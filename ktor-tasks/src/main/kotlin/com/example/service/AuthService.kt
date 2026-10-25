package com.example.service

import com.example.exceptions.ConflictException
import com.example.exceptions.UnauthorizedException
import com.example.exceptions.ValidationException
import com.example.models.AuthResponse
import com.example.models.Role
import com.example.repository.UserRepository
import com.example.security.JwtService
import org.mindrot.jbcrypt.BCrypt

class AuthService(private val users: UserRepository, private val jwt: JwtService) {

    suspend fun register(username: String, password: String): AuthResponse {
        val name = username.trim()
        if (!USERNAME_REGEX.matches(name)) {
            throw ValidationException("username: 3–50 символов, латиница, цифры или _")
        }
        if (password.length < 6) {
            throw ValidationException("password должен быть не короче 6 символов")
        }
        if (users.findWithPasswordHash(name) != null) {
            throw ConflictException("Пользователь $name уже существует")
        }
        // при регистрации всегда роль user; admin назначается другим администратором
        val user = users.add(name, BCrypt.hashpw(password, BCrypt.gensalt()), Role.USER)
        return AuthResponse(jwt.createToken(user), user)
    }

    suspend fun login(username: String, password: String): AuthResponse {
        val (user, hash) = users.findWithPasswordHash(username.trim())
            ?: throw UnauthorizedException("Неверный логин или пароль")
        if (!BCrypt.checkpw(password, hash)) {
            throw UnauthorizedException("Неверный логин или пароль")
        }
        return AuthResponse(jwt.createToken(user), user)
    }

    /** Создаёт администратора при первом запуске, если его ещё нет. */
    suspend fun ensureAdmin(username: String, password: String) {
        if (users.findWithPasswordHash(username) == null) {
            users.add(username, BCrypt.hashpw(password, BCrypt.gensalt()), Role.ADMIN)
        }
    }

    private companion object {
        val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{3,50}$")
    }
}
