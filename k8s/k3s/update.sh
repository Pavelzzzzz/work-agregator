#!/usr/bin/env bash
# VacancyScout — автообновление k3s из GitHub (манифесты + образы GHCR).
#
# 1. Скачивает свежий manifests.yaml из репозитория (master) и применяет его
#    (kubectl apply идемпотентен: неизменённые ресурсы не трогает). Репозиторий
#    — единственный источник истины: ручные правки локальной копии на сервере
#    будут перезаписаны при следующей проверке.
# 2. Запрашивает digest тега :latest у ghcr.io, сравнивает его с аннотацией
#    vacancy-scout/last-digest на Deployment и, если появилась новая версия,
#    закрепляет её через `kubectl set image ...@sha256:<digest>`
#    (пиннинг на digest — точный pull + откат через `kubectl rollout undo`).
#
# Использование:
#   ./update.sh            # проверить и обновить (то, что крутит systemd-таймер)
#   ./update.sh --status   # только показать состояние, ничего не менять
#
# Переменные окружения:
#   NAMESPACE       (по умолчанию vacancy-scout)
#   MANIFEST_REPO / MANIFEST_BRANCH / MANIFEST_PATH — источник manifests.yaml
#                   (по умолчанию Pavelzzzzz/work-agregator / master /
#                    k8s/k3s/manifests.yaml)
#   BACKEND_IMAGE   / FRONTEND_IMAGE — переопределение образов (для тестов)
#   GHCR_USER       / GHCR_TOKEN — если пакеты в GHCR приватные:
#                   GHCR_USER=github-username GHCR_TOKEN=ghp_xxx ./update.sh
#   LMSTUDIO_URL_FILE — файл с адресом LM Studio для подстановки в манифест
#                   (по умолчанию ~/.config/vacancy-scout/lmstudio-url,
#                    см. local-config.sh)
set -euo pipefail

NAMESPACE="${NAMESPACE:-vacancy-scout}"
ANNOTATION="vacancy-scout/last-digest"
BACKEND_IMAGE="${BACKEND_IMAGE:-ghcr.io/pavelzzzzz/work-agregator-backend}"
FRONTEND_IMAGE="${FRONTEND_IMAGE:-ghcr.io/pavelzzzzz/work-agregator-frontend}"
ROLLOUT_TIMEOUT="${ROLLOUT_TIMEOUT:-300s}"
MANIFEST_REPO="${MANIFEST_REPO:-Pavelzzzzz/work-agregator}"
MANIFEST_BRANCH="${MANIFEST_BRANCH:-master}"
MANIFEST_PATH="${MANIFEST_PATH:-k8s/k3s/manifests.yaml}"
RAW_MANIFEST_URL="https://raw.githubusercontent.com/${MANIFEST_REPO}/${MANIFEST_BRANCH}/${MANIFEST_PATH}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOCAL_MANIFEST="${SCRIPT_DIR}/manifests.yaml"

# Сервер-локальные значения (адрес LM Studio) подставляются в скачанный
# манифест перед применением: приватный IP не хранится в публичном репозитории.
# shellcheck source=./local-config.sh
source "${SCRIPT_DIR}/local-config.sh"

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC} $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $*"; }
error() { echo -e "${RED}[ERROR]${NC} $*" >&2; }

MODE="update"
case "${1:-}" in
  --status) MODE="status" ;;
  -h|--help)
    awk 'NR>1 && /^#/ { sub(/^# ?/, ""); print; next } NR>1 { exit }' "${BASH_SOURCE[0]}"
    exit 0 ;;
  "") ;;
  *) error "неизвестный аргумент: $1 (см. --help)"; exit 2 ;;
esac

# --- kubectl -----------------------------------------------------------------
if command -v kubectl >/dev/null 2>&1; then
  KUBECTL=(kubectl)
elif command -v k3s >/dev/null 2>&1; then
  KUBECTL=(k3s kubectl)
else
  error "kubectl не найден. Установите k3s или kubectl."
  exit 1
fi
if ! "${KUBECTL[@]}" cluster-info >/dev/null 2>&1; then
  error "нет доступа к кластеру (${KUBECTL[*]} cluster-info не проходит) — запустите через sudo."
  exit 1
fi

# --- GHCR --------------------------------------------------------------------
# Публичный пакет: анонимный токен. Приватный: GHCR_USER/GHCR_TOKEN.
ghcr_token() {
  local repo="$1" auth=() out
  if [ -n "${GHCR_TOKEN:-}" ]; then
    auth=(-u "${GHCR_USER:-$(whoami)}:${GHCR_TOKEN}")
  fi
  out="$(curl -fsS --max-time 30 "${auth[@]}" \
    "https://ghcr.io/token?service=ghcr.io&scope=repository:${repo}:pull" 2>/dev/null)" || return 1
  printf '%s' "$out" | sed -n 's/.*"token"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'
}

# digest тега :latest образа ghcr.io/<repo>:latest
ghcr_digest() {
  local repo="$1" token headers digest
  if ! token="$(ghcr_token "$repo")" || [ -z "$token" ]; then
    error "GHCR отклонил доступ к ${repo}: пакет не существует или приватный."
    error "  Сделайте пакет Public (GitHub → Packages → Change visibility)"
    error "  или задайте GHCR_USER/GHCR_TOKEN (PAT с read:packages)."
    return 1
  fi
  headers="$(curl -fsS --max-time 30 -D - -o /dev/null \
    -H "Authorization: Bearer ${token}" \
    -H 'Accept: application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.oci.image.v1+json, application/vnd.docker.distribution.manifest.v2+json' \
    "https://ghcr.io/v2/${repo}/manifests/latest")" || {
      error "не удалось прочитать тег :latest у ${repo} (пакет приватный или тега ещё нет)"
      return 1
    }
  digest="$(printf '%s' "$headers" | tr -d '\r' | awk 'tolower($1)=="docker-content-digest:"{print $2}')"
  if [ -z "$digest" ]; then error "digest не получен для ${repo}"; return 1; fi
  printf '%s' "$digest"
}

# --- Kubernetes --------------------------------------------------------------
deploy_annotation() { # $1 = deployment
  "${KUBECTL[@]}" get deployment "$1" -n "$NAMESPACE" \
    -o go-template="{{index .metadata.annotations \"${ANNOTATION}\"}}" 2>/dev/null || true
}

current_image() { # $1 = deployment, $2 = container
  "${KUBECTL[@]}" get deployment "$1" -n "$NAMESPACE" \
    -o go-template="{{(index .spec.template.spec.containers 0).image}}" 2>/dev/null || true
}

process_image() { # $1 = image (ghcr.io/...), $2 = deployment, $3 = container
  local image="$1" deployment="$2" container="$3"
  local repo="${image#ghcr.io/}" remote applied
  remote="$(ghcr_digest "$repo")" || return 1
  applied="$(deploy_annotation "$deployment")"

  if [ "$MODE" = "status" ]; then
    echo "  ${deployment}:"
    echo "    GHCR :latest digest : ${remote}"
    echo "    применено (аннотация) : ${applied:-<нет>}"
    echo "    образ в Deployment   : $(current_image "$deployment" "$container")"
    if [ "$remote" = "$applied" ]; then
      info "  ${deployment}: актуален"
    else
      warn "  ${deployment}: есть новая версия — выполните ./update.sh"
    fi
    return 0
  fi

  if [ "$remote" = "$applied" ]; then
    info "${deployment}: обновлений нет (${remote})"
    return 0
  fi

  info "${deployment}: новая версия ${remote} → применяем"
  "${KUBECTL[@]}" set image "deployment/${deployment}" "${container}=${image}@${remote}" -n "$NAMESPACE"
  "${KUBECTL[@]}" rollout status "deployment/${deployment}" -n "$NAMESPACE" --timeout="$ROLLOUT_TIMEOUT"
  "${KUBECTL[@]}" annotate "deployment/${deployment}" "${ANNOTATION}=${remote}" --overwrite -n "$NAMESPACE"
  info "${deployment}: обновлён до ${remote}"
}

# --- manifests.yaml из репозитория --------------------------------------------
# Репозиторий — источник истины: скачиваем свежий manifests.yaml, применяем его
# и заменяем локальную копию на сервере. kubectl apply идемпотентен: если манифест
# не менялся, ресурсы не пересоздаются (поды не мигают). Пиннинг образов на digest
# (аннотация vacancy-scout/last-digest + set image) переживает apply, т.к. поле
# image в файле не меняется.
sync_manifests() {
  local tmp rc=0
  tmp="$(mktemp)" || { warn "не удалось создать временный файл"; return 1; }
  if ! curl -fsSL --max-time 30 -o "$tmp" "$RAW_MANIFEST_URL"; then
    error "не удалось скачать manifests.yaml из ${RAW_MANIFEST_URL} — оставляю локальную копию"
    rm -f "$tmp"
    return 1
  fi
  # Подстановка сервер-локальных значений (адрес LM Studio) — см. local-config.sh.
  render_local_config "$tmp"

  if [ "$MODE" = "status" ]; then
    if cmp -s "$tmp" "$LOCAL_MANIFEST" 2>/dev/null; then
      info "manifests.yaml: совпадает с репозиторием"
    else
      warn "manifests.yaml: в репозитории новая версия — выполните ./update.sh"
      rc=1
    fi
    rm -f "$tmp"
    return "$rc"
  fi

  info "manifests.yaml: применяю версию из репозитория (${RAW_MANIFEST_URL})"
  if "${KUBECTL[@]}" apply -f "$tmp"; then
    cp -f "$tmp" "$LOCAL_MANIFEST" 2>/dev/null || true
    info "manifests.yaml: применён"
  else
    error "kubectl apply не прошёл — манифест из репозитория невалиден; оставляю локальную копию"
    rm -f "$tmp"
    return 1
  fi
  rm -f "$tmp"
  return 0
}

echo "=== VacancyScout: проверка образов в GHCR (режим: ${MODE}) ==="
rc=0
sync_manifests || rc=1
process_image "$BACKEND_IMAGE"  vacancy-scout-backend  backend  || rc=1
process_image "$FRONTEND_IMAGE" vacancy-scout-frontend frontend || rc=1

if [ "$MODE" = "update" ] && [ "$rc" -eq 0 ]; then
  echo
  info "Поды:"
  "${KUBECTL[@]}" get pods -n "$NAMESPACE" -l 'app.kubernetes.io/part-of=vacancy-scout' \
    -o wide 2>/dev/null || "${KUBECTL[@]}" get pods -n "$NAMESPACE"
fi
exit "$rc"
