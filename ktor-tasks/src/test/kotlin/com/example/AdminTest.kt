package com.example

import com.example.models.Role
import com.example.models.Task
import com.example.models.User
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals

class AdminTest {

    @Test
    fun `admin gets list of users`() = testApp {
        val alice = register("alice").user
        val response = send(HttpMethod.Get, "/users", adminToken())
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(ADMIN, "alice"), response.decode<List<User>>().map { it.username })
        assertEquals(alice, response.decode<List<User>>().last())
    }

    @Test
    fun `user gets 403 on admin routes`() = testApp {
        val token = register("alice").token
        assertError(send(HttpMethod.Get, "/users", token), HttpStatusCode.Forbidden)
        assertError(send(HttpMethod.Patch, "/users/1/role", token, """{"role":"admin"}"""), HttpStatusCode.Forbidden)
        assertError(send(HttpMethod.Delete, "/users/1", token), HttpStatusCode.Forbidden)
        assertError(send(HttpMethod.Post, "/notifications", token, """{"message":"hi"}"""), HttpStatusCode.Forbidden)
    }

    @Test
    fun `admin promotes user and new role works immediately`() = testApp {
        val alice = register("alice")
        val response = send(HttpMethod.Patch, "/users/${alice.user.id}/role", adminToken(), """{"role":"admin"}""")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(Role.ADMIN, response.decode<User>().role)
        // тот же токен, но роль берётся из БД
        assertEquals(HttpStatusCode.OK, send(HttpMethod.Get, "/users", alice.token).status)
    }

    @Test
    fun `role change validation`() = testApp {
        val admin = login(ADMIN, ADMIN_PASSWORD)
        assertError(
            send(HttpMethod.Patch, "/users/${admin.user.id}/role", admin.token, """{"role":"user"}"""),
            HttpStatusCode.BadRequest
        )
        assertError(send(HttpMethod.Patch, "/users/999/role", admin.token, """{"role":"user"}"""), HttpStatusCode.NotFound)
        assertError(send(HttpMethod.Patch, "/users/2/role", admin.token, """{"role":"boss"}"""), HttpStatusCode.BadRequest)
    }

    @Test
    fun `admin deletes user together with tasks`() = testApp {
        val alice = register("alice")
        send(HttpMethod.Post, "/tasks", alice.token, """{"title":"a"}""")
        val admin = adminToken()
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Delete, "/users/${alice.user.id}", admin).status)
        assertEquals(emptyList(), send(HttpMethod.Get, "/tasks", admin).decode<List<Task>>())
        assertError(send(HttpMethod.Delete, "/users/${alice.user.id}", admin), HttpStatusCode.NotFound)
    }

    @Test
    fun `admin cannot delete himself`() = testApp {
        val admin = login(ADMIN, ADMIN_PASSWORD)
        assertError(send(HttpMethod.Delete, "/users/${admin.user.id}", admin.token), HttpStatusCode.BadRequest)
    }

    @Test
    fun `broadcast validation`() = testApp {
        val admin = adminToken()
        assertEquals(HttpStatusCode.Accepted, send(HttpMethod.Post, "/notifications", admin, """{"message":"hi"}""").status)
        assertError(send(HttpMethod.Post, "/notifications", admin, """{"message":"  "}"""), HttpStatusCode.BadRequest)
    }
}
