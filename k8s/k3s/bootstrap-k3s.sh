#!/usr/bin/env bash
# VacancyScout — первичная установка на k3s.
#
# 1. Проверяет k3s/kubectl и curl.
# 2. Применяет manifests.yaml (namespace, БД, Redis, backend, frontend, ingress).
# 3. Ставит systemd-юнит + таймер, который каждые 5 минут запускает update.sh
#    и автоматически подхватывает новые образы из GHCR.
#
# Запуск (из папки с файлами):
#   sudo ./bootstrap-k3s.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NAMESPACE="vacancy-scout"
UNIT="vacancy-scout-update"
UNIT_DIR="${UNIT_DIR:-/etc/systemd/system}"
INTERVAL="${UPDATE_INTERVAL:-5min}"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC} $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; exit 1; }

[ -f "$SCRIPT_DIR/manifests.yaml" ] || error "manifests.yaml не найден рядом со скриптом ($SCRIPT_DIR)"
[ -f "$SCRIPT_DIR/update.sh" ]      || error "update.sh не найден рядом со скриптом ($SCRIPT_DIR)"
[ "$(id -u)" -eq 0 ] || error "запустите через sudo: sudo ./bootstrap-k3s.sh"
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
info "Применяем манифесты из $SCRIPT_DIR/manifests.yaml ..."
"${KUBECTL[@]}" apply -f "$SCRIPT_DIR/manifests.yaml"

info "Ожидание PostgreSQL ..."
"${KUBECTL[@]}" wait --for=condition=ready "pod/vacancy-scout-db-0" -n "$NAMESPACE" --timeout=180s \
  || warn "под БД не готов за 180s — проверьте: kubectl describe pod vacancy-scout-db-0 -n $NAMESPACE"
"${KUBECTL[@]}" rollout status "deployment/vacancy-scout-redis" -n "$NAMESPACE" --timeout=120s || true

# --- systemd-таймер автодеплоя ----------------------------------------------
if command -v systemctl >/dev/null 2>&1; then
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
  warn "systemctl не найден — таймер не установлен. Добавьте в cron вручную:"
  warn "  */5 * * * * ${SCRIPT_DIR}/update.sh >> /var/log/vacancy-scout-update.log 2>&1"
fi

# --- Статус ------------------------------------------------------------------
echo
info "Состояние кластера:"
"${KUBECTL[@]}" get namespace "$NAMESPACE" >/dev/null 2>&1 && "${KUBECTL[@]}" get all,ingress -n "$NAMESPACE" || true

echo
info "Готово. Дальше:"
echo "  1. GitHub → Packages → work-agregator-backend и work-agregator-frontend"
echo "     → Package settings → Change visibility → Public"
echo "     (без этого и кластер, и update.sh не смогут читать образы; для приватных"
echo "      пакетов добавьте в ${UNIT_DIR}/${UNIT}.service в раздел [Service]:"
echo "      Environment=GHCR_USER=<login> Environment=GHCR_TOKEN=<pat>)"
echo "  2. git push в master → CI соберёт и опубликует образы"
echo "  3. в течение ~5 минут таймер сам применит новую версию."
echo
echo "  Ручная проверка:  ${SCRIPT_DIR}/update.sh --status"
echo "  Ручное обновление: ${SCRIPT_DIR}/update.sh"
echo "  Лог таймера:      journalctl -u ${UNIT}.service -f"
