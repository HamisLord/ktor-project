# ktor-tasks

Простой REST-сервер на Ktor (Kotlin) для управления списком задач.
Данные хранятся в памяти, после перезапуска сервера сбрасываются.

## Технологии

- Kotlin 2.1.20
- Ktor 3.1.3 (Netty)
- ContentNegotiation + kotlinx.serialization (JSON)

## Запуск

Требуется JDK 17 или новее.

```bash
./gradlew run          # Linux / macOS
gradlew.bat run        # Windows
```

Сервер стартует на `http://localhost:8080`.

> Если в проекте нет `gradlew`, откройте его в IntelliJ IDEA (она создаст Gradle wrapper)
> или выполните `gradle wrapper` при установленном Gradle.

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

### Формат ошибки

```json
{ "error": "Задача 99 не найдена" }
```

| Код | Когда                                                                 |
|-----|-----------------------------------------------------------------------|
| 400 | `id` не число, неверный `done`/`limit`, невалидный JSON, пустой title |
| 404 | задачи с таким id нет                                                 |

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
```

(В Windows PowerShell удобнее использовать `curl.exe` или Postman.)

## Структура

```
src/main/kotlin/com/example/Main.kt   сервер, модели и маршруты
src/main/resources/logback.xml        настройки логирования
build.gradle.kts                      зависимости и плагины
```
