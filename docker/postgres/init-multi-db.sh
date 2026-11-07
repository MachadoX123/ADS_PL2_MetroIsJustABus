#!/bin/bash
# PostgreSQL multi-database init script
# Creates logical databases for each service (Database-per-Service pattern)
# AS-01 / RNF-014: isolated logical DBs in one container
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE DATABASE core_db;
    CREATE DATABASE ticketing_db;
    CREATE DATABASE notifications_db;
    CREATE DATABASE disruptions_db;

    GRANT ALL PRIVILEGES ON DATABASE core_db TO "$POSTGRES_USER";
    GRANT ALL PRIVILEGES ON DATABASE ticketing_db TO "$POSTGRES_USER";
    GRANT ALL PRIVILEGES ON DATABASE notifications_db TO "$POSTGRES_USER";
    GRANT ALL PRIVILEGES ON DATABASE disruptions_db TO "$POSTGRES_USER";
EOSQL

echo "Multi-database init complete: core_db, ticketing_db, notifications_db, disruptions_db"
