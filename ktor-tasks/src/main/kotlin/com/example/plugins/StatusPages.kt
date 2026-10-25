package com.example.plugins

import com.example.exceptions.ConflictException
import com.example.exceptions.EntityNotFoundException
import com.example.exceptions.ForbiddenException
import com.example.exceptions.UnauthorizedException
import com.example.exceptions.ValidationException
import com.example.models.ErrorResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ValidationException> { call, e -> call.error(HttpStatusCode.BadRequest, e.message) }
        exception<UnauthorizedException> { call, e -> call.error(HttpStatusCode.Unauthorized, e.message) }
        exception<ForbiddenException> { call, e -> call.error(HttpStatusCode.Forbidden, e.message) }
        exception<EntityNotFoundException> { call, e -> call.error(HttpStatusCode.NotFound, e.message) }
        exception<ConflictException> { call, e -> call.error(HttpStatusCode.Conflict, e.message) }
        exception<BadRequestException> { call, _ ->
            call.error(HttpStatusCode.BadRequest, "Некорректное тело запроса: проверьте JSON и обязательные поля")
        }
        exception<UnsupportedMediaTypeException> { call, _ ->
            call.error(HttpStatusCode.UnsupportedMediaType, "Ожидается Content-Type: application/json")
        }
        exception<Throwable> { call, e ->
            call.application.environment.log.error("Необработанная ошибка", e)
            call.error(HttpStatusCode.InternalServerError, "Внутренняя ошибка сервера")
        }
        status(HttpStatusCode.NotFound) { call, status ->
            call.error(status, "Маршрут ${call.request.path()} не найден")
        }
        status(HttpStatusCode.MethodNotAllowed) { call, status ->
            call.error(status, "Метод не поддерживается для ${call.request.path()}")
        }
    }
}

private suspend fun ApplicationCall.error(status: HttpStatusCode, message: String?) =
    respond(status, ErrorResponse(message ?: status.description))
