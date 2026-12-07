"""Exercise the validator, Ticketing outbox, RabbitMQ and Core in disposable Compose."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
import json
import os
from pathlib import Path
import re
from shutil import which
import subprocess
import sys
from time import monotonic, sleep
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import UUID, uuid4


ROOT = Path(__file__).resolve().parents[2]
SIMULATOR = ROOT / "DEV/tools/validator-simulator/validate_ticket.py"
VALIDATIONS = "/api/v1/ticketing/validations"
QUEUE = "core.occupancy.validation-accepted"
OUTBOX = "validation_event_outbox"
API_TIMEOUT = 15


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def wait_for(check, label, timeout=45):
    deadline = monotonic() + timeout
    while monotonic() < deadline:
        value = check()
        if value:
            return value
        sleep(0.5)
    raise RuntimeError(f"Timed out waiting for {label}")


class Compose:
    def __init__(self):
        project = f"mjb-tvl10-{uuid4().hex[:12]}"
        self.environment = {**os.environ, "TVL10_PROJECT": project}
        self.args = ["docker", "compose", "-p", project, "-f", "docker-compose.yml",
                     "-f", "tests/integration/tvl10.compose.yml"]
        self.project = project

    def run(self, *args, data=None, capture=True, timeout=60, check=True):
        return subprocess.run(
            [*self.args, *args], cwd=ROOT, env=self.environment, input=data, text=True,
            capture_output=capture, timeout=timeout, check=check,
        ).stdout

    def sql(self, database, statement):
        return self.run(
            "exec", "-T", "postgres", "sh", "-c",
            'exec psql -X -qAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$1"', "sh", database,
            data=statement,
        ).strip()

    def queues(self):
        output = self.run("exec", "-T", "rabbitmq", "rabbitmqctl", "--quiet",
                          "list_queues", "name", "messages_ready", "messages_unacknowledged")
        queues = {}
        for line in output.splitlines():
            fields = line.split()
            if len(fields) == 3 and fields[0] in {QUEUE, f"{QUEUE}.dlq"}:
                queues[fields[0]] = (int(fields[1]), int(fields[2]))
        return queues


class Gateway:
    def __init__(self, base):
        self.base = base

    def request(self, path, expected, body=None, token=None, key=None):
        headers = {"Accept": "application/json"}
        if token is not None:
            headers["Authorization"] = f"Bearer {token}"
        if key is not None:
            headers["Idempotency-Key"] = key
        data = None
        if body is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(body).encode()
        request = Request(self.base + path, data=data, headers=headers)
        try:
            response = urlopen(request, timeout=API_TIMEOUT)
        except HTTPError as error:
            response = error
        with response:
            require(response.status == expected,
                    f"{request.get_method()} {path}: expected HTTP {expected}, received {response.status}")
            return json.load(response)

    def register(self, email, password):
        self.request("/api/v1/auth/register", 201,
                     {"email": email, "password": password, "name": "TVL-10 fixture"})

    def login(self, email, password, role):
        session = self.request("/api/v1/auth/login", 200, {"email": email, "password": password})
        require(session["user"]["role"] == role, f"Expected fixture role {role}")
        return session["token"]

    def simulate(self, ticket, planned_trip, day, key, token, expected_exit, expected_message):
        result = subprocess.run(
            [sys.executable, str(SIMULATOR), "--base-url", self.base, "--ticket-id", str(ticket),
             "--planned-trip-id", str(planned_trip), "--service-date", day, "--idempotency-key", key],
            cwd=ROOT, env={**os.environ, "METRO_VALIDATOR_TOKEN": token},
            text=True, capture_output=True, timeout=20, check=False,
        )
        require(result.returncode == expected_exit and expected_message in result.stdout + result.stderr,
                f"Simulator expected {expected_message!r}, exited {result.returncode}: "
                f"{result.stdout.strip()} {result.stderr.strip()}")


def buy(gateway, passenger, type_id):
    purchase = gateway.request("/api/v1/ticketing/purchases", 201, {"ticketTypeId": type_id},
                               token=passenger, key=str(uuid4()))
    return UUID(purchase["ticketId"])


def persisted_validation(stack, ticket):
    row = stack.sql("ticketing_db", f"""
        SELECT id, occurrence_id FROM ticket_validations WHERE ticket_id = '{ticket}';
        """)
    require(len(row.splitlines()) == 1, "Expected exactly one ticket validation")
    return tuple(UUID(value) for value in row.split("|"))


def published_at(stack, validation):
    return stack.sql("ticketing_db",
                     f"SELECT published_at FROM {OUTBOX} WHERE id = '{validation}';")


def verify_consumers_idle(stack):
    def idle():
        queues = stack.queues()
        require(queues.get(f"{QUEUE}.dlq") in {None, (0, 0)}, "An occupancy message reached the dead-letter queue")
        return queues.get(QUEUE) == (0, 0) and f"{QUEUE}.dlq" in queues
    wait_for(idle, "the occupancy queue to drain without dead letters")


def run_scenarios(stack, gateway, load):
    suffix = uuid4().hex
    password = f"Validator!{uuid4().hex}"
    staff_email = f"validator-{suffix}@example.test"
    passenger_email = f"passenger-{suffix}@example.test"
    gateway.register(staff_email, password)
    gateway.register(passenger_email, password)
    stack.sql("core_db", f"UPDATE users SET role = 'staff' WHERE email = '{staff_email}';")
    staff = gateway.login(staff_email, password, "staff")
    passenger = gateway.login(passenger_email, password, "passenger")

    departure = datetime.fromisoformat(stack.sql("core_db", """
        SELECT date_trunc('minute', CURRENT_TIMESTAMP AT TIME ZONE 'Europe/Lisbon');
        """))
    arrival = departure + timedelta(minutes=45)
    day = departure.date().isoformat()
    line_id = UUID(stack.sql("core_db", "SELECT id FROM lines WHERE is_active ORDER BY id LIMIT 1;"))
    schedule_id = uuid4()
    trip = uuid4()
    stack.sql("core_db", f"""
        INSERT INTO schedules (id, line_id, name, day_of_week)
        VALUES ('{schedule_id}', '{line_id}', 'TVL10-{suffix}',
                UPPER(TO_CHAR(DATE '{day}', 'FMDay'))::day_of_week_enum);
        INSERT INTO planned_trips (id, schedule_id, trip_number, capacity, direction)
        VALUES ('{trip}', '{schedule_id}', 'TVL10-{suffix}', 1, 'OUTBOUND');
        WITH fixture_stops AS (
            SELECT stop_id, row_number() OVER (ORDER BY sequence_number) AS position
            FROM line_stops
            WHERE line_id = '{line_id}'
            ORDER BY sequence_number
            LIMIT 2
        )
        INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
        SELECT '{trip}', stop_id,
               CASE WHEN position = 1 THEN TIME '{departure.time()}' ELSE TIME '{arrival.time()}' END,
               position
        FROM fixture_stops;
        """)
    occupancy_path = f"/api/v1/lines/{line_id}/staff/trip-occupancy?serviceDate={day}"

    def trip_status():
        trips = gateway.request(occupancy_path, 200, token=staff)["trips"]
        return next(item for item in trips if item["plannedTripId"] == str(trip))

    def expect_occupancy(count):
        def observed():
            status = trip_status()
            return status if status.get("occupancy") == count else None
        status = wait_for(observed, f"occupancy to reach {count}")
        require(status.get("full") is True, "Trip at or above capacity must be full")

    require(trip_status().get("occupancy") in {None, 0}, "Fresh trip must start without accepted validations")
    catalogue = gateway.request("/api/v1/ticketing/ticket-types", 200)
    single = next(item["id"] for item in catalogue if item["code"] == "SINGLE_JOURNEY")
    first_ticket = buy(gateway, passenger, single)
    second_ticket = buy(gateway, passenger, single)
    first_key = str(uuid4())

    wrong_day = (departure.date() + timedelta(days=1)).isoformat()
    gateway.simulate(first_ticket, trip, wrong_day, first_key, staff, 1, "TRIP_NOT_SCHEDULED")
    require(stack.sql("core_db", f"""
        SELECT COUNT(*) FROM trip_occurrences WHERE planned_trip_id = '{trip}' AND service_date = '{wrong_day}';
        """) == "0", "Rejection must not create an off-schedule occurrence")
    next_week = (departure.date() + timedelta(days=7)).isoformat()
    last_week = (departure.date() - timedelta(days=7)).isoformat()
    gateway.simulate(first_ticket, trip, next_week, first_key, staff, 1, "TRIP_VALIDATION_TOO_EARLY")
    gateway.simulate(first_ticket, trip, last_week, first_key, staff, 1, "TRIP_VALIDATION_TOO_LATE")
    require(stack.sql("ticketing_db", f"""
        SELECT COUNT(*) FROM ticket_validations WHERE ticket_id = '{first_ticket}';
        """) == "0", "Rejection must not record a validation")
    require(stack.sql("ticketing_db", f"SELECT COUNT(*) FROM {OUTBOX};") == "0",
            "Rejection must not stage an event")
    print("PASS: off-schedule and out-of-window validations were refused without recording a validation or event.")

    gateway.simulate(first_ticket, trip, day, first_key, staff, 0, "Accepted (HTTP 201)")
    validation, occurrence = persisted_validation(stack, first_ticket)
    purchased = gateway.request("/api/v1/ticketing/tickets", 200, token=passenger)
    first_ticket_view = next(row for row in purchased if row["ticketId"] == str(first_ticket))
    require(first_ticket_view["remainingJourneys"] == 0 and first_ticket_view["state"] == "ESGOTADO",
            "My Tickets should show the accepted ticket as exhausted")
    first_publish = wait_for(lambda: published_at(stack, validation), "first outbox confirmation")
    expect_occupancy(1)
    print("PASS: simulator accepted the ticket, My Tickets shows it exhausted, occupancy 0 -> 1.")

    gateway.simulate(first_ticket, trip, day, first_key, staff, 0, f"Accepted replay (HTTP 200): validation {validation}")
    gateway.simulate(first_ticket, trip, day, str(uuid4()), staff, 1, "TICKET_ALREADY_USED_ON_OCCURRENCE")
    require(trip_status()["occupancy"] == 1, "Request retry and rejection must preserve occupancy")
    require(persisted_validation(stack, first_ticket) == (validation, occurrence), "Replay changed validation identity")
    print("PASS: a same-key replay and a new attempt on the same occurrence preserve occupancy.")

    # Republish the already staged event with the same UUID, as after a lost publisher confirmation.
    stack.sql("ticketing_db", f"""
        UPDATE {OUTBOX} SET published_at = NULL, next_attempt_at = CURRENT_TIMESTAMP
        WHERE id = '{validation}';
        """)
    wait_for(lambda: published_at(stack, validation) not in {"", first_publish}, "duplicate publish confirmation")
    verify_consumers_idle(stack)
    require(trip_status()["occupancy"] == 1, "A republished event must not increase occupancy")
    print("PASS: RabbitMQ delivered a second publication of the same event without double-counting.")

    stack.run("exec", "-T", "rabbitmq", "rabbitmqctl", "stop_app")
    try:
        gateway.simulate(second_ticket, trip, day, str(uuid4()), staff, 0, "Accepted (HTTP 201)")
        second_validation, same_occurrence = persisted_validation(stack, second_ticket)
        require(same_occurrence == occurrence, "Both tickets must use the same dated occurrence")
        require(not published_at(stack, second_validation), "The second event should stay pending during the outage")
        require(trip_status()["occupancy"] == 1, "The consumer cannot count a pending event during the outage")
    finally:
        stack.run("exec", "-T", "rabbitmq", "rabbitmqctl", "start_app")
    wait_for(lambda: published_at(stack, second_validation), "outbox confirmation after RabbitMQ restart")
    expect_occupancy(2)
    verify_consumers_idle(stack)
    print("PASS: full trip accepted a second ticket, RabbitMQ recovered, occupancy 1 -> 2 exactly once.")

    if load:
        load_tickets = [buy(gateway, passenger, single) for _ in range(40)]

        def submit(ticket):
            return gateway.request(VALIDATIONS, 201, {
                "ticketId": str(ticket), "plannedTripId": str(trip), "serviceDate": day,
            }, token=staff, key=str(uuid4()))

        start = monotonic()
        with ThreadPoolExecutor(max_workers=12) as executor:
            accepted = list(executor.map(submit, load_tickets))
        elapsed = monotonic() - start
        require(len({item["validationId"] for item in accepted}) == len(load_tickets),
                "Load sample must produce distinct accepted validation IDs")
        expect_occupancy(2 + len(load_tickets))
        print(f"LOAD: 40 accepted requests in {elapsed:.3f} s ({40 / elapsed:.2f} validations/s); "
              "local sample, repository target about 20/s.")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--measure-load", action="store_true", help="also measure a 40-request local sample")
    args = parser.parse_args(argv)
    if which("docker") is None:
        parser.error("Docker Desktop or another accessible Docker engine is required")
    marker = ROOT / "DEV/services/core/src/main/java/com/metroisjustabus/core/controller/TripOccurrenceController.java"
    if not marker.is_file():
        parser.error("run TVL-10 from a checkout that includes the Core occurrence endpoint from PR #13")
    stack = Compose()
    print(f"Disposable Compose project: {stack.project}", flush=True)
    try:
        stack.run("up", "-d", "--build", "--wait", "--wait-timeout", "240", capture=False, timeout=900)
        endpoint = stack.run("port", "nginx", "80").strip()
        require(re.fullmatch(r"127\.0\.0\.1:\d+", endpoint), "Expected a loopback-only gateway port")
        run_scenarios(stack, Gateway(f"http://{endpoint}"), args.measure_load)
        print("TVL-10 PASS")
        return 0
    except (KeyError, RuntimeError, StopIteration, ValueError, OSError, subprocess.SubprocessError) as error:
        print(f"TVL-10 FAIL: {error}", file=sys.stderr)
        if isinstance(error, subprocess.CalledProcessError) and error.stderr:
            print(error.stderr.strip(), file=sys.stderr)
        stack.run("logs", "--tail", "40", "core", "ticketing", capture=False, check=False)
        return 1
    finally:
        stack.run("down", "-v", capture=False, check=False)


if __name__ == "__main__":
    sys.exit(main())
