package com.example.config

import java.net.URI

/** Все настройки приложения. Читаются из переменных окружения, в тестах создаются вручную. */
data class AppConfig(
    val port: Int = 8080,
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val jwtSecret: String,
    val jwtIssuer: String = "ktor-tasks",
    val jwtAudience: String = "ktor-tasks-users",
    val jwtTtlMs: Long = 24 * 60 * 60 * 1000L,
    val adminUsername: String = "admin",
    val adminPassword: String = "admin123",
) {
    companion object {
        const val DEFAULT_JWT_SECRET = "dev-secret-change-me"

        fun fromEnv(env: Map<String, String> = System.getenv()): AppConfig {
            // Heroku / Render отдают одну строку DATABASE_URL, docker-compose и локальный запуск — DB_URL/DB_USER/DB_PASSWORD
            val (url, user, password) = env["DATABASE_URL"]
                ?.let { parseDatabaseUrl(it, env["DB_SSLMODE"] ?: "require") }
                ?: Triple(
                    env["DB_URL"] ?: "jdbc:postgresql://localhost:5432/tasks",
                    env["DB_USER"] ?: "postgres",
                    env["DB_PASSWORD"] ?: "postgres",
                )

            return AppConfig(
                port = env["PORT"]?.toIntOrNull() ?: 8080,
                dbUrl = url,
                dbUser = user,
                dbPassword = password,
                jwtSecret = env["JWT_SECRET"] ?: DEFAULT_JWT_SECRET,
                adminUsername = env["ADMIN_USERNAME"] ?: "admin",
                adminPassword = env["ADMIN_PASSWORD"] ?: "admin123",
            )
        }

        /** postgres://user:pass@host:5432/db -> (jdbc:postgresql://host:5432/db?sslmode=..., user, pass) */
        fun parseDatabaseUrl(databaseUrl: String, sslMode: String): Triple<String, String, String> {
            val uri = URI(databaseUrl)
            val (user, password) = (uri.userInfo ?: "").split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val port = if (uri.port == -1) 5432 else uri.port
            val query = uri.query ?: "sslmode=$sslMode"
            return Triple("jdbc:postgresql://${uri.host}:$port${uri.path}?$query", user, password)
        }
    }
}
