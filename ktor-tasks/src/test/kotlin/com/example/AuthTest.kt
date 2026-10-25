package com.example

import com.example.models.Role
import com.example.models.User
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthTest {

    @Test
    fun `register creates user with role user and returns token`() = testApp {
        val auth = register("alice")
        assertEquals("alice", auth.user.username)
        assertEquals(Role.USER, auth.user.role)
        assertTrue(auth.token.isNotBlank())
    }

    @Test
    fun `login returns token for valid credentials`() = testApp {
        register("alice", "secret123")
        val auth = login("alice", "secret123")
        assertEquals("alice", auth.user.username)
    }

    @Test
    fun `admin is created on startup`() = testApp {
        assertEquals(Role.ADMIN, login(ADMIN, ADMIN_PASSWORD).user.role)
    }

    @Test
    fun `login with wrong password or unknown user returns 401`() = testApp {
        register("alice", "secret123")
        assertError(
            send(HttpMethod.Post, "/auth/login", json = """{"username":"alice","password":"wrong"}"""),
            HttpStatusCode.Unauthorized
        )
        assertError(
            send(HttpMethod.Post, "/auth/login", json = """{"username":"nobody","password":"secret123"}"""),
            HttpStatusCode.Unauthorized
        )
    }

    @Test
    fun `register with duplicate username returns 409`() = testApp {
        register("alice")
        assertError(
            send(HttpMethod.Post, "/auth/register", json = """{"username":"alice","password":"secret123"}"""),
            HttpStatusCode.Conflict
        )
    }

    @Test
    fun `register validates username and password`() = testApp {
        assertError(
            send(HttpMethod.Post, "/auth/register", json = """{"username":"a","password":"secret123"}"""),
            HttpStatusCode.BadRequest
        )
        assertError(
            send(HttpMethod.Post, "/auth/register", json = """{"username":"bad name!","password":"secret123"}"""),
            HttpStatusCode.BadRequest
        )
        assertError(
            send(HttpMethod.Post, "/auth/register", json = """{"username":"alice","password":"123"}"""),
            HttpStatusCode.BadRequest
        )
        assertError(send(HttpMethod.Post, "/auth/register", json = "{oops"), HttpStatusCode.BadRequest)
    }

    @Test
    fun `me returns current user`() = testApp {
        val auth = register("alice")
        val response = send(HttpMethod.Get, "/auth/me", auth.token)
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(auth.user, response.decode<User>())
    }

    @Test
    fun `protected routes without token or with bad token return 401`() = testApp {
        assertError(send(HttpMethod.Get, "/tasks"), HttpStatusCode.Unauthorized)
        assertError(send(HttpMethod.Get, "/auth/me"), HttpStatusCode.Unauthorized)
        assertError(send(HttpMethod.Get, "/tasks", token = "not-a-jwt"), HttpStatusCode.Unauthorized)
    }

    @Test
    fun `token signed with another secret is rejected`() = testApp {
        val foreign = com.example.security.JwtService(testConfig().copy(jwtSecret = "other"))
            .createToken(User(1, ADMIN, Role.ADMIN))
        assertError(send(HttpMethod.Get, "/tasks", token = foreign), HttpStatusCode.Unauthorized)
    }

    @Test
    fun `token of deleted user is rejected`() = testApp {
        val alice = register("alice")
        assertEquals(
            HttpStatusCode.NoContent,
            send(HttpMethod.Delete, "/users/${alice.user.id}", adminToken()).status
        )
        assertError(send(HttpMethod.Get, "/tasks", alice.token), HttpStatusCode.Unauthorized)
    }
}
