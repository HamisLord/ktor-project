package com.example.repository

import com.example.db.Users
import com.example.db.dbQuery
import com.example.models.Role
import com.example.models.User
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update

class UserRepository(private val database: Database) {

    suspend fun all(): List<User> = dbQuery(database) {
        Users.selectAll().orderBy(Users.id).map { it.toUser() }
    }

    suspend fun findById(id: Int): User? = dbQuery(database) {
        Users.selectAll().where { Users.id eq id }.singleOrNull()?.toUser()
    }

    /** Пользователь вместе с хешем пароля — нужен только для проверки при входе. */
    suspend fun findWithPasswordHash(username: String): Pair<User, String>? = dbQuery(database) {
        Users.selectAll().where { Users.username eq username }.singleOrNull()
            ?.let { it.toUser() to it[Users.passwordHash] }
    }

    suspend fun add(username: String, passwordHash: String, role: Role): User = dbQuery(database) {
        val id = Users.insertAndGetId {
            it[Users.username] = username
            it[Users.passwordHash] = passwordHash
            it[Users.role] = role
        }
        User(id.value, username, role)
    }

    suspend fun updateRole(id: Int, role: Role): Boolean = dbQuery(database) {
        Users.update({ Users.id eq id }) { it[Users.role] = role } > 0
    }

    suspend fun delete(id: Int): Boolean = dbQuery(database) {
        Users.deleteWhere { Users.id eq id } > 0
    }

    private fun ResultRow.toUser() = User(this[Users.id].value, this[Users.username], this[Users.role])
}
