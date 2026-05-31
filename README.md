# Сервис защиты операций одноразовыми кодами (OTP)

Backend-сервис, который защищает операции с помощью одноразовых кодов подтверждения (OTP).
Пользователь инициирует защищаемую операцию, сервис генерирует уникальный код с ограниченным
сроком действия, доставляет его выбранным каналом (SMS, Email, Telegram или файл), а затем проверяет
введённый пользователем код.

Реализовано на Java + Spring Boot, PostgreSQL 17 через JDBC (`JdbcTemplate`), аутентификация на
основе JWT с ролями `ADMIN` / `USER`.

## Технологии

- Java 21+ (собрано и проверено на JDK 25)
- Spring Boot 3.5.x (Spring MVC, Spring Security)
- PostgreSQL 17 через `spring-boot-starter-jdbc` (`JdbcTemplate`, SQL-запросы вручную)
- JWT через `io.jsonwebtoken:jjwt`
- Email через Jakarta Mail / Angus Mail; SMS через `jsmpp` (SMPP); Telegram через `java.net.http.HttpClient`
- Логирование через SLF4J + Logback
- Сборка через Gradle (wrapper включён в репозиторий)

## Архитектура

Три слоя:

- Слой API (`controller/`) — обработчики HTTP-запросов на Spring MVC.
- Слой сервисов (`service/`) — бизнес-логика.
- Слой DAO (`dao/`) — выполнение SQL-запросов через `JdbcTemplate`.

Каналы рассылки находятся в `notification/` за стратегией `OtpSender`, выбор канала выполняет
`NotificationDispatcher`.

## База данных

Схема PostgreSQL применяется автоматически при старте из `src/main/resources/db/schema.sql`:

- `users` — логин, хеш пароля (BCrypt), роль и опциональные контактные данные (телефон, email,
  Telegram chat id).
- `otp_config` — таблица из одной строки (ограничение `CHECK (id = 1)`); хранит длину кода и время
  жизни (TTL). Количество записей никогда не превышает 1.
- `otp_codes` — коды, привязанные к пользователю и (опционально) к идентификатору операции, со
  статусом `ACTIVE` / `EXPIRED` / `USED`. `ON DELETE CASCADE` удаляет коды пользователя при его
  удалении.

Планировщик (`OtpExpiryScheduler`) с заданным интервалом помечает просроченные коды `ACTIVE` как
`EXPIRED` (`app.otp.expiry-check-interval-ms`, по умолчанию 60 секунд).

## Запуск

### 1. Поднять зависимости

```bash
docker compose up -d postgres        # PostgreSQL 17 на localhost:5432
docker compose up -d smppsim         # опционально: эмулятор SMPP (SMS), веб-интерфейс http://localhost:8088
```

### 2. Запустить приложение

```bash
./gradlew bootRun
```

Приложение слушает `http://localhost:8080`. Схема БД создаётся автоматически при первом запуске.

### Конфигурация

Значения по умолчанию заданы в `src/main/resources/application.yml` и могут быть переопределены
переменными окружения:

| Переменная | По умолчанию | Описание |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/otp` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `otp` / `otp` | учётные данные БД |
| `APP_JWT_SECRET` | dev-заглушка | секрет HS256 (>= 32 байт) |
| `APP_JWT_TTL_SECONDS` | `3600` | время жизни токена |
| `APP_OTP_EXPIRY_INTERVAL_MS` | `60000` | интервал проверки просроченных кодов |
| `APP_OTP_FILE_PATH` | `otp-codes.txt` | файл для канала FILE |

Учётные данные каналов хранятся в отдельных property-файлах в `src/main/resources/`:
`email.properties`, `sms.properties`, `telegram.properties`.

## Каналы рассылки

`channel` — одно из `SMS`, `EMAIL`, `TELEGRAM`, `FILE`. Адрес получателя выбирается по гибридной
логике: явный `destination` в запросе имеет приоритет над значением из профиля пользователя.

- `FILE` — дописывает коды в файл `otp-codes.txt` в корне проекта. Без внешних зависимостей, удобно
  для тестирования.
- `EMAIL` — настройте `email.properties` (Angus Mail / SMTP).
- `SMS` — настройте `sms.properties`; запустите SMPPSim (`docker compose up -d smppsim`). Параметры
  `smpp.system_id` и `smpp.password` берутся из `config/smppsim.props` установленного SMPPSim.
- `TELEGRAM` — создайте бота через @BotFather, затем получите chat id:
  `https://api.telegram.org/bot<ВАШ_ТОКЕН>/getUpdates`. Укажите токен (и при необходимости chat id по
  умолчанию) в `telegram.properties`.

## API

### Аутентификация (`/api/auth`, публично)

Регистрация (второй `ADMIN` отклоняется):

```bash
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123","role":"ADMIN"}'

curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"secret1","role":"USER","email":"alice@example.com","phone":"+10000000000"}'
```

Логин (возвращает JWT с ограниченным сроком действия):

```bash
curl -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"secret1"}'
```

Возвращённый токен используется в заголовке `Authorization: Bearer <token>` для эндпоинтов ниже.

### Администратор (`/api/admin`, только роль `ADMIN`)

```bash
# Изменить конфигурацию OTP (длина 4-10, ttl > 0)
curl -X PUT localhost:8080/api/admin/otp-config -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' -d '{"codeLength":6,"ttlSeconds":120}'

# Получить список всех пользователей кроме администраторов
curl localhost:8080/api/admin/users -H "Authorization: Bearer $ADMIN_TOKEN"

# Удалить пользователя вместе с его OTP-кодами
curl -X DELETE localhost:8080/api/admin/users/2 -H "Authorization: Bearer $ADMIN_TOKEN"
```

### Пользовательский OTP (`/api/otp`, только роль `USER`)

```bash
# Сгенерировать и доставить код (канал FILE не требует внешних сервисов)
curl -X POST localhost:8080/api/otp/generate -H "Authorization: Bearer $USER_TOKEN" \
  -H 'Content-Type: application/json' -d '{"operationId":"op-123","channel":"FILE"}'

# Проверить полученный пользователем код
curl -X POST localhost:8080/api/otp/validate -H "Authorization: Bearer $USER_TOKEN" \
  -H 'Content-Type: application/json' -d '{"operationId":"op-123","code":"123456"}'
```

Пользователи без роли администратора получают `403 Forbidden` на `/api/admin/**`.

## Тесты

```bash
./gradlew test
```

- Модульные тесты (Mockito, без Spring-контекста): `OtpServiceTest`, `AuthServiceTest`,
  `JwtServiceTest`, `NotificationDispatcherTest`, `FileSenderTest`.
- Интеграционные тесты (`OtpFlowIntegrationTest`) поднимают реальный PostgreSQL 17 через
  Testcontainers и проверяют полный сценарий через HTTP (регистрация, логин, конфигурация,
  генерация и валидация кода, запрет доступа к admin API). Требуется запущенный Docker.

## Логи

Вывод в консоль и в файлы с ротацией в каталоге `logs/otp-service.log`.
