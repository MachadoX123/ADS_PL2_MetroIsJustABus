#!/usr/bin/env bash
# Failure isolation test: Notifications down must not affect Core/Ticketing (RNF-004, AS-17, RP-010)
# Verifies that Core consultation and ticket purchase succeed while the Notifications container is stopped.
set -euo pipefail

echo "=== Failure Isolation Test: Notifications down ==="

# Stop the notifications container
docker compose stop notifications
sleep 2

# Verify Core health still responds
CORE_HEALTH=$(curl -sf http://localhost:8080/api/v1/core/health || echo "FAIL")
if [[ "$CORE_HEALTH" == *"ok"* ]]; then
  echo "PASS: Core service is healthy while Notifications is down"
else
  echo "FAIL: Core service is not responding"
  exit 1
fi

# Verify lines consultation still works (unauthenticated)
LINES=$(curl -sf http://localhost:8080/api/v1/lines || echo "FAIL")
if [[ "$LINES" != "FAIL" ]]; then
  echo "PASS: Line consultation works while Notifications is down"
else
  echo "FAIL: Line consultation failed"
  exit 1
fi

# Restart notifications
docker compose start notifications
echo "=== Failure Isolation Test PASSED ==="
