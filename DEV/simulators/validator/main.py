# Validator Simulator — load generator for validation endpoint (RF-032 / RNF-001)
import os
import asyncio
import httpx

TICKETING_URL = os.getenv("TICKETING_URL", "http://ticketing:8080")
RPS = int(os.getenv("REQUESTS_PER_SECOND", "20"))

async def send_validation(client: httpx.AsyncClient, i: int):
    try:
        resp = await client.post(
            f"{TICKETING_URL}/api/v1/ticketing/validations",
            json={"ticketId": f"sim-ticket-{i % 100}", "tripId": f"sim-trip-{i % 50}"},
            headers={"Idempotency-Key": f"sim-{i}"},
            timeout=5.0,
        )
    except Exception:
        pass  # Expected — simulator ignores errors

async def main():
    interval = 1.0 / RPS
    async with httpx.AsyncClient() as client:
        i = 0
        while True:
            await send_validation(client, i)
            i += 1
            await asyncio.sleep(interval)

if __name__ == "__main__":
    asyncio.run(main())
