package com.example.routes

import com.example.exceptions.ValidationException
import io.ktor.server.application.ApplicationCall

fun ApplicationCall.idParameter(): Int =
    parameters["id"]?.toIntOrNull() ?: throw ValidationException("id должен быть числом")

/** Необязательный положительный query-параметр (например, limit). */
fun ApplicationCall.positiveIntQuery(name: String): Int? {
    val value = request.queryParameters[name] ?: return null
    val number = value.toIntOrNull()
    if (number == null || number <= 0) throw ValidationException("Параметр $name должен быть положительным числом")
    return number
}
