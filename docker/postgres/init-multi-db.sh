#!/bin/bash
# PostgreSQL multi-database init script
# Creates logical databases for each service (Database-per-Service pattern)
# AS-01 / RNF-014: isolated logical DBs in one container
set -e

DEFAULT_DB="${POSTGRES_DB:-$POSTGRES_USER}"

for db in core_db ticketing_db notifications_db disruptions_db; do
    echo "Initializing database: $db"
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DEFAULT_DB" -tc "SELECT 1 FROM pg_database WHERE datname = '$db'" | grep -q 1 || \
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DEFAULT_DB" -c "CREATE DATABASE $db;"
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DEFAULT_DB" -c "GRANT ALL PRIVILEGES ON DATABASE $db TO \"$POSTGRES_USER\";"
done

echo "Multi-database init complete: core_db, ticketing_db, notifications_db, disruptions_db"
