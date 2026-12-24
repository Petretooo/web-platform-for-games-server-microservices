#!/usr/bin/env bash
# DB-01: per-service database ownership and least privilege.
#
# Runs once, on first MySQL initialization (fresh data volume), via
# docker-entrypoint-initdb.d. Each relational service gets its own
# MySQL user granted ALL PRIVILEGES on its own schema only, so a
# compromised game-service credential cannot read or write any other
# service's schema. security-service gets no database user at all: it
# has no JPA/datasource (MIG-01) and reaches user data through
# user-service over HTTP.
#
# Passwords come from the environment (docker-compose.yml supplies
# dev defaults); real deployments must override them. Re-running
# `docker compose down -v` re-initializes the volume with these grants.
set -euo pipefail

mysql -uroot -p"${MYSQL_ROOT_PASSWORD:-root}" <<SQL
CREATE DATABASE IF NOT EXISTS social_gaming_platform_user_service;
CREATE DATABASE IF NOT EXISTS social_gaming_platform_hangman_service;
CREATE DATABASE IF NOT EXISTS social_gaming_platform_tictactoe_service;
CREATE DATABASE IF NOT EXISTS social_gaming_platofrm_stats;

CREATE USER IF NOT EXISTS 'user_service_app'@'%' IDENTIFIED BY '${USER_SERVICE_DB_PASSWORD:-dev-user-service-password}';
CREATE USER IF NOT EXISTS 'hangman_app'@'%' IDENTIFIED BY '${HANGMAN_DB_PASSWORD:-dev-hangman-password}';
CREATE USER IF NOT EXISTS 'tictactoe_app'@'%' IDENTIFIED BY '${TICTACTOE_DB_PASSWORD:-dev-tictactoe-password}';
CREATE USER IF NOT EXISTS 'stats_app'@'%' IDENTIFIED BY '${STATS_DB_PASSWORD:-dev-stats-password}';

GRANT ALL PRIVILEGES ON social_gaming_platform_user_service.* TO 'user_service_app'@'%';
GRANT ALL PRIVILEGES ON social_gaming_platform_hangman_service.* TO 'hangman_app'@'%';
GRANT ALL PRIVILEGES ON social_gaming_platform_tictactoe_service.* TO 'tictactoe_app'@'%';
GRANT ALL PRIVILEGES ON social_gaming_platofrm_stats.* TO 'stats_app'@'%';

FLUSH PRIVILEGES;
SQL
