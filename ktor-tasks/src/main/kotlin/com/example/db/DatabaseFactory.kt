package com.example.db

import com.example.config.AppConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction

object DatabaseFactory {
    /** Открывает пул соединений и создаёт таблицы, если их ещё нет. */
    fun connect(config: AppConfig): Pair<Database, HikariDataSource> {
        val dataSource = HikariDataSource(HikariConfig().apply {
            jdbcUrl = config.dbUrl
            username = config.dbUser
            password = config.dbPassword
            maximumPoolSize = 5
        })
        val database = Database.connect(dataSource)
        transaction(database) {
            SchemaUtils.create(Users, Tasks, ChatMessages)
        }
        return database to dataSource
    }
}

/** Запрос к БД из корутины: выполняется в пуле потоков IO, чтобы не блокировать сервер. */
suspend fun <T> dbQuery(database: Database, block: () -> T): T =
    newSuspendedTransaction(Dispatchers.IO, database) { block() }
