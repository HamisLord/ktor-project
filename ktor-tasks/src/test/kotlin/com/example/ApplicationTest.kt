package com.example

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {

    // Каждый тест получает своё чистое хранилище
    private fun testApp(block: suspend ApplicationTestBuilder.(TaskRepository) -> Unit) {
        val repository = TaskRepository()
        testApplication {
            application { module(repository) }
            block(repository)
        }
    }

    private suspend fun ApplicationTestBuilder.postJson(body: String): HttpResponse =
        client.post("/tasks") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private fun assertJson(response: HttpResponse) {
        assertTrue(
            response.contentType()?.match(ContentType.Application.Json) == true,
            "Ожидался JSON, получено ${response.contentType()}"
        )
    }

    private suspend fun assertError(response: HttpResponse, status: HttpStatusCode) {
        assertEquals(status, response.status)
        assertJson(response)
        val error = Json.decodeFromString<ErrorResponse>(response.bodyAsText())
        assertTrue(error.error.isNotBlank())
    }

    // --- GET /tasks ---

    @Test
    fun `GET tasks returns empty list for empty repository`() = testApp {
        val response = client.get("/tasks")
        assertEquals(HttpStatusCode.OK, response.status)
        assertJson(response)
        assertEquals(emptyList(), Json.decodeFromString<List<Task>>(response.bodyAsText()))
    }

    @Test
    fun `GET tasks returns all tasks sorted by id`() = testApp { repo ->
        repo.add("a", false)
        repo.add("b", true)
        val tasks = Json.decodeFromString<List<Task>>(client.get("/tasks").bodyAsText())
        assertEquals(listOf(Task(1, "a", false), Task(2, "b", true)), tasks)
    }

    @Test
    fun `GET tasks filters by done and applies limit`() = testApp { repo ->
        repo.add("a", true)
        repo.add("b", false)
        repo.add("c", true)

        val done = Json.decodeFromString<List<Task>>(client.get("/tasks?done=true").bodyAsText())
        assertEquals(listOf(1, 3), done.map { it.id })

        val notDone = Json.decodeFromString<List<Task>>(client.get("/tasks?done=false").bodyAsText())
        assertEquals(listOf(2), notDone.map { it.id })

        val limited = Json.decodeFromString<List<Task>>(client.get("/tasks?limit=2").bodyAsText())
        assertEquals(listOf(1, 2), limited.map { it.id })

        val both = Json.decodeFromString<List<Task>>(client.get("/tasks?done=true&limit=1").bodyAsText())
        assertEquals(listOf(1), both.map { it.id })
    }

    @Test
    fun `GET tasks with invalid done returns 400`() = testApp {
        assertError(client.get("/tasks?done=yes"), HttpStatusCode.BadRequest)
    }

    @Test
    fun `GET tasks with invalid limit returns 400`() = testApp {
        assertError(client.get("/tasks?limit=abc"), HttpStatusCode.BadRequest)
        assertError(client.get("/tasks?limit=0"), HttpStatusCode.BadRequest)
        assertError(client.get("/tasks?limit=-1"), HttpStatusCode.BadRequest)
    }

    // --- GET /tasks/{id} ---

    @Test
    fun `GET task by id returns task`() = testApp { repo ->
        repo.add("a", false)
        val response = client.get("/tasks/1")
        assertEquals(HttpStatusCode.OK, response.status)
        assertJson(response)
        assertEquals(Task(1, "a", false), Json.decodeFromString<Task>(response.bodyAsText()))
    }

    @Test
    fun `GET task with non-numeric id returns 400`() = testApp {
        assertError(client.get("/tasks/abc"), HttpStatusCode.BadRequest)
    }

    @Test
    fun `GET missing task returns 404`() = testApp {
        val response = client.get("/tasks/999")
        assertError(response, HttpStatusCode.NotFound)
        assertEquals(ErrorResponse("Задача 999 не найдена"), Json.decodeFromString(response.bodyAsText()))
    }

    // --- POST /tasks ---

    @Test
    fun `POST creates task with 201`() = testApp { repo ->
        val response = postJson("""{"title": "  Купить молоко  "}""")
        assertEquals(HttpStatusCode.Created, response.status)
        assertJson(response)
        assertEquals(Task(1, "Купить молоко", false), Json.decodeFromString<Task>(response.bodyAsText()))
        assertEquals(listOf(Task(1, "Купить молоко", false)), repo.all())
    }

    @Test
    fun `POST with done true creates done task`() = testApp {
        val task = Json.decodeFromString<Task>(postJson("""{"title": "x", "done": true}""").bodyAsText())
        assertEquals(true, task.done)
    }

    @Test
    fun `POST with invalid JSON returns 400`() = testApp {
        assertError(postJson("{not json"), HttpStatusCode.BadRequest)
        assertError(postJson("""{"done": true}"""), HttpStatusCode.BadRequest)
        assertError(postJson("""{"title": 123, "done": "maybe"}"""), HttpStatusCode.BadRequest)
    }

    @Test
    fun `POST with blank title returns 400`() = testApp { repo ->
        assertError(postJson("""{"title": ""}"""), HttpStatusCode.BadRequest)
        assertError(postJson("""{"title": "   "}"""), HttpStatusCode.BadRequest)
        assertEquals(emptyList(), repo.all())
    }

    // --- DELETE /tasks/{id} ---

    @Test
    fun `DELETE removes task with 204`() = testApp { repo ->
        repo.add("a", false)
        val response = client.delete("/tasks/1")
        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.bodyAsText())
        assertEquals(emptyList(), repo.all())
        assertError(client.get("/tasks/1"), HttpStatusCode.NotFound)
    }

    @Test
    fun `DELETE missing task returns 404`() = testApp {
        assertError(client.delete("/tasks/999"), HttpStatusCode.NotFound)
    }

    @Test
    fun `DELETE with non-numeric id returns 400`() = testApp {
        assertError(client.delete("/tasks/abc"), HttpStatusCode.BadRequest)
    }

    // --- прочее ---

    @Test
    fun `unknown route returns 404 JSON`() = testApp {
        assertError(client.get("/unknown"), HttpStatusCode.NotFound)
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
        assertTrue(response.bodyAsText().contains("openapi: 3"))
    }
}
