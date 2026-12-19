#!/usr/bin/env bash
# Restores both databases from one backup folder written by backup.sh
# (docs/07-infrastructure.md section 8).
#   restore.sh [--yes] <backup folder>
# The folder holds game.dump, keycloak.dump and SHA256SUMS. To restore an off-site copy, fetch it
# first, for example: rclone copy offsite:hagglemaster-backups/daily/<stamp> /tmp/<stamp>
#
# What it does: checks the checksums, stops the apps that use the databases (bff, game-service,
# keycloak), drops and recreates each database from its dump (owner and privileges come from the
# dump; the roles must exist, which the postgres init script guarantees), then starts the apps
# again and waits until they are healthy. Everything written since the backup is lost, so it asks
# first unless --yes is given.
# Settings (environment): HM_ENV_FILE, HM_PROJECT, as in backup.sh.
set -euo pipefail

assume_yes=false
if [[ "${1:-}" == "--yes" ]]; then assume_yes=true; shift; fi
if [[ $# -ne 1 ]]; then
  echo "usage: $0 [--yes] <backup folder>" >&2
  exit 2
fi
source_dir="$(cd "$1" && pwd)"

infra_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
env_file="${HM_ENV_FILE:-$infra_dir/.env.prod}"
compose=(docker compose -f "$infra_dir/docker-compose.yml" --env-file "$env_file")
if [[ -n "${HM_PROJECT:-}" ]]; then compose+=(-p "$HM_PROJECT"); fi

databases=(game keycloak)
apps=(bff game-service keycloak)

log() { printf '%s restore: %s\n' "$(date -u +%FT%TZ)" "$*"; }

(cd "$source_dir" && sha256sum --check --quiet SHA256SUMS)
for db in "${databases[@]}"; do
  [[ -f "$source_dir/$db.dump" ]] || { echo "missing $db.dump in $source_dir" >&2; exit 1; }
done
log "checksums match in $source_dir"

if ! $assume_yes; then
  read -r -p "Replace databases ${databases[*]} with this backup? Data written since then is lost. [y/N] " answer
  [[ "$answer" == [yY] ]] || { log "cancelled"; exit 1; }
fi

"${compose[@]}" stop "${apps[@]}"
for db in "${databases[@]}"; do
  # --clean --create: drop the database, create it again with the owner and privileges recorded
  # in the dump, then load it. Runs as the container's superuser.
  "${compose[@]}" exec -T postgres sh -c \
    'pg_restore -U "$POSTGRES_USER" -d postgres --clean --if-exists --create --exit-on-error' \
    <"$source_dir/$db.dump"
  log "$db restored"
done
# --no-recreate: start the same containers again, never rebuild them with another configuration.
"${compose[@]}" up -d --wait --no-recreate "${apps[@]}"
log "apps are healthy again"
