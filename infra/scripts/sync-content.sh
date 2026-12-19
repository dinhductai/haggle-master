#!/usr/bin/env bash
# Sends the game content and art (kept outside git) from this machine to the VPS, then restarts
# game-service so it reads the new content (docs/plans/M5-deploy.md, question 2).
#   sync-content.sh <ssh destination, e.g. deploy@vps>
# Settings (environment): HM_CONTENT_DIR (default ../content next to the repo), HM_ART_DIR
# (default ../design/art), HM_HOME on the VPS (default /srv/hagglemaster).
# Uses tar over ssh (no rsync needed, so it runs from Git Bash on Windows too). Files are copied
# over the old ones in place, because Caddy and game-service have them bind-mounted; files that
# no longer exist here are removed there.
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "usage: $0 <ssh destination>" >&2
  exit 2
fi
destination="$1"
repo_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
content_dir="${HM_CONTENT_DIR:-$repo_dir/../content}"
art_dir="${HM_ART_DIR:-$repo_dir/../design/art}"
home="${HM_HOME:-/srv/hagglemaster}"

[[ -f "$content_dir/market-layout.json" ]] || { echo "no content in $content_dir" >&2; exit 1; }
[[ -f "$art_dir/game/manifest.json" ]] || { echo "no art in $art_dir/game" >&2; exit 1; }

# One archive: content/ and art/game/.
tar -czf - -C "$content_dir/.." "$(basename "$content_dir")" --transform "s#^$(basename "$content_dir")#content#" \
  -C "$art_dir" game --transform 's#^game#art/game#' |
  ssh "$destination" "cat > /tmp/hagglemaster-content.tgz"

ssh "$destination" HM_HOME="$home" bash -s <<'REMOTE'
set -euo pipefail
staging="$(mktemp -d)"
trap 'rm -rf "$staging" /tmp/hagglemaster-content.tgz' EXIT
tar -xzf /tmp/hagglemaster-content.tgz -C "$staging"
for part in content art/game; do
  mkdir -p "$HM_HOME/$part"
  cp -a "$staging/$part/." "$HM_HOME/$part/"
  (cd "$HM_HOME/$part" && find . -type f) | while read -r file; do
    [[ -e "$staging/$part/$file" ]] || rm -f "$HM_HOME/$part/$file"
  done
done
docker compose -f "$HM_HOME/infra/docker-compose.yml" --env-file "$HM_HOME/infra/.env.prod" \
  restart game-service
echo "content synced; game-service restarted"
REMOTE
