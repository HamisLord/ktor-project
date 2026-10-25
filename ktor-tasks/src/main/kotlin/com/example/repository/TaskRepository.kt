package com.example.repository

import com.example.db.Tasks
import com.example.db.dbQuery
import com.example.models.Task
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.andWhere
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update

class TaskRepository(private val database: Database) {

    /** ownerId = null — задачи всех пользователей (для admin). */
    suspend fun find(ownerId: Int?, done: Boolean?, limit: Int?): List<Task> = dbQuery(database) {
        val query = Tasks.selectAll()
        if (ownerId != null) query.andWhere { Tasks.ownerId eq ownerId }
        if (done != null) query.andWhere { Tasks.done eq done }
        query.orderBy(Tasks.id)
        if (limit != null) query.limit(limit)
        query.map { it.toTask() }
    }

    suspend fun get(id: Int): Task? = dbQuery(database) {
        Tasks.selectAll().where { Tasks.id eq id }.singleOrNull()?.toTask()
    }

    suspend fun add(title: String, done: Boolean, ownerId: Int): Task = dbQuery(database) {
        val id = Tasks.insertAndGetId {
            it[Tasks.title] = title
            it[Tasks.done] = done
            it[Tasks.ownerId] = ownerId
        }
        Task(id.value, title, done, ownerId)
    }

    suspend fun update(id: Int, title: String, done: Boolean): Boolean = dbQuery(database) {
        Tasks.update({ Tasks.id eq id }) {
            it[Tasks.title] = title
            it[Tasks.done] = done
        } > 0
    }

    suspend fun delete(id: Int): Boolean = dbQuery(database) {
        Tasks.deleteWhere { Tasks.id eq id } > 0
    }

    private fun ResultRow.toTask() =
        Task(this[Tasks.id].value, this[Tasks.title], this[Tasks.done], this[Tasks.ownerId].value)
}
