# VacancyScout — деплой на k3s (автообновление из GHCR)

Все файлы лежат в одной папке и применяются отсюда же:

```
manifests.yaml       # все ресурсы k3s в одном YAML
local-config.sh      # сервер-локальные значения (адрес LM Studio) в манифесте
bootstrap-k3s.sh     # первичная установка + systemd-таймер
update.sh            # проверка GHCR и обновление (его же крутит таймер)
README.md
```

## Установка одной командой

Из home-каталога на сервере (порт `9080` — наружный порт приложения):

```bash
mkdir -p k3s/work_agregator && curl -fsSL https://github.com/Pavelzzzzz/work-agregator/archive/refs/heads/master.tar.gz | tar -xz --strip-components=3 -C k3s/work_agregator --wildcards '*/k8s/k3s/*' && cd k3s/work_agregator && chmod +x bootstrap-k3s.sh update.sh && ./bootstrap-k3s.sh 9080
```

Скрипт применит манифесты, дождётся PostgreSQL, выведет Traefik на указанный
host-порт и поставит systemd-таймер `vacancy-scout-update.timer`
(каждые 5 минут; интервал меняется через `UPDATE_INTERVAL=10min`).

`sudo` не нужен, если у пользователя есть доступ к `kubectl`. Root требуется
только для записи юнитов в `/etc/systemd/system` — без него скрипт применит
всё остальное и подскажет добавить автопроверку в пользовательский crontab.

## Порты

| Порт | Сервис |
|------|--------|
| 80 | веб-интерфейс NAS (openmediavault) — **не наш** |
| **9080** | **Vacancy Scout** → `http://<IP-сервера>:9080/` |
| 30080 | llama.cpp (LLM-сервер) — не связан с приложением |
| 6443 | k3s API |

Внутри кластера Traefik всегда слушает `80`; `bootstrap-k3s.sh` меняет только
наружный port у сервиса `traefik` (ServiceLB). Сменить порт позже:

```bash
./bootstrap-k3s.sh 9090     # новый порт
# или руками:
kubectl patch svc traefik -n kube-system --type=json \
  -p '[{"op":"replace","path":"/spec/ports/0/port","value":9090}]'
```

## Как работает автообновление

```
git push master
  └─► GitHub Actions (CI)
        ├─ тесты, линты, сборка, валидация Liquibase
        └─ job publish (только после зелёных тестов)
             └─ docker build + push → ghcr.io/pavelzzzzz/work-agregator-{backend,frontend}:latest

сервер, каждые 5 минут (systemd-таймер → update.sh):
  скачать свежий manifests.yaml из репозитория → kubectl apply -f (идемпотентно)
  curl digest тега :latest у GHCR
    → отличается от аннотации vacancy-scout/last-digest на Deployment?
    → да: kubectl set image ...@sha256:<digest> → rollout status → запись аннотации
```

Новая версия применяется сама в течение ~5 минут после зелёного CI.
Образы закрепляются по digest: откат — `kubectl rollout undo deployment/<name> -n vacancy-scout`.

**Манифесты:** `update.sh` при каждом запуске скачивает `manifests.yaml` из
`master` репозитория и применяет его — репозиторий является единственным
источником истины. Ручные правки локальной копии на сервере будут перезаписаны
при следующей проверке: чтобы поменять env, порты и т.п., правьте
`k8s/k3s/manifests.yaml` в репозитории (или временно отключите таймер).
`kubectl apply` идемпотентен: без изменений в манифесте поды не мигают.

Исключение — адрес LM Studio: это приватный IP, его нет в публичном
репозитории. В манифесте стоит плейсхолдер `__LMSTUDIO_BASE_URL__`, а
`update.sh`/`bootstrap-k3s.sh` подставляют в него значение из сервер-локального
файла `~/.config/vacancy-scout/lmstudio-url` (см. `local-config.sh`).

Чтобы обновить остальные файлы на сервере (`update.sh`, `bootstrap-k3s.sh`),
повторите команду установки одной строкой — она скачивает всю папку из master.

## LM Studio (генерация сопроводительных писем)

Бэкенд обращается к LM Studio по адресу из env `LMSTUDIO_BASE_URL`
(дефолт `http://localhost:1234/v1` — из пода не сработает). Адрес содержит
приватный IP, поэтому его нет в публичном репозитории: в `manifests.yaml`
стоит плейсхолдер `__LMSTUDIO_BASE_URL__`, а `update.sh`/`bootstrap-k3s.sh`
подставляют в него значение из сервер-локального файла
`~/.config/vacancy-scout/lmstudio-url` (путь можно переопределить
переменной окружения `LMSTUDIO_URL_FILE`).

Однократно на сервере создайте этот файл:

```bash
mkdir -p ~/.config/vacancy-scout
echo 'http://<IP машины с LM Studio>:1234/v1' > ~/.config/vacancy-scout/lmstudio-url
```

Условия, чтобы генерация на проде работала:

1. В LM Studio включён сервер (порт 1234) и он слушает `0.0.0.0`, а не только
   loopback (`ss -tlnp | grep 1234` → `0.0.0.0:1234`).
2. Модель загружена (`lms load qwen/qwen4-35b-a3b` или через GUI).
3. В `~/.config/vacancy-scout/lmstudio-url` указан актуальный адрес. Если IP
   машины сменится — поправьте файл: таймер применит изменение сам (≤5 минут).

## Ручные команды

```bash
./update.sh --status   # что видит GHCR и что применено
./update.sh            # проверить и обновить немедленно
./bootstrap-k3s.sh 9080    # переустановить/применить манифесты и таймер заново
kubectl get all,ingress -n vacancy-scout
kubectl logs -f deployment/vacancy-scout-backend -n vacancy-scout
journalctl -u vacancy-scout-update.service -f   # лог автопроверки
```

## Состав манифестов (`manifests.yaml`)

| Ресурс | Описание |
|--------|----------|
| Namespace `vacancy-scout` | Пространство имён |
| Secret `vacancy-secrets` | Пароль и адреса БД/Redis |
| PVC 10Gi + StatefulSet + Service | PostgreSQL 16 (local-path) |
| Deployment + Service | Redis 8 |
| Deployment ×1 + Service | Backend Spring Boot (ghcr.io, порт 8080) |
| Deployment ×1 + Service | Frontend Nginx с `${BACKEND_URL}` (ghcr.io, порт 80) |
| Ingress (Traefik) | `/api` → backend, `/` → frontend; без host — работает по IP сервера |

Доступ: `http://<IP-сервера>/` и `http://<IP-сервера>/api/...`.

## Что нужно в GitHub (один раз)

**GitHub → Packages → `work-agregator-backend` и `work-agregator-frontend`
→ Package settings → Change visibility → Public.**

Без этого и кластер, и `update.sh` не смогут читать образы. Для приватных
пакетов задайте токен: `GHCR_USER` + `GHCR_TOKEN` (PAT с `read:packages`) —
либо в окружении, либо строкой `Environment=` в
`/etc/systemd/system/vacancy-scout-update.service`.

Секретов в GitHub Actions не требуется: пуш образов идёт через автоматический
`GITHUB_TOKEN`, деплой — локальным `kubectl` на сервере.

## Troubleshooting

```bash
# Поды в ImagePullBackOut — образы ещё не опубликованы или пакет приватный
kubectl describe pod -n vacancy-scout -l app.kubernetes.io/component=backend
./update.sh --status

# Таймер не работает
systemctl status vacancy-scout-update.timer
journalctl -u vacancy-scout-update.service -n 50

# БД не поднимается
kubectl describe pod vacancy-scout-db-0 -n vacancy-scout

# Полная очистка (PVC останется)
kubectl delete namespace vacancy-scout
kubectl delete pvc vacancy-db-pvc -n vacancy-scout   # после удаления namespace
```
