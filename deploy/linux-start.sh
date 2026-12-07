#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
if [ -f "$root/deploy/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$root/deploy/.env"
  set +a
fi
: "${DB_URL:?请设置 DB_URL}"
: "${DB_USERNAME:?请设置 DB_USERNAME}"
: "${DB_PASSWORD:?请设置 DB_PASSWORD}"
: "${JWT_SECRET:?请设置 JWT_SECRET}"
: "${FIELD_KEY:?请设置 FIELD_KEY}"
: "${HASH_KEY:?请设置 HASH_KEY}"
: "${BACKUP_KEY:?请设置 BACKUP_KEY}"
export TZ=Asia/Shanghai
mkdir -p "${BACKUP_DIR:-$root/data/backups}"
jar=$root/backend/target/cardiology-bed.jar
if [ ! -f "$jar" ]; then
  (cd "$root/backend" && mvn -q -DskipTests package)
fi
exec java -jar "$jar"
