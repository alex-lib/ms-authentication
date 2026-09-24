# ms-authentication

Микросервис аутентификации и авторизации для социальной сети. Отвечает за регистрацию
пользователей, вход по email/паролю, выдачу и обновление JWT-токенов, восстановление пароля
и генерацию капчи. Остальные сервисы системы узнают о новых пользователях и проверяют токены
через этот сервис.

- **Стек:** Java 21, Spring Boot 3.5.6, Spring Cloud 2025.0.0 (Eureka client), Maven
- **Хранилища:** PostgreSQL (пользователи, роли, токены сброса пароля), Redis (refresh-токены), MongoDB (капча)
- **Интеграции:** Apache Kafka (события о пользователях), SMTP (письма восстановления пароля)
- **Порт:** `8081` внутри контейнера, `8091` на хосте (см. `docker-compose.yml`)

---

## Возможности

| Возможность | Реализация |
|---|---|
| Регистрация с проверкой капчи | `AuthController#registerUser`, `CaptchaServiceImpl` |
| Вход по email и паролю | `SecurityServiceImpl#authenticateUser`, BCrypt |
| Access-токен (JWT, HS256) | `JwtUtils`, TTL 10 минут |
| Refresh-токен | `RefreshTokenServiceImpl`, хранится в Redis |
| Проверка токена для других сервисов | `GET /api/v1/auth/validate` |
| Восстановление пароля по email-ссылке | `PasswordResetController` + Thymeleaf-страницы |
| Смена email / пароля по событию | `AuthController#changeEmail`, `#changePassword` |
| Публикация события о регистрации в Kafka | `SecurityServiceImpl#register` → топик `user-topic` |
| Регистрация в Service Discovery | `@EnableDiscoveryClient`, Eureka |
| Health-check и метрики | Spring Actuator (`/actuator/health`, `/actuator/info`) |
| OpenAPI-документация | springdoc (`/swagger-ui.html`, `/v3/api-docs`) |

---

## Архитектура

```
                 ┌──────────────┐
                 │   Eureka     │  регистрация сервиса
                 └──────┬───────┘
                        │
  HTTP  ┌───────────────▼────────────────┐   Kafka: user-topic
 ──────►│      ms-authentication         ├──────────────────────►  прочие сервисы
        │                                │◄──────────────────────
        │  AuthController                │   Kafka: user.email.changed
        │  PasswordResetController       │          user.password.changed
        └───┬──────────┬──────────┬──────┘
            │          │          │
     ┌──────▼───┐ ┌────▼────┐ ┌───▼──────┐   ┌──────────┐
     │PostgreSQL│ │  Redis  │ │ MongoDB  │   │   SMTP   │
     │ users    │ │ refresh │ │ captchas │   │  письма  │
     │ roles    │ │ tokens  │ │          │   │          │
     │ reset    │ │         │ │          │   └──────────┘
     │ tokens   │ └─────────┘ └──────────┘
     └──────────┘
```

### Структура пакетов

```
ru.project.socialnetwork.authentication
├── configurations/   Security, JWT-фильтр, Kafka, Redis, Swagger
├── entities/         User, Role (JPA) · RefreshToken (Redis) · Captcha (Mongo) · PasswordResetToken (JPA)
├── events/           Kafka-события + обработчик истечения ключей Redis
├── exceptions/       доменные исключения
├── listeners/        KafkaEventListener — консьюмеры событий смены email/пароля
├── mappers/          MapStruct: User → NewUserRegisteredEvent
├── repositories/     Spring Data JPA / Redis / MongoDB
├── security/         AppUserDetails, UserDetailsService, JwtUtils, JwtTokenFilter
├── services/         SecurityService, RefreshTokenService, CaptchaService, PasswordResetTokenService
└── web/              контроллеры, DTO, обработчик ошибок
```

---

## Модель данных

**PostgreSQL** (схема `auth_db`)

| Таблица | Содержимое |
|---|---|
| `app_users` | `id` (UUID), `email`, `password` (BCrypt), `first_name`, `last_name` |
| `roles` | `id`, `authority` (`ROLE_USER` / `ROLE_ADMIN`), `user_id` |
| `password_reset_tokens` | `id`, `user_id`, `token` (уникальный), `expiry_date` |

**Redis** — `RefreshToken` в keyspace `refresh_token`, TTL 60 минут
(`RedisConfiguration.RefreshTokenKeyspaceConfiguration`). Истечение ключа логируется
в `RedisExpirationEvent`.

**MongoDB** — коллекция `captchas`: `_id` = secret, `code`, `expiresAt` (5 минут).

---

## API

Базовый путь — `/api/v1/auth`. Полная схема доступна в Swagger UI.

### Эндпоинты

| Метод | Путь | Описание |
|---|---|---|
| `POST` | `/register` | Регистрация. Тело — `CreateUserRequest`, требуется cookie `CAPTCHA_SECRET`. `201 Created` |
| `POST` | `/login` | Вход. Тело — `LoginRequest`. Возвращает `accessToken` + `refreshToken` |
| `GET` | `/captcha` | Генерирует капчу, возвращает `{secret, image}` (PNG в base64) и ставит HttpOnly-cookie `CAPTCHA_SECRET` на 5 минут |
| `GET` | `/validate?token=...` | Проверка подписи и срока JWT. Возвращает `true` / `false` |
| `POST` | `/password/recovery` | Отправляет письмо со ссылкой на сброс пароля. Тело — `{"email": "..."}` |
| `POST` | `/logout` | Удаляет refresh-токен текущего пользователя из Redis |
| `POST` | `/change-password-link` | Смена пароля по данным `ChangedPasswordEvent` (`id`, `newPassword`) |
| `POST` | `/change-email-link` | Смена email по данным `ChangedEmailEvent` (`id`, `newEmail`) |
| `POST` | `/refresh` | Обменивает refresh-токен на новую пару токенов |
| `GET` | `/password/reset?token=...` | HTML-страница ввода нового пароля (Thymeleaf) |
| `POST` | `/password/reset/submit` | Применяет новый пароль. Form-параметры: `token`, `password` |

Access-токен передаётся в заголовке `Authorization: Bearer <token>`; его разбирает
`JwtTokenFilter` и складывает `AppUserDetails` в `SecurityContext`. Пути из
`JwtTokenFilter#isPublicEndpoint` фильтр пропускает без разбора токена.

> На `/refresh` стоит `@PreAuthorize("hasAnyAuthority('ROLE_USER','ROLE_ADMIN')")`, но
> `@EnableMethodSecurity` в проекте нет, поэтому аннотация не применяется. В текущей
> конфигурации все эндпоинты доступны без аутентификации — см.
> [Замечания по безопасности](#замечания-по-безопасности).

### Примеры

```bash
# 1. Получить капчу (secret приходит и в теле, и в cookie)
curl -c cookies.txt http://localhost:8091/api/v1/auth/captcha

# 2. Регистрация
curl -b cookies.txt -X POST http://localhost:8091/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{
        "email": "ivan@example.com",
        "password1": "SuperSecret1",
        "password2": "SuperSecret1",
        "firstName": "Иван",
        "lastName": "Иванов",
        "captchaCode": "a1b2c"
      }'

# 3. Вход
curl -X POST http://localhost:8091/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "ivan@example.com", "password": "SuperSecret1"}'
# → {"accessToken":"eyJ...","refreshToken":"5f3c..."}

# 4. Обновление пары токенов
curl -X POST http://localhost:8091/api/v1/auth/refresh \
  -H 'Authorization: Bearer eyJ...' \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken": "5f3c..."}'

# 5. Проверка токена (вызывается другими сервисами)
curl "http://localhost:8091/api/v1/auth/validate?token=eyJ..."
```

### Формат ошибок

`WebAppExceptionHandler` возвращает `{"message": "...", "description": "uri=..."}`:

| Исключение | Код |
|---|---|
| `RefreshTokenException` | `403 Forbidden` |
| `EntityNotFoundException` | `404 Not Found` |
| `AlreadyExitsException`, прочие `RuntimeException` | `400 Bad Request` |

Бизнес-проверки регистрации (занятый email, несовпадение паролей, неверная капча)
возвращают `201` с текстом причины в поле `message` — статус-код здесь не отражает результат.

---

## Kafka

| Направление | Топик (свойство) | Значение по умолчанию | Событие |
|---|---|---|---|
| Producer | `app.kafka.kafkaUserTopic` | `user-topic` | `NewUserRegisteredEvent` — после успешной регистрации |
| Consumer | `app.kafka.kafkaUserEmailChanged` | `user.email.changed` | `ChangedEmailEvent` |
| Consumer | `app.kafka.kafkaUserPasswordChanged` | `user.password.changed` | `ChangedPasswordEvent` |

Group id — `app.kafka.kafkaGroupId` (`kafka-group-id`). Сериализация — JSON
(`JsonSerializer` / `JsonDeserializer` с `TRUSTED_PACKAGES=*`).

> `KafkaEventListener` объявлен как `abstract`, поэтому Spring не создаёт его бин
> и консьюмеры сейчас не поднимаются. Чтобы включить обработку входящих событий,
> класс нужно сделать конкретным.

---

## Конфигурация

Основные настройки — `src/main/resources/application.yml`. В Docker они переопределяются
переменными окружения из `docker-compose.yml`.

| Свойство / переменная | По умолчанию | Назначение |
|---|---|---|
| `SERVER_PORT` | `8081` | Порт приложения |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://postgres-db:5432/auth_db` | PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` / `_PASSWORD` | `postgres` / `postgres` | Доступ к БД |
| `SPRING_DATA_REDIS_HOST` / `_PORT` | `redis` / `6379` | Redis |
| `SPRING_DATA_MONGODB_URI` | `mongodb://root:root@mongodb:27017/appdatabase?authSource=admin` | MongoDB |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `kafka-broker:9092` | Kafka |
| `EUREKA_CLIENT_SERVICE_URL_DEFAULT_ZONE` | `http://ms-eureka:8761/eureka/` | Service Discovery |
| `app.jwt.secret` | задан в `application.yml` | Ключ подписи HS256 |
| `app.jwt.tokenExpiration` | `600s` | Время жизни access-токена |
| `app.jwt.refreshTokenExpiration` | `43200m` (30 дней) | Время жизни refresh-токена |
| `app.password-reset.expiration-minutes` | `30` | Время жизни ссылки сброса пароля |
| `spring.mail.username` / `password` | пусто | SMTP-аккаунт для писем (Gmail, порт 587) |

Что нужно заполнить перед запуском:

1. **`spring.mail.username` / `spring.mail.password`** — без них восстановление пароля падает при отправке письма.
2. **`app.jwt.secret`** — сейчас тестовое значение лежит в репозитории; для любого не-локального окружения замените его на секрет из переменной окружения.
3. **Ссылка в письме** — хост зашит в `SecurityServiceImpl#recoveryPassword` (`https://185.129.146.54:8765/...`). При смене адреса шлюза правится в коде.

---

## Запуск

### Требования

- JDK 21
- Maven (или встроенный `./mvnw`)
- Docker и Docker Compose — для инфраструктуры
- Работающие PostgreSQL, Redis, MongoDB, Kafka и Eureka

### Схема базы данных

`spring.jpa.hibernate.ddl-auto: validate`, а changelog Liquibase
(`db/changelog/db.changelog-master.xml`) пустой — включение начального скрипта закомментировано.
Это значит, что таблицы `app_users`, `roles` и `password_reset_tokens` в схеме `auth_db`
нужно создать до старта приложения (вручную или добавив changeset в changelog),
иначе Hibernate прервёт запуск на валидации.

Hikari создаёт саму схему автоматически: `connection-init-sql: CREATE SCHEMA IF NOT EXISTS auth_db`.

### Локально

```bash
./mvnw clean package
java -jar target/authentication-0.0.1-SNAPSHOT.jar
```

Хосты по умолчанию (`postgres-db`, `redis`, `mongodb`, `kafka-broker`, `ms-eureka`) рассчитаны
на docker-сеть. Для запуска вне Docker переопределите их, например:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/auth_db \
SPRING_DATA_REDIS_HOST=localhost \
SPRING_DATA_MONGODB_URI=mongodb://root:root@localhost:27017/appdatabase?authSource=admin \
SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9092 \
java -jar target/authentication-0.0.1-SNAPSHOT.jar
```

### Docker Compose

Compose поднимает сервис вместе с Redis и MongoDB и подключается к внешней сети
`infrastructure_social-network`, где живут PostgreSQL, Kafka и Eureka.

```bash
./mvnw clean package -DskipTests
docker build -t ms-authentication:latest .
docker compose up -d
```

После запуска:

- API — http://localhost:8091/api/v1/auth
- Swagger UI — http://localhost:8091/swagger-ui.html
- Health — http://localhost:8091/actuator/health

---

## Тесты

```bash
./mvnw test
```

Покрыты: `AuthControllerTest`, `PasswordResetControllerTest`, `SecurityServiceImplTest`,
`JwtUtilsTest`, `JwtTokenFilterTest`, `SecurityConfigurationTest`.

---

## CI/CD

`.gitlab-ci.yml`, две стадии, только для ветки `master`:

1. **build** — `mvn clean package -DskipTests`, сборка Docker-образа с тегами
   `<timestamp>` и `latest`, публикация в Docker Hub.
2. **deploy** — на сервере (`/srv/microservices/ms-authentication`): удаление старых
   бэкап-образов, `docker commit` текущего контейнера в `backup-<дата>`, остановка
   и удаление контейнера, подстановка нового тега в `.env`, `docker compose up -d`,
   `docker image prune`.

Требуемые CI-переменные: `DOCKER_USER`, `DOCKERHUB_USER`, `DOCKERHUB_PASSWORD`.
