#!/usr/bin/env bash
# Run only after starting a disposable Compose stack with a unique RF-035 project name.
set -euo pipefail

project=${1:-}
override=${2:-}
if [[ ! "$project" =~ ^mjb-rf035-[a-z0-9-]+$ || ! -f "$override" ]]; then
    printf 'Usage: %s mjb-rf035-<disposable-project> <compose-override>\n' "$0" >&2
    exit 2
fi

compose=("${DOCKER_BIN:-docker}" --context "${DOCKER_CONTEXT:-default}" compose
    --project-name "$project" -f docker-compose.yml -f "$override")

query() {
    "${compose[@]}" exec -T postgres sh -c 'psql -X -qAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$1"' sh "$1"
}

query core_db <<'SQL'
INSERT INTO planned_trips (id, schedule_id, trip_number, capacity)
VALUES ('b80e8400-e29b-41d4-a716-446655440035', '770e8400-e29b-41d4-a716-446655440000', 'RF035-FIXTURE', 48);
INSERT INTO trip_occurrences (id, planned_trip_id, service_date)
VALUES ('990e8400-e29b-41d4-a716-446655440035', 'b80e8400-e29b-41d4-a716-446655440035', DATE '2026-11-30');
SQL

count() {
    query core_db <<'SQL'
SELECT COUNT(*) FROM trip_occupancy_validations
WHERE occurrence_id = '990e8400-e29b-41d4-a716-446655440035';
SQL
}

test "$(count)" = 0
query ticketing_db <<'SQL'
INSERT INTO validation_event_outbox (id, occurrence_id, correlation_id)
VALUES ('aa0e8400-e29b-41d4-a716-446655440035', '990e8400-e29b-41d4-a716-446655440035', 'rf035-fixture');
SQL

deadline=$((SECONDS + ${RF035_TIMEOUT_SECONDS:-30}))
until [[ "$(count)" == 1 ]]; do
    if (( SECONDS >= deadline )); then
        printf 'RF-035: expected occupancy 1 from the outbox, got %s\n' "$(count)" >&2
        exit 1
    fi
    sleep 1
done

published() {
    query ticketing_db <<'SQL'
SELECT COUNT(*) FROM validation_event_outbox
WHERE id = 'aa0e8400-e29b-41d4-a716-446655440035' AND published_at IS NOT NULL;
SQL
}

until [[ "$(published)" == 1 ]]; do
    if (( SECONDS >= deadline )); then
        printf 'RF-035: occupancy applied but outbox publication was not marked confirmed.\n' >&2
        exit 1
    fi
    sleep 1
done
printf 'RF-035: occupancy 0 -> 1 and outbox publication confirmed.\n'
