#!/bin/bash
# Daily copy of the five databases, in one compressed file.
#   backup.sh              runs for ever: one backup a day, at BACKUP_TIME
#   backup.sh now          makes one at once
#   backup.sh restore X    puts the databases back as they were in file X (see scripts/restore-backup.bat)
#   backup.sh check        fails when the last daily backup is missing (health check)
set -uo pipefail
umask 077

DIR=${BACKUP_FOLDER:-/backups}
TIME=${BACKUP_TIME:-02:00}
KEEP=${BACKUP_KEEP:-14}
LOCK=/tmp/backup.lock
DATABASES="workshop_db inventory_db notification_db keycloak_db"
export MYSQL_PWD=${MYSQL_ROOT_PASSWORD:?}

# billing_db does not exist yet on an installation older than Billing (see infra/move-invoices.mjs).
has_billing() { [[ -n $(mysql -hmysql -uroot -N -e "SHOW DATABASES LIKE 'billing\_db'") ]]; }

log() { echo "$(date '+%F %T') $*"; }

# Names sort by date: garage_2026-12-28_020000.sql.gz
files() { find "$DIR" -maxdepth 1 -type f -name 'garage_????-??-??_??????.sql.gz' -printf '%f\n' | sort; }

# The name that a backup made at the last planned time would have.
due() {
  local day=today
  [[ $(date +%H:%M) < $TIME ]] && day=yesterday
  echo "garage_$(date -d "$day" +%F)_${TIME/:/}00.sql.gz"
}

# A backup is missing when none was made since the last planned time.
# This also covers a computer that was off at that moment: the backup is made at the next start.
missing() {
  local last
  last=$(files | tail -n 1)
  [[ -z $last || $last < $(due) ]]
}

# One connection and one transaction: the databases are copied as they were at the same moment,
# without blocking the users.
dump() {
  local names=$DATABASES
  mysqladmin -hmysql -uroot ping >/dev/null || return 1
  has_billing && names+=" billing_db"
  mysqldump -hmysql -uroot --databases $names --add-drop-database --single-transaction \
    --routines --events --triggers --no-tablespaces --set-gtid-purged=OFF
}

# The last line that mysqldump writes is the proof that nothing is cut.
complete() { gzip -dc "$1" 2>/dev/null | tail -n 1 | grep -q '^-- Dump completed'; }

backup() {
  local name partial
  name="garage_$(date +%F_%H%M%S).sql.gz"
  partial="$DIR/.$name.partial"
  if dump | gzip > "$partial" && complete "$partial" && mv "$partial" "$DIR/$name"; then
    log "Backup made: $name ($(stat -c %s "$DIR/$name") bytes)"
  else
    rm -f "$partial"
    log "BACKUP FAILED"
    return 1
  fi
}

# Only runs after a successful backup, so that failures never empty the folder.
remove_old() {
  files | head -n "-$KEEP" | while read -r name; do
    rm -f "$DIR/$name" && log "Old backup removed: $name"
  done
}

restore() {
  local file="$DIR/$1"
  if [[ $1 == */* || ! -f $file ]] || ! complete "$file"; then
    log "Not a complete backup: $1"
    return 1
  fi
  log "Saving the present state first"
  backup || return 1
  log "Restoring $1"
  if gzip -dc "$file" | mysql -hmysql -uroot; then
    log "Restored: $1"
    # The invoices of an older backup are in workshop_db: those of today must not stay beside them.
    if [[ $(gzip -dc "$file" | grep -c '^USE `billing_db`') == 0 ]]; then
      mysql -hmysql -uroot -e "DROP DATABASE IF EXISTS billing_db" || return 1
      log "This backup is older than Billing: its invoices must be moved with infra/move-invoices.mjs"
      return 3
    fi
  else
    log "RESTORE FAILED. The databases may be incomplete: restore the backup made just before."
    return 1
  fi
}

# Two backups at the same time, or one during a restore, would mix.
alone() {
  local tries=0
  until mkdir "$LOCK" 2>/dev/null; do
    ((++tries > 600)) && { log "Another backup is still running"; return 1; }
    sleep 1
  done
  trap "rmdir $LOCK" EXIT
}

[[ $TIME =~ ^([01][0-9]|2[0-3]):[0-5][0-9]$ ]] || { log "BACKUP_TIME must look like 02:00"; exit 1; }
[[ $KEEP =~ ^[1-9][0-9]*$ ]] || { log "BACKUP_KEEP must be 1 or more"; exit 1; }

case "${1:-}" in
  '')
    trap 'exit 0' TERM INT
    # Left by a stop in the middle of a backup.
    rmdir "$LOCK" 2>/dev/null
    rm -f "$DIR"/.garage_*.partial
    log "One backup a day at $TIME ($(date +%Z)). The last $KEEP are kept."
    while true; do
      if missing; then
        # Again inside the lock: a manual backup may just have been made.
        (alone && { ! missing || { backup && remove_old; }; }) || { sleep 300 & wait $!; }
      fi
      sleep 30 & wait $!
    done
    ;;
  now) alone && backup && remove_old ;;
  restore) alone && restore "${2:-}" ;;
  check) ! missing ;;
  *) echo "Usage: backup.sh [now | restore FILE | check]"; exit 1 ;;
esac
