#!/usr/bin/env bash
set -euo pipefail
umask 077

: "${PGDATABASE:?Set the database name}"
: "${PGUSER:?Set the backup database role}"
: "${BACKUP_AGE_RECIPIENT:?Set the public age recipient}"
: "${BACKUP_REMOTE:?Set the rclone remote and path}"

stamp=$(date -u +%Y%m%dT%H%M%SZ)
name="findetect-$stamp.dump.age"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT

pg_dump --format=custom --no-owner --no-acl |
    age --encrypt --recipient "$BACKUP_AGE_RECIPIENT" --output "$scratch/$name"
rclone copyto "$scratch/$name" "${BACKUP_REMOTE%/}/$name"
