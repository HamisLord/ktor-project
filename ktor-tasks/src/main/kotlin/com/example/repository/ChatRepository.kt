package com.example.repository

import com.example.db.ChatMessages
import com.example.db.dbQuery
import com.example.models.ChatMessage
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import java.time.Instant

class ChatRepository(private val database: Database) {

    suspend fun add(username: String, text: String): ChatMessage = dbQuery(database) {
        val now = System.currentTimeMillis()
        val id = ChatMessages.insertAndGetId {
            it[ChatMessages.username] = username
            it[ChatMessages.text] = text
            it[ChatMessages.sentAt] = now
        }
        ChatMessage(id.value, username, text, Instant.ofEpochMilli(now).toString())
    }

    /** Последние [limit] сообщений в хронологическом порядке. */
    suspend fun last(limit: Int): List<ChatMessage> = dbQuery(database) {
        ChatMessages.selectAll()
            .orderBy(ChatMessages.id, SortOrder.DESC)
            .limit(limit)
            .map { it.toMessage() }
            .reversed()
    }

    private fun ResultRow.toMessage() = ChatMessage(
        this[ChatMessages.id].value,
        this[ChatMessages.username],
        this[ChatMessages.text],
        Instant.ofEpochMilli(this[ChatMessages.sentAt]).toString(),
    )
}
