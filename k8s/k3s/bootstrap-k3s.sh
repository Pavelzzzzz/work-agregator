#!/usr/bin/env bash
# VacancyScout — первичная установка на k3s.
#
# 1. Проверяет k3s/kubectl и curl.
# 2. Применяет manifests.yaml (namespace, БД, Redis, backend, frontend, ingress).
# 3. Ставит systemd-юнит + таймер, который каждые 5 минут запускает update.sh
#    и автоматически подхватывает новые образы из GHCR.
#
# Запуск (из папки с файлами):
#   ./bootstrap-k3s.sh [PORT]
#
# PORT — host-порт Traefik для приложения (по умолчанию 8080, т.к. 80 может
# быть занят другим сервисом, например веб-интерфейсом NAS). Внутри кластера
# Traefik всегда слушает 80, меняется только наружу.
#
# root нужен только для установки systemd-таймера (запись в /etc/systemd/system);
# без root манифесты и порт применяются, а автопроверку скрипт предложит
# добавить в пользовательский crontab.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NAMESPACE="vacancy-scout"
UNIT="vacancy-scout-update"
UNIT_DIR="${UNIT_DIR:-/etc/systemd/system}"
INTERVAL="${UPDATE_INTERVAL:-5min}"
APP_PORT="${1:-${APP_PORT:-8080}}"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC} $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; exit 1; }

case "$APP_PORT" in
  ''|*[!0-9]*) error "некорректный порт: '$APP_PORT' (ожидается число, например 9080)" ;;
  0|1023) error "порт $APP_PORT зарезервирован/привилегированный — выберите от 1024" ;;
esac

[ -f "$SCRIPT_DIR/manifests.yaml" ] || error "manifests.yaml не найден рядом со скриптом ($SCRIPT_DIR)"
[ -f "$SCRIPT_DIR/update.sh" ]      || error "update.sh не найден рядом со скриптом ($SCRIPT_DIR)"
command -v curl >/dev/null 2>&1 || error "curl не установлен (apt install -y curl)"

# --- kubectl -----------------------------------------------------------------
if command -v kubectl >/dev/null 2>&1; then
  KUBECTL=(kubectl)
elif command -v k3s >/dev/null 2>&1; then
  KUBECTL=(k3s kubectl)
else
  error "k3s/kubectl не найдены. Установите k3s: curl -sfL https://get.k3s.io | sh -"
fi
"${KUBECTL[@]}" version >/dev/null 2>&1 || error "kubeconfig недоступен — k3s запущен? (systemctl status k3s)"
info "k3s доступен: $("${KUBECTL[@]}" version -o json 2>/dev/null | sed -n 's/.*"gitVersion":"\([^"]*\)".*/\1/p' | head -1 || echo 'unknown')"

# --- Манифесты ---------------------------------------------------------------
# Сервер-локальные значения (адрес LM Studio) подставляются в манифест перед
# применением: приватный IP не хранится в публичном репозитории.
# shellcheck source=./local-config.sh
source "${SCRIPT_DIR}/local-config.sh"
render_local_config "${SCRIPT_DIR}/manifests.yaml"
info "Применяем манифесты из $SCRIPT_DIR/manifests.yaml ..."
"${KUBECTL[@]}" apply -f "$SCRIPT_DIR/manifests.yaml"

info "Ожидание PostgreSQL ..."
"${KUBECTL[@]}" wait --for=condition=ready "pod/vacancy-scout-db-0" -n "$NAMESPACE" --timeout=180s \
  || warn "под БД не готов за 180s — проверьте: kubectl describe pod vacancy-scout-db-0 -n $NAMESPACE"
"${KUBECTL[@]}" rollout status "deployment/vacancy-scout-redis" -n "$NAMESPACE" --timeout=120s || true

# --- Порт приложения (Traefik) ----------------------------------------------
# Внутри кластера Traefik всегда слушает 80; наружу его выводит ServiceLB.
# Если 80 занят (веб-интерфейс NAS и т.п.) — меняем port у сервиса traefik.
ensure_traefik_port() {
  local idx cur
  idx="$("${KUBECTL[@]}" get svc traefik -n kube-system \
        -o jsonpath='{range .spec.ports[*]}{.name}{"|"}{.port}{"\n"}{end}' 2>/dev/null \
        | awk -F'|' '$1=="web" {print NR; exit}')" || true
  if [ -z "$idx" ]; then
    warn "сервис traefik в kube-system не найден — порт не настраиваем"
    return 0
  fi
  idx=$((idx - 1))
  cur="$("${KUBECTL[@]}" get svc traefik -n kube-system -o jsonpath="{.spec.ports[${idx}].port}")"
  if [ "$cur" = "$APP_PORT" ]; then
    info "Traefik: наружу уже порт ${APP_PORT}"
    return 0
  fi
  info "Traefik: меняю наружный порт ${cur} → ${APP_PORT}"
  "${KUBECTL[@]}" patch svc traefik -n kube-system --type=json \
    -p "[{\"op\":\"replace\",\"path\":\"/spec/ports/${idx}/port\",\"value\":${APP_PORT}}]"
  "${KUBECTL[@]}" rollout status "daemonset/svclb-traefik" -n kube-system --timeout=120s 2>/dev/null \
    || sleep 5   # ServiceLB пересоздаёт svclb-под под новый порт
}
ensure_traefik_port

# --- systemd-таймер автодеплоя ----------------------------------------------
# Запись юнитов и systemctl доступны только root; без root ставим cron в
# пользовательский crontab.
if [ "$(id -u)" -eq 0 ] && command -v systemctl >/dev/null 2>&1; then
  info "Ставим systemd-таймер (${UNIT}.timer, интервал ${INTERVAL}) ..."
  cat > "${UNIT_DIR}/${UNIT}.service" <<EOF
[Unit]
Description=VacancyScout: проверка новых образов в GHCR и обновление k3s
After=network-online.target
Wants=network-online.target

[Service]
Type=oneshot
ExecStart=${SCRIPT_DIR}/update.sh
TimeoutStartSec=10min
EOF
  cat > "${UNIT_DIR}/${UNIT}.timer" <<EOF
[Unit]
Description=VacancyScout: автопроверка новых образов каждые ${INTERVAL}

[Timer]
OnBootSec=2min
OnUnitActiveSec=${INTERVAL}
AccuracySec=30s
Unit=${UNIT}.service

[Install]
WantedBy=timers.target
EOF
  systemctl daemon-reload
  systemctl enable --now "${UNIT}.timer"
  systemctl start "${UNIT}.service" || warn "первый прогон update.sh завершился с ошибкой (образы ещё не опубликованы?)"
else
  warn "не root (или нет systemctl) — systemd-таймер не установлен."
  if [ "$(id -u)" -eq 0 ]; then
    warn "Запустите с root, чтобы поставить таймер: sudo $0 ${APP_PORT}"
  else
    warn "Добавьте автопроверку в пользовательский crontab (crontab -e):"
    warn "  */5 * * * * ${SCRIPT_DIR}/update.sh >> /tmp/vacancy-scout-update.log 2>&1"
    warn "или повторите установку от root: sudo $0 ${APP_PORT}"
  fi
fi

# --- Статус ------------------------------------------------------------------
echo
info "Состояние кластера:"
"${KUBECTL[@]}" get namespace "$NAMESPACE" >/dev/null 2>&1 && "${KUBECTL[@]}" get all,ingress -n "$NAMESPACE" || true

echo
HOST_IP="$(ip -4 route get 1.1.1.1 2>/dev/null | sed -n 's/.* src \([0-9.]*\).*/\1/p')" || HOST_IP=""
if [ -z "$HOST_IP" ]; then
  HOST_IP="$(hostname -I 2>/dev/null | awk '{print $1}')" || HOST_IP=""
fi
info "Приложение: http://${HOST_IP:-<IP-сервера>}:${APP_PORT}/"
echo
info "Готово. Дальше:"
echo "  1. GitHub → Packages → work-agregator-backend и work-agregator-frontend"
echo "     → Package settings → Change visibility → Public"
echo "     (без этого и кластер, и update.sh не смогут читать образы; для приватных"
echo "      пакетов добавьте в ${UNIT_DIR}/${UNIT}.service в раздел [Service]:"
echo "      Environment=GHCR_USER=<login> Environment=GHCR_TOKEN=<pat>)"
echo "  2. git push в master → CI соберёт и опубликует образы"
echo "  3. в течение ~5 минут таймер сам применит новую версию."
echo "  4. Если нужна генерация писем через LM Studio — укажите его адрес"
echo "     (этот файл живёт только на сервере и в репозиторий не попадает):"
echo "       mkdir -p ~/.config/vacancy-scout && echo 'http://<host-LM-Studio>:1234/v1' > ~/.config/vacancy-scout/lmstudio-url"
echo
echo "  Ручная проверка:  ${SCRIPT_DIR}/update.sh --status"
echo "  Ручное обновление: ${SCRIPT_DIR}/update.sh"
echo "  Лог таймера:      journalctl -u ${UNIT}.service -f"
