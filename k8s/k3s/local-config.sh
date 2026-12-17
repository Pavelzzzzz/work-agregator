#!/usr/bin/env bash
# VacancyScout — сервер-локальные значения внутри manifests.yaml.
#
# Приватные адреса (IP машины, где запущен LM Studio) не хранятся в публичном
# репозитории: в manifests.yaml стоит плейсхолдер __LMSTUDIO_BASE_URL__, а его
# значение берётся из файла на сервере (по умолчанию
# ~/.config/vacancy-scout/lmstudio-url — одна строка вида
# http://host:1234/v1). Путь можно переопределить переменной окружения
# LMSTUDIO_URL_FILE.
#
# Файл подключается (source) из update.sh и bootstrap-k3s.sh.

LMSTUDIO_URL_FILE="${LMSTUDIO_URL_FILE:-$HOME/.config/vacancy-scout/lmstudio-url}"

# render_local_config <путь-к-manifests.yaml> — правит файл on-the-fly:
# подставляет значение из сервер-локального файла в плейсхолдеры.
render_local_config() {
  local file="${1:-}" url=''
  [ -n "$file" ] && [ -f "$file" ] || return 0
  grep -q '__LMSTUDIO_BASE_URL__' "$file" || return 0
  if [ -f "$LMSTUDIO_URL_FILE" ]; then
    url="$(tr -d '[:space:]' < "$LMSTUDIO_URL_FILE")"
  fi
  if [ -z "$url" ]; then
    echo "[WARN] LMSTUDIO_BASE_URL не задан: нет файла ${LMSTUDIO_URL_FILE} — в манифест подставлено пустое значение" >&2
  fi
  sed -i "s|__LMSTUDIO_BASE_URL__|${url}|g" "$file"
}
