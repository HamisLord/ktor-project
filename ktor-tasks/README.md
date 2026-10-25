# ktor-tasks

REST API для управления задачами на Ktor (Kotlin):

- **PostgreSQL** (Exposed + HikariCP) — пользователи, задачи и сообщения чата хранятся в БД;
- **JWT-авторизация** и **роли** `admin` / `user`;
- **WebSocket**: чат (`/ws/chat`) и оповещения в реальном времени (`/ws/notifications`);
- **Swagger UI** с полным описанием API;
- централизованная обработка ошибок (StatusPages) и логирование запросов (CallLogging);
- **Docker** / docker-compose и готовая конфигурация для **Heroku** (`heroku.yml`);
- 44 автотеста (`./gradlew test`).

## Технологии

| Что               | Чем                                                        |
|-------------------|------------------------------------------------------------|
| Язык / сервер     | Kotlin 2.1.20, Ktor 3.1.3 (Netty)                          |
| JSON              | kotlinx.serialization                                       |
| БД                | PostgreSQL 16, Exposed 0.61, HikariCP, (H2 — только в тестах) |
| Авторизация       | ktor-server-auth-jwt, пароли — BCrypt                      |
| Реальное время    | ktor-server-websockets                                     |
| Документация API  | ktor-server-swagger, OpenAPI 3                             |
| Тесты             | ktor-server-test-host, kotlin-test (JUnit 5)               |
| Деплой            | Docker, docker-compose, Heroku (container stack)           |

## Структура проекта

```
src/main/kotlin/com/example/
├── Application.kt            точка входа: main() и Application.module(config) — сборка зависимостей
├── config/AppConfig.kt       настройки из переменных окружения (PORT, DATABASE_URL, JWT_SECRET, ...)
├── db/                       таблицы Exposed и подключение к БД (пул HikariCP, создание схемы)
├── models/                   DTO: Task, User, Role, запросы/ответы, события WebSocket
├── exceptions/               исключения -> HTTP-коды (400/401/403/404/409)
├── repository/               доступ к данным: UserRepository, TaskRepository, ChatRepository
├── security/                 JwtService (выпуск/проверка токенов), UserPrincipal, проверка ролей
├── service/                  AuthService (регистрация, вход), NotificationService (оповещения)
├── websocket/ConnectionHub   список WebSocket-сессий и рассылка
├── plugins/                  настройка плагинов Ktor: JSON, логи, ошибки, JWT, WebSockets, маршруты
└── routes/                   маршруты: auth, tasks, users (admin), chat + WebSocket
src/main/resources/
├── openapi/documentation.yaml   спецификация OpenAPI 3
├── static/index.html            демо-страница: вход, задачи, чат, оповещения
└── logback.xml                  настройки логирования
src/test/kotlin/com/example/  тесты (Auth, Task, Admin, WebSocket, Misc)
Dockerfile, docker-compose.yml, heroku.yml, .env.example
```

Поток запроса: `routes` → `service`/`repository` → `db`. Маршруты не формируют ответы с ошибками сами,
а бросают исключения из `exceptions/` — их превращает в JSON плагин StatusPages.

## Быстрый старт (Docker)

Нужен только Docker Desktop.

```bash
docker compose up -d --build
```

Первая сборка образа занимает около 5 минут (в контейнере скачиваются Gradle и все зависимости),
повторные — быстрее за счёт кеша слоёв.

- демо-страница: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger
- администратор по умолчанию: `admin` / `admin123`

Остановить: `docker compose down` (данные сохраняются в volume `pgdata`; удалить их — `docker compose down -v`).

## Запуск без Docker

Нужны JDK 17+ (Gradle 9 на более старых JDK не запускается — проверьте `JAVA_HOME`) и PostgreSQL.

1. Создайте базу: `createdb -U postgres tasks` (или через pgAdmin).
2. Задайте переменные окружения (значения по умолчанию указаны в скобках):

   | Переменная       | Назначение                                        | По умолчанию                             |
   |------------------|---------------------------------------------------|------------------------------------------|
   | `PORT`           | порт сервера                                      | `8080`                                   |
   | `DB_URL`         | JDBC-адрес БД                                     | `jdbc:postgresql://localhost:5432/tasks` |
   | `DB_USER`        | пользователь БД                                   | `postgres`                               |
   | `DB_PASSWORD`    | пароль БД                                         | `postgres`                               |
   | `DATABASE_URL`   | вместо трёх предыдущих: `postgres://user:pass@host:port/db` (Heroku/Render) | —  |
   | `DB_SSLMODE`     | sslmode для `DATABASE_URL`                         | `require`                                |
   | `JWT_SECRET`     | секрет подписи JWT — **обязательно смените**      | `dev-secret-change-me`                   |
   | `ADMIN_USERNAME` | логин администратора, создаётся при первом старте | `admin`                                  |
   | `ADMIN_PASSWORD` | пароль администратора                             | `admin123`                               |

3. Запустите:

   ```bash
   ./gradlew run          # Linux / macOS / Git Bash
   gradlew.bat run        # Windows (cmd / PowerShell)
   ```

Таблицы создаются автоматически при старте.

## Авторизация и роли

1. `POST /auth/register` `{"username":"alice","password":"secret123"}` → `201 {"token": "...", "user": {...}}`
   (при регистрации всегда роль `user`).
2. `POST /auth/login` → `200 {"token": "...", "user": {...}}`.
3. Токен передаётся в заголовке `Authorization: Bearer <token>` (для WebSocket — в `?token=<token>`).
   Срок действия — 24 часа.

Роль берётся из БД при каждом запросе, поэтому смена роли или удаление пользователя действуют сразу,
даже для уже выданного токена.

| Возможность                                     | user                 | admin |
|-------------------------------------------------|----------------------|-------|
| Задачи: список, просмотр, создание, изменение, удаление | только свои  | все   |
| Чат и история чата                              | да                   | да    |
| Оповещения о задачах                            | о своих              | обо всех |
| `GET /users`, `PATCH /users/{id}/role`, `DELETE /users/{id}` | 403     | да    |
| `POST /notifications` (рассылка всем)           | 403                  | да    |

## Маршруты

| Метод  | URL                   | Доступ  | Описание                                    | Успех |
|--------|-----------------------|---------|---------------------------------------------|-------|
| GET    | `/health`             | все     | проверка работы сервера                     | 200   |
| POST   | `/auth/register`      | все     | регистрация                                 | 201   |
| POST   | `/auth/login`         | все     | вход, получение JWT                         | 200   |
| GET    | `/auth/me`            | JWT     | текущий пользователь                        | 200   |
| GET    | `/tasks?done=&limit=` | JWT     | список задач                                | 200   |
| GET    | `/tasks/{id}`         | JWT     | задача по id                                | 200   |
| POST   | `/tasks`              | JWT     | создать задачу `{"title": "...", "done": false}` | 201 |
| PUT    | `/tasks/{id}`         | JWT     | изменить задачу                             | 200   |
| DELETE | `/tasks/{id}`         | JWT     | удалить задачу                              | 204   |
| GET    | `/users`              | admin   | все пользователи                            | 200   |
| PATCH  | `/users/{id}/role`    | admin   | назначить роль `{"role": "admin"}`          | 200   |
| DELETE | `/users/{id}`         | admin   | удалить пользователя (вместе с задачами)    | 204   |
| POST   | `/notifications`      | admin   | рассылка `{"message": "..."}`               | 202   |
| GET    | `/chat/messages?limit=` | JWT   | история чата (до 200 сообщений)             | 200   |
| GET    | `/chat/online`        | JWT     | кто сейчас в чате                           | 200   |
| WS     | `/ws/chat?token=`     | JWT     | чат                                         | 101   |
| WS     | `/ws/notifications?token=` | JWT | оповещения                                 | 101   |

Подробное описание с примерами — в Swagger UI.

## Swagger / OpenAPI

- Swagger UI: http://localhost:8080/swagger (`/swagger/index.html` перенаправляет туда же)
- Спецификация: http://localhost:8080/swagger/documentation.yaml
  (исходник — `src/main/resources/openapi/documentation.yaml`)

Как вызывать защищённые маршруты из Swagger: выполните `POST /auth/login`, скопируйте `token`,
нажмите **Authorize** и вставьте токен.

## WebSocket

Токен передаётся в query-параметре, потому что браузерный `WebSocket` не умеет отправлять свои заголовки.
Без токена или с неверным токеном handshake завершается кодом 401.

**Чат** — `ws://localhost:8080/ws/chat?token=<JWT>`

- клиент отправляет обычный текст (до 1000 символов);
- сервер рассылает всем участникам:
  `{"type":"message","id":7,"username":"alice","text":"Привет","sentAt":"2026-10-25T12:00:00Z"}`;
- системные события: `{"type":"system","text":"alice вошёл в чат",...}`, ошибки: `{"type":"error",...}`;
- сообщения сохраняются в БД, история доступна через `GET /chat/messages`.

**Оповещения** — `ws://localhost:8080/ws/notifications?token=<JWT>`

- сразу после подключения: `{"type":"connected",...}`;
- `task_created` / `task_updated` / `task_deleted` с объектом `task` — получают владелец задачи и все админы;
- `broadcast` — рассылка администратора через `POST /notifications`, получают все подключённые.

**Как проверить:**

- откройте http://localhost:8080 в двух окнах (одно — обычное, второе — инкогнито), войдите разными
  пользователями и пишите в чат / создавайте задачи;
- или из консоли через [websocat](https://github.com/vi/websocat):

  ```bash
  websocat "ws://localhost:8080/ws/chat?token=<JWT>"
  ```

- или в Postman: New → WebSocket.

## Формат ошибок

Все ошибки возвращаются в JSON:

```json
{ "error": "Задача 999 не найдена" }
```

| Код | Когда                                                                          |
|-----|--------------------------------------------------------------------------------|
| 400 | неверный `id`/`done`/`limit`, невалидный JSON, пустой `title`, слабый пароль    |
| 401 | нет токена, токен неверный/просрочен, неверный логин или пароль                |
| 403 | чужая задача или маршрут только для `admin`                                    |
| 404 | задача/пользователь не найдены, неизвестный маршрут                             |
| 409 | пользователь с таким именем уже существует                                      |
| 415 | тело запроса отправлено без `Content-Type: application/json`                    |
| 500 | непредвиденная ошибка (стек пишется в лог)                                      |

## Логирование

Плагин CallLogging (уровень INFO) пишет строку на каждый запрос: метод, путь, статус и время обработки.
Query-строка в лог не попадает, чтобы туда не утекал JWT из `?token=`.

```
12:00:01.123 [eventLoopGroupProxy-4-1] INFO  i.k.s.Application - POST /auth/login -> 200 (85 ms)
12:00:02.456 [eventLoopGroupProxy-4-2] INFO  i.k.s.Application - GET /tasks/999 -> 404 (3 ms)
```

## Примеры (curl)

```bash
# вход администратора, токен — в переменную (нужен jq)
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | jq -r .token)

# создать задачу
curl -X POST http://localhost:8080/tasks \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"title": "Купить молоко"}'

# список выполненных задач, не больше 5
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/tasks?done=true&limit=5"

# изменить, удалить
curl -X PUT -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"title": "Купить молоко", "done": true}' http://localhost:8080/tasks/1
curl -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8080/tasks/1

# админские маршруты
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/users
curl -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"message": "Всем привет"}' http://localhost:8080/notifications
```

В Windows PowerShell используйте `curl.exe`. Кириллицу из аргумента `-d` консоль Windows может отправить
не в UTF-8, поэтому надёжнее положить тело в файл и отправить через `--data-binary @body.json`.

## Тестирование

Тесты используют `testApplication` (сервер в памяти, без сети) и H2 в режиме совместимости с PostgreSQL —
каждый тест получает новую пустую базу, установленный PostgreSQL для тестов не нужен.

| Файл                 | Что проверяется                                                                 |
|----------------------|---------------------------------------------------------------------------------|
| `AuthTest.kt`        | регистрация, вход, 401 без токена / с чужим токеном / для удалённого пользователя, 409, валидация |
| `TaskTest.kt`        | CRUD задач, фильтры, 400/403/404, user видит только свои задачи, admin — все    |
| `AdminTest.kt`       | маршруты только для admin (403 для user), смена ролей, удаление пользователей   |
| `WebSocketTest.kt`   | чат между двумя пользователями, история, оповещения владельцу и админу, отказ без токена |
| `MiscTest.kt`        | 404 неизвестного маршрута, Swagger, `/health`, демо-страница, разбор `DATABASE_URL` |

```bash
./gradlew test         # Linux / macOS / Git Bash
gradlew.bat test       # Windows (cmd / PowerShell)
```

HTML-отчёт: `build/reports/tests/test/index.html`.

Из IntelliJ IDEA: правый клик по папке `src/test/kotlin` → **Run 'Tests in ...'**,
или зелёная стрелка рядом с классом/тестом, или панель Gradle → `Tasks → verification → test`.

## Деплой

Приложение берёт порт из `PORT`, а БД из `DATABASE_URL` — так что на Heroku/Render ничего, кроме
`JWT_SECRET` и `ADMIN_PASSWORD`, настраивать не нужно.

> Kotlin-проект лежит в подпапке `ktor-tasks/` репозитория, поэтому для Heroku используется
> `git subtree push --prefix ktor-tasks ...` (Heroku собирает только корень того, что ему отправили).

### Heroku (Docker, `heroku.yml`)

Нужен аккаунт Heroku с привязанной картой (бесплатного тарифа больше нет: дино Eco и
Postgres Essential-0 стоят примерно по $5 в месяц) и [Heroku CLI](https://devcenter.heroku.com/articles/heroku-cli).

```bash
heroku login
heroku create my-ktor-tasks                      # имя должно быть уникальным
heroku stack:set container -a my-ktor-tasks      # сборка из Dockerfile по heroku.yml
heroku addons:create heroku-postgresql:essential-0 -a my-ktor-tasks   # задаёт DATABASE_URL
heroku config:set JWT_SECRET=$(openssl rand -hex 32) ADMIN_PASSWORD=<надёжный-пароль> -a my-ktor-tasks

# из корня git-репозитория (там, где папка ktor-tasks/)
git subtree push --prefix ktor-tasks https://git.heroku.com/my-ktor-tasks.git main

heroku open -a my-ktor-tasks                     # https://my-ktor-tasks-xxxx.herokuapp.com
heroku logs --tail -a my-ktor-tasks              # логи запросов
```

Проверка: `https://<app>.herokuapp.com/health` → `{"status":"ok"}`, Swagger — `/swagger`,
WebSocket — `wss://<app>.herokuapp.com/ws/chat?token=...`.

### Render.com (есть бесплатный тариф)

1. **New → PostgreSQL** (Free) → скопируйте *Internal Database URL*.
2. **New → Web Service** → подключите GitHub-репозиторий:
   - Root Directory: `ktor-tasks`
   - Runtime: **Docker** (Render найдёт `Dockerfile` сам)
   - Environment: `DATABASE_URL` = Internal Database URL, `DB_SSLMODE` = `disable`
     (внутренняя сеть Render; для External URL оставьте `require`), `JWT_SECRET`, `ADMIN_PASSWORD`.
3. После сборки приложение доступно по адресу `https://<name>.onrender.com`.

Бесплатный сервис Render засыпает после 15 минут без запросов, первый запрос после этого идёт ~1 минуту.

### Любой сервер с Docker (VPS)

```bash
git clone https://github.com/HamisLord/ktor-project.git
cd ktor-project/ktor-tasks
cp .env.example .env        # задайте JWT_SECRET и ADMIN_PASSWORD
docker compose up -d --build
```

Приложение будет доступно на `http://<ip-сервера>:8080`.
