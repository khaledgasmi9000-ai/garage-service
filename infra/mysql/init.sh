#!/bin/bash
# Runs once, when the MySQL volume is empty.
# One database and one user per service: nobody can read another service's data.
set -e

create() {
  MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE DATABASE $1_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER '$1'@'%' IDENTIFIED BY '$2';
GRANT ALL PRIVILEGES ON $1_db.* TO '$1'@'%';
SQL
}

create workshop "$WORKSHOP_DB_PASSWORD"
create inventory "$INVENTORY_DB_PASSWORD"
create billing "$BILLING_DB_PASSWORD"
create notification "$NOTIFICATION_DB_PASSWORD"
create keycloak "$KEYCLOAK_DB_PASSWORD"
