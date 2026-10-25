package com.example.exceptions

/** Маршруты бросают эти исключения, а StatusPages превращает их в JSON-ответ с нужным кодом. */

class ValidationException(message: String) : RuntimeException(message) // 400

class UnauthorizedException(message: String) : RuntimeException(message) // 401

class ForbiddenException(message: String) : RuntimeException(message) // 403

class EntityNotFoundException(message: String) : RuntimeException(message) // 404

class ConflictException(message: String) : RuntimeException(message) // 409
