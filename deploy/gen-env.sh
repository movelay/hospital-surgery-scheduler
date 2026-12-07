#!/bin/sh
set -eu
out=${1:-"$(dirname "$0")/.env"}
rand() { openssl rand -base64 "$1" | tr -d '\n'; }
cat > "$out" <<EOF
MYSQL_ROOT_PASSWORD=$(rand 24)
DB_USERNAME=bed_app
DB_PASSWORD=$(rand 24)
JWT_SECRET=$(rand 48)
FIELD_KEY=$(openssl rand -base64 32 | tr -d '\n')
HASH_KEY=$(rand 32)
BACKUP_KEY=$(openssl rand -base64 32 | tr -d '\n')
ADMIN_USERNAME=bedadmin
ADMIN_PASSWORD=
BACKUP_DIR=./data/backups
CORS_ORIGINS=http://127.0.0.1:5173,http://localhost:8088
WEB_PORT=8088
APP_SWAGGER_ENABLED=true
DEMO_ENABLED=false
EOF
chmod 600 "$out"
echo "已写入 $out。请编辑 ADMIN_PASSWORD 后再启动。口令需含大写、小写和数字，至少 8 位。"
