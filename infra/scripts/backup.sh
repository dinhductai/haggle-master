#!/usr/bin/env bash
# Nightly backup of both PostgreSQL databases (game, keycloak) of the production stack
# (docs/07-infrastructure.md section 8). Meant for cron on the VPS, for example:
#   15 3 * * * /srv/hagglemaster/infra/scripts/backup.sh >> /var/log/hagglemaster-backup.log 2>&1
#
# Each run writes <HM_BACKUP_DIR>/daily/<UTC time>/ with game.dump, keycloak.dump (pg_dump custom
# format, compressed) and SHA256SUMS. On Sundays the same folder is also copied to weekly/.
# Kept: 7 daily and 4 weekly backups, locally and on the remote.
#
# Settings (environment):
#   HM_BACKUP_DIR     local folder, default /srv/hagglemaster/backups
#   HM_BACKUP_REMOTE  rclone destination such as "offsite:hagglemaster-backups"; the remote is set
#                     up once with `rclone config` on the VPS, so no key is stored here. Unset means
#                     local only (a warning is printed: a backup on the same disk is not enough).
#   HM_ENV_FILE       compose env file, default infra/.env.prod next to this script
#   HM_PROJECT        compose project name, default the one in docker-compose.yml
# The dump runs inside the postgres container with its own superuser, so no password is read here.
set -euo pipefail
umask 077

infra_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
backup_dir="${HM_BACKUP_DIR:-/srv/hagglemaster/backups}"
env_file="${HM_ENV_FILE:-$infra_dir/.env.prod}"
compose=(docker compose -f "$infra_dir/docker-compose.yml" --env-file "$env_file")
if [[ -n "${HM_PROJECT:-}" ]]; then compose+=(-p "$HM_PROJECT"); fi

keep_daily_days=7
keep_weekly_days=28
databases=(game keycloak)

log() { printf '%s backup: %s\n' "$(date -u +%FT%TZ)" "$*"; }

mkdir -p "$backup_dir/daily" "$backup_dir/weekly"

# One run at a time (flock exists on the VPS; skipped where it does not, e.g. Git Bash).
if command -v flock >/dev/null; then
  exec 9>"$backup_dir/.lock"
  flock -n 9 || { log "another backup is running"; exit 1; }
fi

stamp="$(date -u +%Y-%m-%dT%H%M%SZ)"
target="$backup_dir/daily/$stamp"
work="$target.partial"
mkdir -p "$work"
trap 'rm -rf "$work"' EXIT

for db in "${databases[@]}"; do
  "${compose[@]}" exec -T postgres sh -c "pg_dump -U \"\$POSTGRES_USER\" -d $db -Fc" >"$work/$db.dump"
  # Prove the file can be read back before calling it a backup.
  "${compose[@]}" exec -T postgres pg_restore --list <"$work/$db.dump" >/dev/null
  log "$db: $(wc -c <"$work/$db.dump") bytes"
done
(cd "$work" && sha256sum ./*.dump >SHA256SUMS)
mv "$work" "$target"
trap - EXIT
log "written $target"

if [[ "$(date -u +%u)" == 7 ]]; then
  cp -r "$target" "$backup_dir/weekly/$stamp"
  log "weekly copy $stamp"
fi

find "$backup_dir/daily" -mindepth 1 -maxdepth 1 -type d -mtime +"$keep_daily_days" -exec rm -rf {} +
find "$backup_dir/weekly" -mindepth 1 -maxdepth 1 -type d -mtime +"$keep_weekly_days" -exec rm -rf {} +

if [[ -z "${HM_BACKUP_REMOTE:-}" ]]; then
  log "WARNING: HM_BACKUP_REMOTE is not set; this backup stays on the same disk as the database"
  exit 0
fi
rclone copy "$target" "$HM_BACKUP_REMOTE/daily/$stamp"
if [[ -d "$backup_dir/weekly/$stamp" ]]; then
  rclone copy "$target" "$HM_BACKUP_REMOTE/weekly/$stamp"
fi
# Remote pruning by age, never by mirroring the local folder: an empty local disk must not wipe
# the off-site copies.
rclone delete --min-age "${keep_daily_days}d" --rmdirs "$HM_BACKUP_REMOTE/daily"
rclone delete --min-age "${keep_weekly_days}d" --rmdirs "$HM_BACKUP_REMOTE/weekly"
log "uploaded to $HM_BACKUP_REMOTE"
