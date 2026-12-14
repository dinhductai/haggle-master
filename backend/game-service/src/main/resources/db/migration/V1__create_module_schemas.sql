-- One schema per Spring Modulith module keeps table ownership visible in the database.
-- Tables arrive from M1 in module-prefixed migrations (V2__player_init.sql, ...).
CREATE SCHEMA IF NOT EXISTS player;
CREATE SCHEMA IF NOT EXISTS market;
CREATE SCHEMA IF NOT EXISTS courtroom;
CREATE SCHEMA IF NOT EXISTS home;
CREATE SCHEMA IF NOT EXISTS shop;
