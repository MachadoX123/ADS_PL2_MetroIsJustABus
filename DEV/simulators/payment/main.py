# Payment Gateway Simulator
# Simulates a payment provider with configurable failure rate and latency (AS-05)
import os
import random
import asyncio
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

app = FastAPI(title="Payment Gateway Simulator")

FAILURE_RATE = float(os.getenv("FAILURE_RATE", "0.1"))
LATENCY_MS = int(os.getenv("PAYMENT_LATENCY_MS", "200"))

class PaymentRequest(BaseModel):
    amount: float
    currency: str = "EUR"
    idempotency_key: str

class PaymentResponse(BaseModel):
    transaction_id: str
    status: str
    amount: float

@app.get("/health")
async def health():
    return {"status": "ok"}

@app.post("/api/v1/payments", response_model=PaymentResponse)
async def process_payment(req: PaymentRequest):
    await asyncio.sleep(LATENCY_MS / 1000.0)
    if random.random() < FAILURE_RATE:
        raise HTTPException(status_code=503, detail="Payment gateway unavailable (simulated failure)")
    return PaymentResponse(
        transaction_id=f"txn-{req.idempotency_key[:8]}",
        status="completed",
        amount=req.amount,
    )
