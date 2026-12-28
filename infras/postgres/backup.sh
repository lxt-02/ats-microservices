#!/bin/sh
# Backs up the databases and the uploaded files (NFR-SAFE-01).
#   sh backup.sh       runs every night at 01:00 GMT+7
#   sh backup.sh now   runs once
# Restore one database (the services must be stopped):
#   docker compose exec -T db pg_restore -U ats -d ats_core --clean --if-exists < backups/ats_core-<time>.dump
set -eu

DIRECTORY=${BACKUP_DIRECTORY:-/backups}
KEEP_DAYS=${BACKUP_KEEP_DAYS:-30}
FILES=${BACKUP_FILES:-/data}

run() {
    time=$(date -u +%Y%m%d-%H%M%S)
    for database in ats_identity ats_core ats_notification; do
        file="$DIRECTORY/$database-$time.dump"
        # Only a complete dump that can be read gets its final name
        pg_dump -Fc -f "$file.part" "$database" || return 1
        pg_restore -l "$file.part" > /dev/null || return 1
        mv "$file.part" "$file" || return 1
    done
    if [ -d "$FILES" ]; then
        file="$DIRECTORY/files-$time.tgz"
        tar czf "$file.part" -C "$FILES" . || return 1
        mv "$file.part" "$file" || return 1
    fi
    find "$DIRECTORY" -maxdepth 1 -type f \( -name 'ats_*.dump' -o -name 'files-*.tgz' -o -name '*.part' \) \
        -mtime "+$KEEP_DAYS" -delete
    echo "Backup $time finished"
}

if [ "${1:-}" = now ]; then
    run
    exit
fi
while true; do
    # 18:00 UTC is 01:00 in Vietnam
    sleep $(( (18 * 3600 - $(date -u +%s) % 86400 + 86400) % 86400 + 1 ))
    run || echo "Backup failed; the next attempt is tomorrow" >&2
done
