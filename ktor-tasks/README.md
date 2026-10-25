# ktor-tasks

Простой REST-сервер на Ktor (Kotlin) для управления списком задач.
Данные хранятся в памяти, после перезапуска сервера сбрасываются.

## Технологии

- Kotlin 2.1.20
- Ktor 3.1.3 (Netty)
- ContentNegotiation + kotlinx.serialization (JSON)
- StatusPages — централизованная обработка ошибок
- CallLogging — логирование запросов
- Swagger UI + OpenAPI 3
- Тесты: ktor-server-test-host + kotlin-test (JUnit 5)

## Запуск

Требуется JDK 17 или новее (Gradle 9 не запускается на более старых JDK —
проверьте `JAVA_HOME`).

```bash
./gradlew run          # Linux / macOS / Git Bash
gradlew.bat run        # Windows (cmd / PowerShell)
```

Сервер стартует на `http://localhost:8080`. При запуске создаются две демо-задачи.

## Swagger / OpenAPI

- Swagger UI: http://localhost:8080/swagger
  (адрес `http://localhost:8080/swagger/index.html` перенаправляет туда же)
- Спецификация OpenAPI: http://localhost:8080/swagger/documentation.yaml
- Исходник спецификации: `src/main/resources/openapi/documentation.yaml`

В Swagger UI описаны все маршруты, параметры, тело запроса, схемы `Task`, `NewTask`,
`ErrorResponse` и все коды ответов. Запросы можно отправлять прямо из браузера (кнопка «Try it out»).

## Маршруты

| Метод  | URL            | Описание                          | Успех            |
|--------|----------------|-----------------------------------|------------------|
| GET    | `/tasks`       | Список задач                      | 200 OK           |
| GET    | `/tasks/{id}`  | Задача по id                      | 200 OK           |
| POST   | `/tasks`       | Создать задачу                    | 201 Created      |
| DELETE | `/tasks/{id}`  | Удалить задачу                    | 204 No Content   |

### Query-параметры для `GET /tasks`

- `done` — `true` или `false`, фильтр по статусу
- `limit` — положительное число, максимум элементов в ответе

### Формат задачи

```json
{ "id": 1, "title": "Выучить Ktor", "done": false }
```

Тело `POST /tasks` (`id` назначает сервер, `done` необязателен):

```json
{ "title": "Новая задача", "done": false }
```

## Обработка ошибок

Маршруты сами не формируют ответы с ошибками — они бросают исключения,
а плагин StatusPages превращает их в ответ. Все ошибки возвращаются в JSON:

```json
{ "error": "Задача 99 не найдена" }
```

| Код | Источник                         | Когда                                                     |
|-----|----------------------------------|-----------------------------------------------------------|
| 400 | `ValidationException`            | `id` не число, неверный `done`/`limit`, пустой `title`    |
| 400 | `BadRequestException`            | невалидный JSON в теле запроса                            |
| 404 | `TaskNotFoundException`          | задачи с таким id нет                                     |
| 404 | неизвестный маршрут              | например `GET /unknown`                                   |
| 415 | `UnsupportedMediaTypeException`  | тело POST отправлено без `Content-Type: application/json` |
| 500 | любое другое исключение          | непредвиденная ошибка (стек пишется в лог)                |

## Логирование

Плагин CallLogging (уровень INFO) пишет в консоль строку на каждый запрос:
метод, путь, статус ответа и время обработки.

```
19:11:23.613 [eventLoopGroupProxy-4-3] INFO  i.k.s.Application - POST /tasks -> 201 (39 ms)
19:11:23.706 [eventLoopGroupProxy-4-4] INFO  i.k.s.Application - GET /tasks/999 -> 404 (38 ms)
```

Необработанные исключения (500) логируются на уровне ERROR со стеком.
Формат вывода настраивается в `src/main/resources/logback.xml`.

## Примеры (curl)

```bash
# все задачи
curl http://localhost:8080/tasks

# только выполненные, не больше 5
curl "http://localhost:8080/tasks?done=true&limit=5"

# одна задача
curl http://localhost:8080/tasks/1

# создать
curl -X POST http://localhost:8080/tasks \
  -H "Content-Type: application/json" \
  -d '{"title": "Купить молоко"}'

# удалить
curl -X DELETE http://localhost:8080/tasks/1

# ошибки
curl -i http://localhost:8080/tasks/abc     # 400
curl -i http://localhost:8080/tasks/999     # 404
curl -i "http://localhost:8080/tasks?limit=-1"  # 400
curl -i http://localhost:8080/unknown       # 404
```

(В Windows PowerShell удобнее использовать `curl.exe`, Postman или Swagger UI.
При передаче кириллицы прямо в аргументе `-d` консоль Windows может отправить её не в UTF-8 —
надёжнее положить тело в файл и отправить через `--data-binary @body.json`.)

## Тестирование

Тесты лежат в `src/test/kotlin/com/example/ApplicationTest.kt`. Используется `testApplication`
(сервер поднимается в памяти, без сети), каждый тест получает новый пустой `TaskRepository`.
Покрыты все маршруты: успешные случаи, ошибки 400 (неверные `done`/`limit`/`id`, невалидный JSON,
пустой `title`), 404 (несуществующая задача и маршрут), Content-Type JSON и доступность Swagger.

Запуск из консоли:

```bash
./gradlew test         # Linux / macOS / Git Bash
gradlew.bat test       # Windows (cmd / PowerShell)
```

HTML-отчёт: `build/reports/tests/test/index.html`.

Запуск из IntelliJ IDEA: откройте `ApplicationTest.kt` и нажмите зелёную стрелку рядом с классом
(все тесты) или с отдельным тестом. Либо в панели Gradle: `Tasks → verification → test`.

## Структура

```
src/main/kotlin/com/example/Main.kt             запуск, модели, исключения, плагины и маршруты
src/main/kotlin/com/example/TaskRepository.kt   хранилище задач в памяти
src/main/resources/openapi/documentation.yaml   описание API (OpenAPI 3)
src/main/resources/logback.xml                  настройки логирования
src/test/kotlin/com/example/ApplicationTest.kt  тесты
build.gradle.kts                                зависимости и плагины
```
