#!/usr/bin/env bash
# StockFlow — throwaway MySQL 8 dev instance for local verification.
# Creates a private datadir inside the repo (.mysql-data, git-ignored),
# starts mysqld on port 3307 with an empty root password, creates
# stockflow_db and a dedicated 'stockflow' user, then loads the SQL scripts.
#
# NOTE: this is only for development/verification. For real use, point
# DB_URL/DB_USERNAME/DB_PASSWORD at your own MySQL server (default :3306).
set -euo pipefail

MYSQLD="/c/Program Files/MySQL/MySQL Server 8.0/bin/mysqld.exe"
MYSQL="/c/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DATA="$ROOT/.mysql-data"
PORT=3307

if [ ! -d "$DATA/mysql" ]; then
  mkdir -p "$DATA"
  "$MYSQLD" --no-defaults --initialize-insecure --datadir="$DATA" --console
  # init-created UNDO tablespaces are not registered in the DD; remove them
  rm -f "$DATA"/undo_00* "$DATA"/undo_1_trunc.log
fi

"$MYSQLD" --no-defaults --datadir="$DATA" --port=$PORT --mysqlx=OFF \
  --console --bind-address=127.0.0.1 &
MYSQLD_PID=$!
sleep 6

"$MYSQL" -u root -h 127.0.0.1 -P $PORT <<'SQL'
CREATE DATABASE IF NOT EXISTS stockflow_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'stockflow'@'%' IDENTIFIED BY 'StockFlow!Dev2026';
GRANT ALL PRIVILEGES ON stockflow_db.* TO 'stockflow'@'%';
FLUSH PRIVILEGES;
SQL

for f in schema indexes procedures triggers views sample_data; do
  "$MYSQL" -u root -h 127.0.0.1 -P $PORT stockflow_db < "$ROOT/database/$f.sql"
  echo "applied $f.sql"
done

echo "Dev MySQL running on 127.0.0.1:$PORT (pid $MYSQLD_PID)"
echo "Backend env: DB_URL=jdbc:mysql://127.0.0.1:$PORT/stockflow_db?..."
echo "            DB_USERNAME=stockflow  DB_PASSWORD=StockFlow!Dev2026"
echo "Stop with: kill $MYSQLD_PID"
