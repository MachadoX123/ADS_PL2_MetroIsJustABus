"""Send one simulated validator request to the Ticketing API."""

import argparse
from datetime import date
from getpass import getpass
from http.client import HTTPConnection, HTTPSConnection, HTTPException
import json
import os
import re
import sys
from urllib.parse import urlsplit
from uuid import UUID, uuid4


VALIDATIONS_PATH = "/api/v1/ticketing/validations"
TOKEN_ENV = "METRO_VALIDATOR_TOKEN"


def service_date(value):
    try:
        parsed = date.fromisoformat(value)
    except ValueError as error:
        raise argparse.ArgumentTypeError("use a valid service date in YYYY-MM-DD format") from error
    if value != parsed.isoformat():
        raise argparse.ArgumentTypeError("use a service date in YYYY-MM-DD format")
    return parsed


def gateway_url(value):
    try:
        url = urlsplit(value)
        port = url.port
    except ValueError as error:
        raise argparse.ArgumentTypeError("use a valid HTTP or HTTPS gateway URL") from error
    if (url.scheme not in {"http", "https"} or not url.hostname or port == 0
            or url.path not in {"", "/"} or url.username is not None or url.query or url.fragment):
        raise argparse.ArgumentTypeError("use an HTTP or HTTPS gateway URL without a path or credentials")
    return url


def idempotency_key(value):
    if not value.strip() or len(value) > 255 or any(not 32 <= ord(char) <= 126 for char in value):
        raise argparse.ArgumentTypeError("use a non-blank key of at most 255 printable ASCII characters")
    return value


def read_token(parser):
    token = os.environ.get(TOKEN_ENV, "").strip()
    if not token and sys.stdin.isatty():
        try:
            token = getpass("Staff bearer token: ").strip()
        except (EOFError, KeyboardInterrupt):
            parser.error("a staff bearer token is required")
    if not re.fullmatch(r"[A-Za-z0-9._~+/-]+=*", token):
        parser.error(f"provide a valid staff bearer token in {TOKEN_ENV} or at the prompt")
    return token


def post_validation(base, payload, token, key):
    connection_type = HTTPSConnection if base.scheme == "https" else HTTPConnection
    connection = connection_type(base.hostname, base.port, timeout=10)
    try:
        # http.client sends one request and does not follow redirects with the bearer token.
        connection.request("POST", VALIDATIONS_PATH, body=json.dumps(payload), headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
            "Accept": "application/json",
            "Idempotency-Key": key,
            "X-Correlation-ID": str(uuid4()),
        })
        response = connection.getresponse()
        raw = response.read(65_537)
        if len(raw) > 65_536:
            return response.status, {}
        try:
            body = json.loads(raw)
        except ValueError:
            body = {}
        return response.status, body if isinstance(body, dict) else {}
    finally:
        connection.close()


def show_result(status, body, ticket_id):
    if status in {200, 201} and body.get("outcome") == "ACCEPTED":
        try:
            validation_id = UUID(str(body.get("validationId")))
            occurrence_id = UUID(str(body.get("occurrenceId")))
        except ValueError:
            pass
        else:
            if body.get("ticketId") == ticket_id:
                verdict = "Accepted" if status == 201 else "Accepted replay"
                print(f"{verdict} (HTTP {status}): validation {validation_id}, occurrence {occurrence_id}")
                return 0

    details = body.get("error")
    if isinstance(details, dict) and isinstance(details.get("message"), str):
        code = details.get("code")
        code_label = f" {code}" if isinstance(code, str) else ""
        message = " ".join(details["message"].split())
        if 400 <= status < 500:
            print(f"Rejected (HTTP {status}{code_label}): {message}", file=sys.stderr)
            return 1
        if status >= 500:
            print(f"Could not confirm validation (HTTP {status}{code_label}): {message}", file=sys.stderr)
        else:
            print(f"Unexpected Ticketing response (HTTP {status}).", file=sys.stderr)
    else:
        print(f"Unexpected Ticketing response (HTTP {status}).", file=sys.stderr)
    print("Use the same inputs and idempotency key to retry this attempt.", file=sys.stderr)
    return 3


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ticket-id", required=True, type=UUID, help="issued ticket UUID")
    parser.add_argument("--planned-trip-id", required=True, type=UUID, help="planned trip UUID")
    parser.add_argument("--service-date", required=True, type=service_date,
                        help="planned departure date in YYYY-MM-DD, including trips that cross midnight")
    parser.add_argument("--base-url", type=gateway_url, default="http://localhost",
                        help="gateway URL (default: http://localhost)")
    parser.add_argument("--idempotency-key", type=idempotency_key,
                        help="reuse the original key and inputs when retrying")
    args = parser.parse_args(argv)
    token = read_token(parser)
    key = args.idempotency_key or str(uuid4())
    payload = {
        "ticketId": str(args.ticket_id),
        "plannedTripId": str(args.planned_trip_id),
        "serviceDate": args.service_date.isoformat(),
    }
    print(f"Idempotency key: {key}", flush=True)

    try:
        status, body = post_validation(args.base_url, payload, token, key)
    except (OSError, HTTPException):
        print("The validation outcome is unknown. Use the same inputs and idempotency key to retry.",
              file=sys.stderr)
        return 3
    return show_result(status, body, payload["ticketId"])


if __name__ == "__main__":
    sys.exit(main())
