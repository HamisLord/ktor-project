package com.example.db

import com.example.models.Role
import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.ReferenceOption

object Users : IntIdTable("users") {
    val username = varchar("username", 50).uniqueIndex()
    val passwordHash = varchar("password_hash", 100)
    val role = enumerationByName("role", 10, Role::class)
}

object Tasks : IntIdTable("tasks") {
    val title = varchar("title", 200)
    val done = bool("done").default(false)
    val ownerId = reference("owner_id", Users, onDelete = ReferenceOption.CASCADE)
}

object ChatMessages : IntIdTable("chat_messages") {
    val username = varchar("username", 50)
    val text = varchar("text", 1000)
    val sentAt = long("sent_at") // epoch millis
}
