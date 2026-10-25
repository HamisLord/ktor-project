package com.example.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.example.config.AppConfig
import com.example.models.User
import java.util.Date

class JwtService(private val config: AppConfig) {
    private val algorithm = Algorithm.HMAC256(config.jwtSecret)

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

    fun createToken(user: User): String = JWT.create()
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .withClaim(USER_ID_CLAIM, user.id)
        .withClaim("username", user.username)
        .withClaim("role", user.role.name.lowercase())
        .withExpiresAt(Date(System.currentTimeMillis() + config.jwtTtlMs))
        .sign(algorithm)

    companion object {
        const val USER_ID_CLAIM = "userId"
    }
}
