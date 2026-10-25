package com.example

import com.example.models.Task
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskTest {

    private suspend fun ApplicationTestBuilder.createTask(token: String, title: String, done: Boolean = false): Task {
        val response = send(HttpMethod.Post, "/tasks", token, """{"title":"$title","done":$done}""")
        assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
        return response.decode()
    }

    private suspend fun ApplicationTestBuilder.listTasks(token: String, query: String = ""): List<Task> {
        val response = send(HttpMethod.Get, "/tasks$query", token)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        assertJson(response)
        return response.decode()
    }

    // --- успешные сценарии ---

    @Test
    fun `new user has empty task list`() = testApp {
        assertEquals(emptyList(), listTasks(register("alice").token))
    }

    @Test
    fun `create task returns 201 with trimmed title and owner`() = testApp {
        val alice = register("alice")
        val task = createTask(alice.token, "  Купить молоко  ")
        assertEquals("Купить молоко", task.title)
        assertEquals(false, task.done)
        assertEquals(alice.user.id, task.ownerId)
    }

    @Test
    fun `get task by id`() = testApp {
        val token = register("alice").token
        val task = createTask(token, "a")
        val response = send(HttpMethod.Get, "/tasks/${task.id}", token)
        assertEquals(HttpStatusCode.OK, response.status)
        assertJson(response)
        assertEquals(task, response.decode())
    }

    @Test
    fun `filter by done and limit`() = testApp {
        val token = register("alice").token
        val a = createTask(token, "a", done = true)
        val b = createTask(token, "b", done = false)
        val c = createTask(token, "c", done = true)

        assertEquals(listOf(a, b, c), listTasks(token))
        assertEquals(listOf(a, c), listTasks(token, "?done=true"))
        assertEquals(listOf(b), listTasks(token, "?done=false"))
        assertEquals(listOf(a, b), listTasks(token, "?limit=2"))
        assertEquals(listOf(a), listTasks(token, "?done=true&limit=1"))
    }

    @Test
    fun `update task`() = testApp {
        val token = register("alice").token
        val task = createTask(token, "a")
        val response = send(HttpMethod.Put, "/tasks/${task.id}", token, """{"title":"b","done":true}""")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(task.copy(title = "b", done = true), response.decode())
        assertEquals(task.copy(title = "b", done = true), send(HttpMethod.Get, "/tasks/${task.id}", token).decode())
    }

    @Test
    fun `delete task returns 204 and task disappears`() = testApp {
        val token = register("alice").token
        val task = createTask(token, "a")
        val response = send(HttpMethod.Delete, "/tasks/${task.id}", token)
        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.bodyAsText())
        assertError(send(HttpMethod.Get, "/tasks/${task.id}", token), HttpStatusCode.NotFound)
    }

    // --- роли ---

    @Test
    fun `user sees only own tasks, admin sees all`() = testApp {
        val alice = register("alice").token
        val bob = register("bob").token
        val aliceTask = createTask(alice, "alice task")
        val bobTask = createTask(bob, "bob task")

        assertEquals(listOf(aliceTask), listTasks(alice))
        assertEquals(listOf(bobTask), listTasks(bob))
        assertEquals(listOf(aliceTask, bobTask), listTasks(adminToken()))
    }

    @Test
    fun `user cannot read, update or delete foreign task`() = testApp {
        val alice = register("alice").token
        val bob = register("bob").token
        val task = createTask(alice, "secret")

        assertError(send(HttpMethod.Get, "/tasks/${task.id}", bob), HttpStatusCode.Forbidden)
        assertError(send(HttpMethod.Put, "/tasks/${task.id}", bob, """{"title":"x"}"""), HttpStatusCode.Forbidden)
        assertError(send(HttpMethod.Delete, "/tasks/${task.id}", bob), HttpStatusCode.Forbidden)
        assertEquals(listOf(task), listTasks(alice))
    }

    @Test
    fun `admin can update and delete any task`() = testApp {
        val alice = register("alice").token
        val admin = adminToken()
        val task = createTask(alice, "a")

        assertEquals(HttpStatusCode.OK, send(HttpMethod.Put, "/tasks/${task.id}", admin, """{"title":"b"}""").status)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Delete, "/tasks/${task.id}", admin).status)
        assertEquals(emptyList(), listTasks(alice))
    }

    // --- ошибки ---

    @Test
    fun `invalid done or limit returns 400`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Get, "/tasks?done=yes", token), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Get, "/tasks?limit=abc", token), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Get, "/tasks?limit=0", token), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Get, "/tasks?limit=-1", token), HttpStatusCode.BadRequest)
    }

    @Test
    fun `non-numeric id returns 400`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Get, "/tasks/abc", token), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Put, "/tasks/abc", token, """{"title":"x"}"""), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Delete, "/tasks/abc", token), HttpStatusCode.BadRequest)
    }

    @Test
    fun `missing task returns 404`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Get, "/tasks/999", token), HttpStatusCode.NotFound)
        assertError(send(HttpMethod.Put, "/tasks/999", token, """{"title":"x"}"""), HttpStatusCode.NotFound)
        assertError(send(HttpMethod.Delete, "/tasks/999", token), HttpStatusCode.NotFound)
    }

    @Test
    fun `invalid JSON returns 400`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Post, "/tasks", token, "{not json"), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Post, "/tasks", token, """{"done": true}"""), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Post, "/tasks", token, """{"title":"x","done":"maybe"}"""), HttpStatusCode.BadRequest)
    }

    @Test
    fun `blank or too long title returns 400`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Post, "/tasks", token, """{"title":""}"""), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Post, "/tasks", token, """{"title":"   "}"""), HttpStatusCode.BadRequest)
        assertError(send(HttpMethod.Post, "/tasks", token, """{"title":"${"x".repeat(201)}"}"""), HttpStatusCode.BadRequest)
        assertEquals(emptyList(), listTasks(token))
    }
}
