package com.example

import com.example.config.AppConfig
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MiscTest {

    @Test
    fun `unknown route returns 404 JSON`() = testApp {
        assertError(send(HttpMethod.Get, "/unknown"), HttpStatusCode.NotFound)
    }

    @Test
    fun `health check is public`() = testApp {
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertJson(response)
    }

    @Test
    fun `swagger UI is available`() = testApp {
        val response = client.get("/swagger/index.html")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("swagger", ignoreCase = true))
    }

    @Test
    fun `openapi documentation is served`() = testApp {
        val response = client.get("/swagger/documentation.yaml")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("bearerAuth"))
    }

    @Test
    fun `demo page is served at root`() = testApp {
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("Ktor Tasks"))
    }

    @Test
    fun `heroku DATABASE_URL is converted to JDBC`() {
        val (url, user, password) = AppConfig.parseDatabaseUrl("postgres://u:p%40ss@db.example.com:5433/tasks", "require")
        assertEquals("jdbc:postgresql://db.example.com:5433/tasks?sslmode=require", url)
        assertEquals("u", user)
        assertEquals("p@ss", password) // спецсимволы в URL закодированы, драйверу нужен исходный пароль

        val (renderUrl) = AppConfig.parseDatabaseUrl("postgresql://u:p@host/db", "disable")
        assertEquals("jdbc:postgresql://host:5432/db?sslmode=disable", renderUrl)
    }

    @Test
    fun `config is read from environment`() {
        val config = AppConfig.fromEnv(
            mapOf("PORT" to "9000", "DB_URL" to "jdbc:postgresql://db:5432/x", "JWT_SECRET" to "s", "ADMIN_PASSWORD" to "pw")
        )
        assertEquals(9000, config.port)
        assertEquals("jdbc:postgresql://db:5432/x", config.dbUrl)
        assertEquals("s", config.jwtSecret)
        assertEquals("pw", config.adminPassword)
    }
}
