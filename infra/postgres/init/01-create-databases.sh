#!/usr/bin/env bash
# Runs once, on the first start of an empty data volume.
# Creates one database and one owning role each for the game service and Keycloak.
set -euo pipefail

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" --dbname postgres \
  -v game_user="$GAME_DB_USER" -v game_password="$GAME_DB_PASSWORD" \
  -v keycloak_user="$KEYCLOAK_DB_USER" -v keycloak_password="$KEYCLOAK_DB_PASSWORD" <<'SQL'
CREATE ROLE :"game_user" LOGIN PASSWORD :'game_password';
CREATE DATABASE game OWNER :"game_user";
REVOKE ALL ON DATABASE game FROM PUBLIC;

CREATE ROLE :"keycloak_user" LOGIN PASSWORD :'keycloak_password';
CREATE DATABASE keycloak OWNER :"keycloak_user";
REVOKE ALL ON DATABASE keycloak FROM PUBLIC;
SQL
