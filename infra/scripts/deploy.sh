#!/usr/bin/env bash
# Rolls out one release on the VPS. Called by .github/workflows/deploy.yml over SSH:
#   deploy.sh <release.tar.gz> <image tag>
# The archive holds infra/ (compose file, Caddyfile, realm, postgres init, scripts) and frontend/
# (the built game). It never holds secrets: infra/.env.prod stays on the VPS. Content and art are
# synced separately (sync-content.sh).
#
# Layout under HM_HOME (default /srv/hagglemaster): infra/, frontend/, content/, art/, backups/.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "usage: $0 <release.tar.gz> <image tag>" >&2
  exit 2
fi
archive="$1"
tag="$2"
[[ "$tag" =~ ^[0-9a-f]{7,40}$ ]] || { echo "image tag must be a commit SHA: $tag" >&2; exit 2; }

home="${HM_HOME:-/srv/hagglemaster}"
env_file="$home/infra/.env.prod"
[[ -f "$env_file" ]] || { echo "missing $env_file (copy infra/.env.prod.example)" >&2; exit 1; }

log() { printf '%s deploy: %s\n' "$(date -u +%FT%TZ)" "$*"; }

staging="$(mktemp -d)"
trap 'rm -rf "$staging"' EXIT
tar -xzf "$archive" -C "$staging"

# Infra files: copied over the old ones; .env.prod is not in the archive, so it is kept.
caddyfile_before="$(sha256sum "$home/infra/Caddyfile" 2>/dev/null || true)"
mkdir -p "$home/infra"
cp -a "$staging/infra/." "$home/infra/"
caddyfile_after="$(sha256sum "$home/infra/Caddyfile")"

# Frontend: copied into the same folder (Caddy has it bind-mounted, so the folder itself must
# stay). Hashed assets get new names, index.html is replaced last, then files the new build no
# longer has are removed.
mkdir -p "$home/frontend"
cp -a "$staging/frontend/." "$home/frontend/"
cp -a "$staging/frontend/index.html" "$home/frontend/index.html"
(cd "$home/frontend" && find . -type f) | while read -r file; do
  [[ -e "$staging/frontend/$file" ]] || rm -f "$home/frontend/$file"
done

# Point both app images at this release.
sed -i -E \
  -e "s#^(GAME_IMAGE=[^:]+):.*#\1:$tag#" \
  -e "s#^(BFF_IMAGE=[^:]+):.*#\1:$tag#" \
  "$env_file"

compose=(docker compose -f "$home/infra/docker-compose.yml" --env-file "$env_file")
"${compose[@]}" pull --quiet game-service bff
"${compose[@]}" up -d --wait --remove-orphans
if [[ "$caddyfile_before" != "$caddyfile_after" ]]; then
  # cp rewrote the bind-mounted file in place; Caddy only needs to read it again (no downtime).
  "${compose[@]}" exec -T caddy caddy reload --config /etc/caddy/Caddyfile --adapter caddyfile
  log "Caddy reloaded the new Caddyfile"
fi
docker image prune -f >/dev/null
log "release $tag is up"
