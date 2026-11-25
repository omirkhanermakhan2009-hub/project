# UMS — информационная система управления университетом

Этап 1: каркас проекта. Сервер на Spring Boot 3 (Java 21), PostgreSQL 16 с миграциями Flyway.

## Запуск одной командой

Нужны Docker и Docker Compose.

```powershell
Copy-Item .env.example .env
# Откройте .env и задайте DB_PASSWORD и JWT_SECRET (не короче 32 байт)
docker compose up --build
```

После запуска:

- API: http://localhost:8080/api/health — ответ `{"status":"OK"}`
- Swagger UI: http://localhost:8080/swagger-ui.html

## Тесты

Нужны JDK 21, Maven и Docker (тесты поднимают PostgreSQL в контейнере).

```powershell
cd ums-server
mvn verify
```

Проверено на Windows 11 с Docker Desktop 4.100.1 (Docker Engine 29.9.3): `mvn verify` и `docker compose up --build` проходят.

Если на Windows Testcontainers пишет «Could not find a valid Docker environment», укажите пайп движка Linux перед запуском тестов:

```powershell
$env:DOCKER_HOST = "npipe:////./pipe/dockerDesktopLinuxEngine"
mvn verify
```

Версия Testcontainers задана в `ums-server/pom.xml` (`testcontainers.version` = 1.21.4): версия из Spring Boot 3.3 не работает с Docker Engine 29.

## Структура

- `ums-server/` — Spring Boot сервер (пакеты `domain`, `repository`, `service`, `api`, `security`, `report`, `config`)
- `ums-server/src/main/resources/db/migration/` — миграции Flyway (`V1__init.sql`, далее только новые файлы)
- `docs/er.md` — ER-диаграмма и ключевые ограничения
- `.github/workflows/ci.yml` — сборка и тесты на push и pull request

## Настройки

Всё через переменные окружения: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`. Пример в `.env.example`. Файл `.env` в Git не попадает.

## Что пока не сделано

- Безопасность временно открыта (`SecurityConfig`, TODO) — этап 2.
- Глобальный обработчик ошибок `@RestControllerAdvice` — этап 2.
- Бизнес-логика и CRUD — этапы 2–5.
