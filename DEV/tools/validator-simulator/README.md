# Validator simulator

The simulator calls `POST /api/v1/ticketing/validations` with an issued ticket UUID, planned trip UUID and departure service date. It uses the standard Python 3 library. Run the commands below from the repository root.

## Run against the application

The local gateway defaults to `http://localhost`. For a real acceptance, run a stack with the Ticketing validation API and the Core trip occurrence resolver from TASK-TVL-04. The validator uses an existing staff account. Its bearer token can be supplied at the hidden prompt or through the `METRO_VALIDATOR_TOKEN` environment variable.

Use the issued ticket ID from **My Tickets** and the planned trip ID from the Core schedule detail API. Use the local date of the planned departure, including when the validator is used after midnight.

```powershell
$gateway = "http://localhost"
$staff = Get-Credential -Message "MetroIsJustABus staff login"
$login = Invoke-RestMethod -Method Post -Uri "$gateway/api/v1/auth/login" -ContentType "application/json" -Body (@{
    email = $staff.UserName
    password = $staff.GetNetworkCredential().Password
} | ConvertTo-Json)
$env:METRO_VALIDATOR_TOKEN = $login.token

$ticketId = Read-Host "Issued ticket UUID"
$plannedTripId = Read-Host "Planned trip UUID"
$serviceDate = Read-Host "Departure date (YYYY-MM-DD)"
$attemptKey = [guid]::NewGuid().ToString()

py -3 DEV/tools/validator-simulator/validate_ticket.py --base-url $gateway --ticket-id $ticketId --planned-trip-id $plannedTripId --service-date $serviceDate --idempotency-key $attemptKey
```

An eligible ticket prints `Accepted (HTTP 201)` with the validation and occurrence IDs. Submitting the same inputs with the same key returns `Accepted replay (HTTP 200)` and the original IDs. For a fresh attempt on the same ticket and occurrence, generate a different key. Ticketing returns a rejection with the reason, such as `TICKET_ALREADY_USED_ON_OCCURRENCE`.

The CLI prints the key before sending the request. If the response is lost or the service is unavailable, rerun the same command with the same inputs and key. When no key is supplied, copy the generated key from the first run and pass it using `--idempotency-key`.

Exit codes are `0` for acceptance or accepted replay, `1` for a rejected request, `2` for invalid CLI input and `3` for a transport or service error or an unexpected response.

## Run the simulator tests

```powershell
py -3 -m unittest discover -s DEV/tools/validator-simulator -v
```

The tests start a local HTTP fixture and launch the CLI as a separate process. They cover the outbound contract, accepted and rejected results, preserving the key after a lost response, service unavailability, redirects and invalid dates.
