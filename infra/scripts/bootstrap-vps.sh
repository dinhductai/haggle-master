#!/usr/bin/env bash
# One-time setup of a fresh Ubuntu 24.04 VPS for the production stack (docs/07-infrastructure.md).
# Run as root, from a session logged in with your own SSH key (that key is copied to the deploy
# user before root login is turned off):
#   DOMAIN=example.com CI_PUBLIC_KEY="ssh-ed25519 AAAA... github-actions" bash bootstrap-vps.sh
#
# What it does (safe to run again):
#   1. security updates, Docker Engine + Compose plugin (official apt repo), ufw, fail2ban, rclone
#   2. user "deploy" (no password, member of docker) with root's SSH keys plus CI_PUBLIC_KEY
#   3. /srv/hagglemaster/{infra,frontend,content,art,backups} owned by deploy
#   4. infra/.env.prod with long random secrets, only if it does not exist yet
#   5. SSH: key only, no root login, no passwords; ufw allows 22, 80, 443 (tcp + udp)
#   6. automatic security updates, nightly backup cron for deploy (03:15 UTC)
# Optional: BACKUP_REMOTE (rclone destination such as "offsite:hagglemaster-backups") is written
# into the cron line; the remote itself is set up afterwards with `rclone config` as deploy.
set -euo pipefail

[[ $EUID -eq 0 ]] || { echo "run as root" >&2; exit 1; }
: "${DOMAIN:?set DOMAIN, e.g. DOMAIN=example.com}"
: "${CI_PUBLIC_KEY:?set CI_PUBLIC_KEY to the public half of the GitHub Actions deploy key}"
backup_remote="${BACKUP_REMOTE:-}"

home=/srv/hagglemaster
user=deploy
log() { printf '\n== %s\n' "$*"; }

# Refuse before changing anything if turning off root login would lock you out.
[[ -s /root/.ssh/authorized_keys ]] \
  || { echo "/root/.ssh/authorized_keys is empty: log in with an SSH key first" >&2; exit 1; }

log "packages"
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get upgrade -yq
apt-get install -yq ca-certificates curl ufw fail2ban unattended-upgrades rclone openssl

if ! command -v docker >/dev/null; then
  log "Docker Engine"
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  . /etc/os-release
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc]" \
    "https://download.docker.com/linux/ubuntu $VERSION_CODENAME stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update -q
  apt-get install -yq docker-ce docker-ce-cli containerd.io docker-buildx-plugin \
    docker-compose-plugin
fi
systemctl enable --now docker

log "user $user"
id "$user" >/dev/null 2>&1 || adduser --disabled-password --gecos "" "$user"
usermod -aG docker "$user"
install -m 700 -o "$user" -g "$user" -d "/home/$user/.ssh"
keys="/home/$user/.ssh/authorized_keys"
{ cat /root/.ssh/authorized_keys; printf '%s\n' "$CI_PUBLIC_KEY"; } | sort -u > "$keys.new"
install -m 600 -o "$user" -g "$user" "$keys.new" "$keys"
rm -f "$keys.new"

log "folders under $home"
for dir in infra frontend content art backups; do
  install -m 750 -o "$user" -g "$user" -d "$home/$dir"
done
chown "$user:$user" "$home"

env_file="$home/infra/.env.prod"
if [[ ! -f "$env_file" ]]; then
  log "new $env_file with random secrets"
  secret() { openssl rand -hex 32; }
  (umask 077; cat > "$env_file" <<EOF
# Written by bootstrap-vps.sh; see infra/.env.prod.example. Image tags are set by each deploy.
DOMAIN=$DOMAIN
GAME_IMAGE=ghcr.io/dinhductai/hagglemaster-game:none
BFF_IMAGE=ghcr.io/dinhductai/hagglemaster-bff:none
FRONTEND_DIR=$home/frontend
CONTENT_DIR=$home/content
ART_DIR=$home/art
POSTGRES_SUPERUSER=postgres
POSTGRES_SUPERUSER_PASSWORD=$(secret)
GAME_DB_USER=game
GAME_DB_PASSWORD=$(secret)
KEYCLOAK_DB_USER=keycloak
KEYCLOAK_DB_PASSWORD=$(secret)
REDIS_PASSWORD=$(secret)
KEYCLOAK_ADMIN_USER=admin
KEYCLOAK_ADMIN_PASSWORD=$(secret)
BFF_CLIENT_SECRET=$(secret)
EOF
  )
  chown "$user:$user" "$env_file"
fi

log "SSH: keys only, no root login"
cat > /etc/ssh/sshd_config.d/10-hagglemaster.conf <<'EOF'
PermitRootLogin no
PasswordAuthentication no
KbdInteractiveAuthentication no
PubkeyAuthentication yes
EOF
sshd -t
systemctl reload ssh

log "firewall"
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 443/udp
ufw --force enable

log "fail2ban and automatic security updates"
systemctl enable --now fail2ban
cat > /etc/apt/apt.conf.d/20auto-upgrades <<'EOF'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
EOF

log "nightly backup cron for $user"
cron_env=""
[[ -n "$backup_remote" ]] && cron_env="HM_BACKUP_REMOTE=$backup_remote "
printf 'CRON_TZ=UTC\n15 3 * * * %s%s/infra/scripts/backup.sh >> %s/backups/backup.log 2>&1\n' \
  "$cron_env" "$home" "$home" | crontab -u "$user" -

log "done"
echo "Next: from your machine run 'ssh $user@<this host>' to check the login works,"
echo "then add the GitHub secrets and run the first deploy (docs/07-infrastructure.md)."
