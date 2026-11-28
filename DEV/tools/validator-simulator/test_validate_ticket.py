"""Run the validator CLI against a controlled HTTP endpoint."""

from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
from pathlib import Path
import subprocess
import sys
from threading import Thread
import unittest
from uuid import UUID


PATH = "/api/v1/ticketing/validations"
SCRIPT = Path(__file__).with_name("validate_ticket.py")
TOKEN = "staff-test-token"
TICKET = "d9ec1b77-eb91-409e-9147-505a4a036c1f"
TRIP = "dd6795e0-923a-426d-a441-900ca4ae8db2"
VALIDATION = "8a187ffd-ee46-4f1e-a783-02b93246fc6e"
OCCURRENCE = "043b65fb-d913-4172-9829-df8a7163e533"
SERVICE_DATE = "2026-11-28"
ACCEPTED = {"outcome": "ACCEPTED", "ticketId": TICKET, "validationId": VALIDATION,
            "occurrenceId": OCCURRENCE, "validatedAt": "2026-11-29T00:10:00Z"}


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        payload = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        self.server.requests.append((self.path, dict(self.headers.items()), payload))
        reply = self.server.replies.pop(0)
        if reply is None:
            self.close_connection = True
            return
        status, body = reply
        response = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(response)))
        if status == 302:
            self.send_header("Location", "/redirect-target")
        self.end_headers()
        self.wfile.write(response)

    def log_message(self, *args):
        pass


class ValidatorSimulatorTest(unittest.TestCase):
    def setUp(self):
        self.server = HTTPServer(("127.0.0.1", 0), Handler)
        self.server.requests = []
        self.server.replies = []
        self.thread = Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.thread.join)
        self.addCleanup(self.server.shutdown)

    def run_cli(self, *options, service_date=SERVICE_DATE):
        return subprocess.run([
            sys.executable, str(SCRIPT), "--ticket-id", TICKET, "--planned-trip-id", TRIP,
            "--service-date", service_date, "--base-url", f"http://127.0.0.1:{self.server.server_port}",
            *options,
        ], env={**os.environ, "METRO_VALIDATOR_TOKEN": TOKEN},
            stdin=subprocess.DEVNULL, capture_output=True, text=True, timeout=15)

    def test_cli_acceptedTicket_sendsContractAndDisplaysVerdict(self):
        self.server.replies.append((201, ACCEPTED))

        run = self.run_cli()

        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertIn(f"Accepted (HTTP 201): validation {VALIDATION}", run.stdout)
        self.assertNotIn(TOKEN, run.stdout + run.stderr)
        path, headers, payload = self.server.requests[0]
        self.assertEqual(PATH, path)
        self.assertEqual(f"Bearer {TOKEN}", headers["Authorization"])
        self.assertEqual({"ticketId": TICKET, "plannedTripId": TRIP, "serviceDate": SERVICE_DATE}, payload)
        self.assertIn(headers["Idempotency-Key"], run.stdout)
        self.assertEqual(headers["Idempotency-Key"], str(UUID(headers["Idempotency-Key"])))
        self.assertEqual(headers["X-Correlation-ID"], str(UUID(headers["X-Correlation-ID"])))

    def test_cli_rejectedTicket_displaysApiReason(self):
        self.server.replies.append((422, {"error": {"code": "TICKET_EXPIRED", "message": "Ticket has expired"}}))

        run = self.run_cli()

        self.assertEqual(run.returncode, 1)
        self.assertIn("Rejected (HTTP 422 TICKET_EXPIRED): Ticket has expired", run.stderr)

    def test_cli_lostResponse_reusesOriginalKeyWhenRetried(self):
        self.server.replies.extend([None, (200, ACCEPTED)])

        interrupted = self.run_cli()
        key = interrupted.stdout.splitlines()[0].removeprefix("Idempotency key: ")
        retry = self.run_cli("--idempotency-key", key)

        self.assertEqual(interrupted.returncode, 3)
        self.assertIn("outcome is unknown", interrupted.stderr)
        self.assertEqual(retry.returncode, 0, retry.stderr)
        self.assertIn(f"Accepted replay (HTTP 200): validation {VALIDATION}", retry.stdout)
        self.assertEqual([key, key], [headers["Idempotency-Key"] for _, headers, _ in self.server.requests])
        self.assertEqual(self.server.requests[0][2], self.server.requests[1][2])

    def test_cli_coreUnavailable_preservesKeyForRetry(self):
        self.server.replies.append((503, {"error": {"code": "CORE_OCCURRENCE_UNAVAILABLE",
                                                    "message": "Core could not resolve the trip occurrence"}}))

        run = self.run_cli("--idempotency-key", "service-outage")

        self.assertEqual(run.returncode, 3)
        self.assertIn("Idempotency key: service-outage", run.stdout)
        self.assertIn("CORE_OCCURRENCE_UNAVAILABLE", run.stderr)

    def test_cli_redirect_doesNotFollowWithBearerToken(self):
        self.server.replies.append((302, {}))

        run = self.run_cli()

        self.assertEqual(run.returncode, 3)
        self.assertEqual(1, len(self.server.requests))

    def test_cli_invalidServiceDate_doesNotSendRequest(self):
        run = self.run_cli(service_date="2026-02-30")

        self.assertEqual(run.returncode, 2)
        self.assertEqual([], self.server.requests)


if __name__ == "__main__":
    unittest.main()
