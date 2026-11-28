#!/usr/bin/env bash
# Run against a new disposable Compose stack with the Core and Ticketing migrations applied.
set -euo pipefail

project=${1:-}
override=${2:-}
if [[ ! "$project" =~ ^mjb-rf037-[a-z0-9-]+$ || ! -f "$override" ]]; then
    printf 'Usage: %s mjb-rf037-<disposable-project> <compose-override>\n' "$0" >&2
    exit 2
fi

frontend=$(realpath "${RF037_FRONTEND_DIR:-DEV/frontend}")
if [[ ! -x "$frontend/node_modules/.bin/playwright" ]]; then
    printf 'Install the frontend dependencies with npm ci before running this test.\n' >&2
    exit 2
fi
docker=("${DOCKER_BIN:-docker}" --context "${DOCKER_CONTEXT:-default}")
compose=("${docker[@]}" compose --project-name "$project" -f docker-compose.yml -f "$override")

query() {
    "${compose[@]}" exec -T postgres sh -c \
        'database=$1; shift; psql -X -qAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$database" "$@"' sh "$@"
}

IFS='|' read -r RF037_YESTERDAY RF037_TODAY RF037_TOMORROW < <(query core_db <<'SQL'
SELECT service_date - 1, service_date, service_date + 1
FROM (SELECT (CURRENT_TIMESTAMP AT TIME ZONE 'Europe/Lisbon')::date AS service_date) AS service;
SQL
)
export RF037_YESTERDAY RF037_TODAY RF037_TOMORROW

query core_db -v today="$RF037_TODAY" -v yesterday="$RF037_YESTERDAY" <<'SQL'
INSERT INTO planned_trips (id, schedule_id, trip_number, capacity, direction)
VALUES ('880e8400-e29b-41d4-a716-446655440037', '770e8400-e29b-41d4-a716-446655440000',
        'RF037-OCCUPANCY', 1, 'OUTBOUND');
INSERT INTO trip_occurrences (id, planned_trip_id, service_date)
VALUES ('990e8400-e29b-41d4-a716-446655440037', '880e8400-e29b-41d4-a716-446655440037', :'today'),
       ('990e8400-e29b-41d4-a716-446655440038', '880e8400-e29b-41d4-a716-446655440037', :'yesterday');
INSERT INTO trip_occupancy_validations (id, occurrence_id)
VALUES ('aa0e8400-e29b-41d4-a716-446655440038', '990e8400-e29b-41d4-a716-446655440038'),
       ('aa0e8400-e29b-41d4-a716-446655440039', '990e8400-e29b-41d4-a716-446655440038');
SQL

export RF037_STAFF_EMAIL="rf037-$(cat /proc/sys/kernel/random/uuid)@example.test"
export RF037_STAFF_PASSWORD="Rf037!$(cat /proc/sys/kernel/random/uuid)"
printf '{"email":"%s","password":"%s","name":"RF-037 Test Staff"}' "$RF037_STAFF_EMAIL" "$RF037_STAFF_PASSWORD" |
    "${compose[@]}" exec -T nginx curl -fsS -H 'Content-Type: application/json' --data-binary @- \
        http://localhost/api/v1/auth/register >/dev/null
query core_db -v staff_email="$RF037_STAFF_EMAIL" <<'SQL'
UPDATE users SET role = 'staff' WHERE email = :'staff_email';
SQL

signal_dir=$(mktemp -d)
publish_pid=
cleanup() {
    if [[ -n "$publish_pid" ]]; then
        kill "$publish_pid" 2>/dev/null || true
    fi
    rm -f -- "$signal_dir/publish"
    rmdir -- "$signal_dir"
}
trap cleanup EXIT
(
    deadline=$((SECONDS + 60))
    until [[ -f "$signal_dir/publish" ]]; do
        if (( SECONDS >= deadline )); then
            printf 'RF-037: Playwright did not reach the initial occupancy view.\n' >&2
            exit 1
        fi
        sleep 1
    done
    query ticketing_db <<'SQL'
INSERT INTO validation_event_outbox (id, occurrence_id, correlation_id)
VALUES ('aa0e8400-e29b-41d4-a716-446655440037', '990e8400-e29b-41d4-a716-446655440037', 'rf037-fixture');
SQL
) &
publish_pid=$!

"${docker[@]}" run --rm --user "$(id -u):$(id -g)" --network "${project}_mjb-network" \
    -e BASE_URL=http://nginx -e RF037_E2E=1 -e RF037_EVENT_SIGNAL=/fixture/publish \
    -e RF037_STAFF_EMAIL -e RF037_STAFF_PASSWORD -e RF037_YESTERDAY -e RF037_TODAY -e RF037_TOMORROW \
    -v "$frontend:/app" -v "$signal_dir:/fixture" -w /app \
    mcr.microsoft.com/playwright:v1.49.0-noble \
    ./node_modules/.bin/playwright test trip-occupancy.spec.ts --reporter=list
wait "$publish_pid"
publish_pid=
