#!/usr/bin/env bash
set -euo pipefail

# Read-only Flyway preflight runner for all 5 PostgreSQL databases.
# Requires: psql (postgresql-client).
# Optional env overrides (defaults match backend/src/main/resources/application.properties):
#   USER_DB_URL    (default: postgresql://localhost:5434/chatbot_user_db)
#   TENANT_DB_URL  (default: postgresql://localhost:5435/chatbot_tenant_db)
#   APP_DB_URL     (default: postgresql://localhost:5436/chatbot_app_db)
#   CONFIG_DB_URL  (default: postgresql://localhost:5439/chatbot_config_db)
#   MESSAGE_DB_URL (default: postgresql://localhost:5440/chatbot_message_db)
#   PGUSER / PGPASSWORD / PGSSLMODE as standard libpq env vars.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

USER_DB_URL="${USER_DB_URL:-postgresql://localhost:5434/chatbot_user_db}"
TENANT_DB_URL="${TENANT_DB_URL:-postgresql://localhost:5435/chatbot_tenant_db}"
APP_DB_URL="${APP_DB_URL:-postgresql://localhost:5436/chatbot_app_db}"
CONFIG_DB_URL="${CONFIG_DB_URL:-postgresql://localhost:5439/chatbot_config_db}"
MESSAGE_DB_URL="${MESSAGE_DB_URL:-postgresql://localhost:5440/chatbot_message_db}"

if ! command -v psql >/dev/null 2>&1; then
  echo "ERROR: psql is not installed or not in PATH." >&2
  exit 2
fi

blockers=0
warnings=0
errors=0

run_check() {
  local label="$1"
  local url="$2"
  local sql_file="$3"

  echo "=== [${label}] (${sql_file##*/}) ==="
  local output
  if ! output="$(PGOPTIONS='-c default_transaction_read_only=on' psql "$url" -v ON_ERROR_STOP=1 -AtF '|' -f "$sql_file")"; then
    echo "  ERROR: Failed to execute preflight for ${label}." >&2
    errors=$((errors + 1))
    return
  fi

  if [[ -z "$output" ]]; then
    echo "  (no rows returned)"
    return
  fi

  while IFS='|' read -r check_name migration severity issue_count note; do
    printf "  [%-7s] %-42s count=%-6s (%s)\n" "$severity" "$check_name" "$issue_count" "$migration"
    if [[ "$issue_count" =~ ^[0-9]+$ ]] && (( issue_count > 0 )); then
      echo "            -> $note"
      case "$severity" in
        BLOCKER) blockers=$((blockers + 1)) ;;
        WARN)    warnings=$((warnings + 1)) ;;
      esac
    fi
  done <<< "$output"
}

run_check "user+shared" "$USER_DB_URL" "$SCRIPT_DIR/user_shared_preflight.sql"
run_check "tenant"      "$TENANT_DB_URL" "$SCRIPT_DIR/tenant_preflight.sql"
run_check "app"         "$APP_DB_URL" "$SCRIPT_DIR/app_preflight.sql"
run_check "config"      "$CONFIG_DB_URL" "$SCRIPT_DIR/config_preflight.sql"
run_check "message"     "$MESSAGE_DB_URL" "$SCRIPT_DIR/message_preflight.sql"

echo ""
echo "Summary: blockers=${blockers}, warnings=${warnings}, errors=${errors}"
if (( errors > 0 || blockers > 0 )); then
  exit 1
fi
