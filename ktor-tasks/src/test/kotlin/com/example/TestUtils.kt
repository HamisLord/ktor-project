package com.example

import com.example.config.AppConfig
import com.example.models.AuthResponse
import com.example.models.ErrorResponse
import com.example.plugins.AppJson
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

const val ADMIN = "admin"
const val ADMIN_PASSWORD = "admin123"

/** Каждый вызов — отдельная пустая БД H2 в памяти (режим совместимости с PostgreSQL). */
fun testConfig() = AppConfig(
    dbUrl = "jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    dbUser = "sa",
    dbPassword = "",
    jwtSecret = "test-secret",
    adminUsername = ADMIN,
    adminPassword = ADMIN_PASSWORD,
)

fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
    application { module(testConfig()) }
    block()
}

suspend fun ApplicationTestBuilder.send(
    method: HttpMethod,
    path: String,
    token: String? = null,
    json: String? = null,
): HttpResponse = client.request(path) {
    this.method = method
    token?.let { bearerAuth(it) }
    json?.let {
        contentType(ContentType.Application.Json)
        setBody(it)
    }
}

suspend fun ApplicationTestBuilder.register(username: String, password: String = "secret123"): AuthResponse {
    val response = send(HttpMethod.Post, "/auth/register", json = """{"username":"$username","password":"$password"}""")
    assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
    return response.decode()
}

suspend fun ApplicationTestBuilder.login(username: String, password: String): AuthResponse {
    val response = send(HttpMethod.Post, "/auth/login", json = """{"username":"$username","password":"$password"}""")
    assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
    return response.decode()
}

suspend fun ApplicationTestBuilder.adminToken(): String = login(ADMIN, ADMIN_PASSWORD).token

suspend inline fun <reified T> HttpResponse.decode(): T = AppJson.decodeFromString(bodyAsText())

fun assertJson(response: HttpResponse) {
    assertTrue(
        response.contentType()?.match(ContentType.Application.Json) == true,
        "Ожидался JSON, получено ${response.contentType()}"
    )
}

suspend fun assertError(response: HttpResponse, status: HttpStatusCode) {
    assertEquals(status, response.status, response.bodyAsText())
    assertJson(response)
    assertTrue(response.decode<ErrorResponse>().error.isNotBlank())
}
