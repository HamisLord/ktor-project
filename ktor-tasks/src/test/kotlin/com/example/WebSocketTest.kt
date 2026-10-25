package com.example

import com.example.models.ChatEvent
import com.example.models.ChatMessage
import com.example.models.Notification
import com.example.plugins.AppJson
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class WebSocketTest {

    private fun ApplicationTestBuilder.wsClient() = createClient { install(WebSockets) }

    private suspend fun DefaultClientWebSocketSession.nextText(): String =
        withTimeout(5_000) { (incoming.receive() as Frame.Text).readText() }

    private suspend fun DefaultClientWebSocketSession.nextChat(): ChatEvent = AppJson.decodeFromString(nextText())

    private suspend fun DefaultClientWebSocketSession.nextNotification(): Notification =
        AppJson.decodeFromString(nextText())

    @Test
    fun `chat message is broadcast and saved to history`() = testApp {
        val token = register("alice").token
        wsClient().webSocket("/ws/chat?token=$token") {
            assertEquals(ChatEvent("system", "alice вошёл в чат", sentAt = ""), nextChat().copy(sentAt = ""))
            send(Frame.Text("Привет!"))
            val event = nextChat()
            assertEquals("message", event.type)
            assertEquals("alice", event.username)
            assertEquals("Привет!", event.text)
        }
        val history = send(HttpMethod.Get, "/chat/messages", token).decode<List<ChatMessage>>()
        assertEquals(listOf("alice" to "Привет!"), history.map { it.username to it.text })
    }

    @Test
    fun `chat delivers messages between two users`() = testApp {
        val alice = register("alice").token
        val bob = register("bob").token
        val client = wsClient()

        client.webSocket("/ws/chat?token=$bob") {
            val bobSession = this
            assertEquals("bob вошёл в чат", nextChat().text)

            client.webSocket("/ws/chat?token=$alice") {
                assertEquals("alice вошёл в чат", nextChat().text)
                assertEquals("alice вошёл в чат", bobSession.nextChat().text)

                send(Frame.Text("Привет, Боб"))
                val received = bobSession.nextChat()
                assertEquals("message", received.type)
                assertEquals("alice", received.username)
                assertEquals("Привет, Боб", received.text)
            }
        }
    }

    @Test
    fun `chat rejects too long message`() = testApp {
        val token = register("alice").token
        wsClient().webSocket("/ws/chat?token=$token") {
            nextChat()
            send(Frame.Text("x".repeat(1001)))
            assertEquals("error", nextChat().type)
        }
    }

    @Test
    fun `websocket without valid token is rejected`() = testApp {
        val client = wsClient()
        assertFails { client.webSocket("/ws/chat") { } }
        assertFails { client.webSocket("/ws/notifications?token=bad") { } }
    }

    @Test
    fun `owner and admin get task notifications, other user does not`() = testApp {
        val alice = register("alice").token
        val bob = register("bob").token
        val admin = adminToken()
        val client = wsClient()

        client.webSocket("/ws/notifications?token=$admin") {
            val adminSession = this
            assertEquals("connected", nextNotification().type)

            client.webSocket("/ws/notifications?token=$bob") {
                val bobSession = this
                assertEquals("connected", nextNotification().type)

                client.webSocket("/ws/notifications?token=$alice") {
                    assertEquals("connected", nextNotification().type)

                    val created = send(HttpMethod.Post, "/tasks", alice, """{"title":"Задача"}""")
                    assertEquals(HttpStatusCode.Created, created.status)

                    val forAlice = nextNotification()
                    assertEquals("task_created", forAlice.type)
                    assertEquals("Задача", forAlice.task?.title)
                    assertEquals("task_created", adminSession.nextNotification().type)

                    // bob получает только общую рассылку, а не событие по чужой задаче
                    send(HttpMethod.Post, "/notifications", admin, """{"message":"Всем привет"}""")
                    val forBob = bobSession.nextNotification()
                    assertEquals("broadcast", forBob.type)
                    assertEquals("Всем привет", forBob.message)
                    assertTrue(forBob.task == null)
                }
            }
        }
    }

    @Test
    fun `online list shows connected chat users`() = testApp {
        val token = register("alice").token
        wsClient().webSocket("/ws/chat?token=$token") {
            nextChat()
            assertEquals(listOf("alice"), send(HttpMethod.Get, "/chat/online", token).decode<List<String>>())
        }
    }
}
