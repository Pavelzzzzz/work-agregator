# VacancyScout — IT Vacancy Aggregator (Minsk)

Агрегатор IT-вакансий в Минске с AI-генерацией сопроводительных писем на основе резюме пользователя.

## Стек технологий

| Компонент | Технология |
|-----------|-----------|
| Backend | Java 21, Spring Boot 4.2, WebFlux (Netty) |
| Database | PostgreSQL 16 + R2DBC (reactive) |
| Migrations | Liquibase |
| Cache | Redis (reactive) |
| AI | LM Studio (Qwen) — локальная LLM |
| Frontend | Vue 3.5 + TypeScript 5.9 + Vite 8 + Pinia 4 + Tailwind 4 |
| CI/CD | GitHub Actions |
| Deploy | Docker Compose (dev), k3s (автообновление из GHCR) |
| Testing | JUnit 5, Mockito, Testcontainers 2, WireMock, Jacoco |

## Быстрый старт

```bash
# 1. Запуск зависимостей (PostgreSQL, Redis)
docker compose up -d db redis

# 2. Запуск приложения
docker compose up -d backend frontend

# 3. Проверка
curl http://localhost:8080/api/companies
curl http://localhost:8080/api/vacancies/search
```

> **Обновление с PostgreSQL 15 → 16:** если у вас уже есть том `postgres_data`
> от `postgres:15`, `docker compose up` упадёт с `database files are incompatible
> with server`. До запуска выполните `./scripts/migrate-postgres-15-to-16.sh`
> (дамп + физическая копия старого тома + восстановление). Подробности —
> [docs/run.md](docs/run.md#14-обновление-с-postgresql-15-на-16-обязательно-при-старом-томе).

## Структура проекта

```
it-vacancy-aggregator/
├── backend/                     # Java 21 Spring Boot WebFlux
│   ├── src/main/java/com/vacancyscout/
│   │   ├── config/              # WebFlux, R2DBC, Redis, Liquibase, LM Studio
│   │   ├── controller/          # REST API endpoints
│   │   │   ├── VacancyController.java
│   │   │   ├── CompanyController.java
│   │   │   ├── ResumeController.java
│   │   │   ├── ApplicationController.java
│   │   │   └── VacancyUpdatesController.java  # SSE
│   │   ├── ingestion/           # Rabota.by RSS + JSON‑LD парсинг
│   │   │   ├── RabotaByRssSource.java
│   │   │   ├── RabotaByVacancyDetailFetcher.java
│   │   │   └── VacancyIngestionService.java
│   │   ├── service/             # Business logic
│   │   │   ├── VacancySearchService.java
│   │   │   └── company/
│   │   ├── model/               # Company, Vacancy, Resume, Application
│   │   ├── repository/          # R2DBC repositories
│   │   ├── dto/                 # SearchFilters, SearchResponse, VacancyUpdateEvent
│   │   ├── stream/              # VacancyUpdateStream (SSE)
│   │   └── loader/              # CompanySeedLoader (1 demo company)
│   └── src/main/resources/db/changelog/
│       ├── db.changelog-master.xml
│       ├── v1.0.0__init_schema.xml
│       ├── v1.1.0__add_indexes.xml
│       ├── v1.2.0__sample_companies.xml
│       ├── v1.3.0__add_search_vectors.xml
│       └── v1.4.0__vacancy_updates.xml
├── frontend/                    # Vue 3 + TypeScript + Vite
│   ├── src/
│   │   ├── api/                 # REST API clients
│   │   ├── components/          # Dashboard, Vacancies, Resume, AI, Applications
│   │   ├── stores/              # Pinia stores
│   │   ├── router/              # Vue Router
│   │   └── composables/         # Reusable logic
├── k8s/                         # Kubernetes manifests
│   ├── k3s/                     # k3s: один manifests.yaml + bootstrap/update скрипты
│   ├── dev/                     # Development environment
│   └── prod/                    # Production environment
├── docs/                        # Documentation
│   └── run.md                   # Local run guide
├── docker-compose.yml           # Local development stack
├── backend/Dockerfile
├── frontend/Dockerfile
└── .github/workflows/ci.yml     # CI/CD pipeline
```

## API Endpoints

### Вакансии
| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/vacancies/search` | Поиск вакансий (фильтры и пагинация — см. ниже) |
| GET | `/api/vacancies/{id}` | Вакансия по UUID (404, если не найдена) |
| GET | `/api/vacancies/skills` | Фасет навыков: список `{name, count}` для фильтра |
| GET | `/api/vacancies/updates?since=` | SSE stream обновлений вакансий |

Параметры `GET /api/vacancies/search` (все опциональны):

| Параметр | Тип | Описание |
|----------|-----|----------|
| `q` | string | Полнотекстовый поиск по заголовку/описанию |
| `language` | string | Язык вакансии (ru/en/by) |
| `source` | string | Источник (RABOTA_BY) |
| `employmentType` | string | Тип занятости (FULL_TIME и т.п.) |
| `minSalary` / `maxSalary` | decimal | Фильтр по зарплате |
| `skills` | list | Фильтр по навыкам, case-insensitive (`?skills=Java&skills=SQL`) |
| `companyName` | string | Фильтр по компании |
| `location` | string | Регион/локация, case-insensitive |
| `remoteOnly` | boolean | Только удалённая работа |
| `page` / `pageSize` | int | Пагинация, по умолчанию `0` / `20` |

Ответ — `{"total": N, "results": [...], "page": 0, "pageSize": 20}`.

### Компании
| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/companies` | Список активных компаний, пагинация `page`/`pageSize` (по умолчанию `0`/`20`) |
| GET | `/api/companies/by-name?name=` | Компания по точному названию (404, если не найдена) |
| GET | `/api/companies/{id}` | Детали компании |
| POST | `/api/companies` | Создать компанию |
| PUT | `/api/companies/{id}` | Обновить компанию |
| DELETE | `/api/companies/{id}` | Удалить компанию |

Список компаний возвращает тот же формат `{total, results, page, pageSize}`,
сортировка по `name` (ascending).

### Резюме
| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/resumes` | Загрузка резюме (multipart, поле `file`, только PDF; 422 при нечитаемом PDF) |
| GET | `/api/resumes` | Список загруженных резюме |
| GET | `/api/resumes/{id}` | Резюме по UUID |
| DELETE | `/api/resumes/{id}` | Удалить резюме |

### Отклики и сопроводительные письма
| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/applications/generate` | Сгенерировать сопроводительное письмо `{vacancyId, resumeId}` (требует LM Studio) |
| GET | `/api/applications` | Список откликов текущего пользователя |
| GET | `/api/applications/{id}` | Отклик по UUID |
| POST | `/api/applications/{id}/sent` | Пометить отклик как отправленный (DRAFT → SENT) |
| DELETE | `/api/applications/{id}` | Удалить отклик вместе с историей версий письма |
| GET | `/api/applications/{id}/history` | История версий письма (перегенерация создаёт новую версию) |

Генерация письма выполняется локальной моделью LM Studio (настройки — env
`LMSTUDIO_BASE_URL`, `LMSTUDIO_MODEL`, по умолчанию `http://localhost:1234/v1`
и `qwen/qwen4-35b-a3b`).

## База данных (Liquibase миграции)

### v1.0.0 — Начальная схема
- `users` — пользователи (email, password_hash, name, language)
- `companies` — IT компании Минска (name, careers_url, website_url, scan_status)
- `vacancies` — вакансии (source, title, company, salary, skills, requirements)
- `resumes` — резюме пользователей (content, skills, experience, education)
- `applications` — отклики на вакансии (status, cover_letter)
- `application_history` — история изменений откликов

### v1.1.0 — Индексы
- Индексы по source, company, posted_at, skills (GIN), employment_type, salary, is_active

### v1.2.0 — Seed компании
- EPAM Systems, IBA Group, Wargaming

### v1.3.0 — Поисковые вектора
- `search_vector_ru/en` — tsvector для полнотекстового поиска
- `requirements_en`, `description_en`, `title_translated` — английские версии

### v1.4.0 — Аудит обновлений
- `vacancy_updates` — таблица для аудита изменений вакансий (SSE events)

## SSE (Server-Sent Events)

Поток обновлений вакансий в реальном времени через SSE.

```bash
curl -N -H "Accept: text/event-stream" \
  'http://localhost:8080/api/vacancies/updates?since=2026-01-01T00:00:00'
```

Формат события `VacancyUpdateEvent`:
```json
{
  "id": "UUID",
  "vacancyId": "UUID",
  "title": "Java Developer",
  "companyName": "EPAM Systems",
  "postedAt": "2026-07-10T12:00:00",
  "sourceName": "RABOTA_BY",
  "eventType": "NEW",
  "source": "rabota.by"
}
```

## CI/CD (GitHub Actions)

`.github/workflows/ci.yml` включает:
- Сборка backend (Gradle) и frontend (npm)
- Юнит-тесты с Jacoco coverage report
- Typecheck, линтеры и сборка frontend
- Валидация Liquibase changelog
- Job `publish` (только push в `master`, после зелёных тестов): сборка Docker-образов
  и пуш в `ghcr.io/pavelzzzzz/work-agregator-{backend,frontend}` с тегами
  `:latest` и `:sha-<короткий SHA>`

Секретов в GitHub не требуется: пуш использует автоматический `GITHUB_TOKEN`.

## Деплой

### Docker Compose (dev)
```bash
docker compose up -d
```

### k3s (основной, автодеплой)

Одна команда на сервере (из home) — распаковывает манифесты и скрипты
в `k3s/work_agregator`, применяет их и ставит systemd-таймер:

```bash
mkdir -p k3s/work_agregator && curl -fsSL https://github.com/Pavelzzzzz/work-agregator/archive/refs/heads/master.tar.gz | tar -xz --strip-components=3 -C k3s/work_agregator --wildcards '*/k8s/k3s/*' && cd k3s/work_agregator && chmod +x bootstrap-k3s.sh update.sh && ./bootstrap-k3s.sh 9080
```

Приложение открывается как `http://<IP-сервера>:9080/` — последний аргумент
`bootstrap-k3s.sh` это наружный порт (порт 80 на сервере занят веб-интерфейсом
NAS). Внутри кластера Traefik слушает 80, меняется только port у его сервиса.

Дальше всё автоматически:

```
git push → CI (тесты) → пуш образов в GHCR → ≤5 мин → таймер на сервере обновил k3s
```

Ручные команды: `./update.sh --status`, `./update.sh`, лог —
`journalctl -u vacancy-scout-update.service -f`. Подробности — `k8s/k3s/README.md`.

Единственный ручной шаг — сделать пакеты GHCR Public
(GitHub → Packages → Change visibility).

### Kubernetes (dev/prod, ручной)
```bash
# Dev
kubectl apply -f k8s/dev/namespace.yaml
kubectl apply -f k8s/dev/

# Prod
kubectl apply -f k8s/prod/namespace.yaml
kubectl apply -f k8s/prod/
```

## Тестирование

```bash
./gradlew :backend:test            # Юнит-тесты
./gradlew :backend:integrationTest # Интеграционные тесты (Testcontainers, нужен Docker)
./gradlew :backend:jacocoTestReport # Coverage report
./gradlew :backend:validateChangelogs # Проверка миграций (нужен запущенный PostgreSQL)

npm --prefix frontend test         # Фронтенд-тесты
npm --prefix frontend run typecheck
npm --prefix frontend run lint
```

## Ingestion (Rabota.by)

Ingestion запускается по расписанию (каждый час) через `VacancyIngestionService`:

1. **RabotaByRssSource** — получает RSS-ленту `/search/vacancy/rss`, парсит XML, собирает список вакансий
2. **RabotaByVacancyDetailFetcher** — для каждой вакансии загружает страницу, извлекает JSON‑LD
3. **VacancyIngestionService** — дедуплицирует по `(sourceName, sourceId)`, автоматически создаёт компании (по названию), публикует SSE-события

RSS не требует OAuth/токенов, работает без регистрации приложения.

## Сканирование компаний

`CompanyScanScheduler` каждые 5 минут проверяет компании со статусами `PENDING`,
`ERROR` и `NO_URL` (пачками по 20, не более 4 параллельно):

1. берёт первый доступный адрес: `careersUrl` → `websiteUrl` → URL последней вакансии-источника;
2. делает GET-запрос с таймаутом 5 с и записывает результат в `companies`:
   - `ACTIVE` — ответ 2xx, `scanError` очищается;
   - `ERROR` — HTTP-ошибка или проблема с сетью, причина пишется в `scanError`;
   - `NO_URL` — адрес найти не удалось;
3. всегда обновляет `lastScanAt`.

Статусы `ERROR` и `NO_URL` перепроверяются при следующем запуске, `PENDING` — один раз.
Настройки задаются в `application.yml` (`company.scan.*`), отключение —
`company.scan.enabled: false`.

## Обновление вакансий

Ingestion добавляет только новые вакансии, поэтому существующие записи со временем
устаревают. `VacancyRefreshScheduler` каждые 5 минут берёт до 50 самых старых
активных вакансий с источником (не более 4 параллельно) и повторно читает их
страницу:

1. при успешном ответе обновляются `title`, `companyName`, `description`,
   `requirements`, `responsibilities`, `skills`, `location` и `search_text`;
   вакансия остаётся активной;
2. при HTTP 404/410 вакансия скрывается (`is_active = false`) — её больше нет
   в источнике;
3. при любой другой ошибке или отсутствии JSON-LD данные не перезаписываются,
   но `updated_at` обновляется, чтобы неудачная запись не блокировала очередь.

Порог «устарелости» — 1 час (`vacancy.refresh.stale-after-ms`). Первый проход
закрывает старый долг: все вакансии, сохранённые до исправления лимита буфера
WebClient, имеют давний `updated_at` и попадают в выборку первыми. Полный цикл
по 733 вакансиям занимает около 75 минут.

Настройки — в `application.yml` (`vacancy.refresh.*`), отключение —
`vacancy.refresh.enabled: false`.

## Планируемые функции

- [x] AI-генерация сопроводительных писем (LM Studio Qwen) — см. раздел «Отклики и сопроводительные письма»
- [x] Загрузка и парсинг резюме (PDF)
- [x] Отправка откликов (email, копирование, PDF)
- [ ] Аутентификация (JWT/OAuth2)
