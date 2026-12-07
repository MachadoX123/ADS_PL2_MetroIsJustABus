# Technical Design: Ticket Purchase and Issuance

## Context

This specification records the implementation already merged in PR #9 and the My Tickets read contract visible in `main` at `ff60663`. See [the proposal](proposal.md) for scope and traceability. The separate boarding validation flow owns state transitions and validity rules after issuance.

## Goals / Non-Goals

- Describe the ownership boundaries, HTTP contracts and consistency guarantees used by the merged implementation.
- Capture the operational limit of the simulated gateway around process restarts. The proposal's out-of-scope items remain outside this design.

## Decisions

- **Authoritative identity.** Ticketing verifies the bearer JWT locally and checks the current identity and role with Core. The verified UUID supplies the owner for the purchase and ticket query. This honors revoked sessions and current roles. Checkout and My Tickets require the passenger role. The catalogue GET is public.
- **Durable purchase claim.** `PurchaseOperationService` claims one operation for each passenger and idempotency key. A request fingerprint detects a different selected type. The persisted price, currency and stable payment operation ID survive a client retry, including when catalogue prices change. A replay reads the existing outcome without invoking authorization again.
- **Local issuance transaction and compensation.** The gateway call runs outside the database transaction. After approval, `PurchaseIssuanceService` locks the purchase and commits the ticket insert and purchase completion together. `PurchaseRecoveryService` handles pending outcomes and technical reversal using the original payment operation. Confirmed reversal marks the purchase compensated. An uncertain outcome stays pending.
- **Independent checkout.** The React pages `/tickets/catalogue`, `/tickets/checkout/:ticketTypeId` and `/tickets` call Ticketing through Nginx. Pending or network-failed checkout attempts keep their purchase key. The purchase flow has no Notifications or RabbitMQ dependency.

## Data Model

Ticketing owns its PostgreSQL database. The Java service uses packages by feature, constructor injection and records for HTTP DTOs. The tables use plural snake_case names, UUID IDs and creation/update timestamps.

| Table | Data and constraints |
|---|---|
| `ticket_types` | Unique code, name, price and currency, availability, journey limit and validity policy. |
| `purchases` | Passenger UUID, type FK, request fingerprint, unique passenger/key pair, unique payment operation ID, fare snapshots, status and recovery metadata. |
| `tickets` | Unique purchase FK, type FK, passenger UUID, state, remaining journeys and optional validation timestamps. Core identity is referenced by UUID. |

`V1__create_ticketing_purchase_tables.sql` defines the purchase tables. `V2__add_purchase_recovery_tracking.sql` adds recovery attempts and leases. `V3__seed_ticket_catalogue.sql` inserts the four illustrative demo types when their codes are missing and preserves an existing entry with the same code. Flyway manages these migrations.

The `Ticket` starts in `COMPRADO`. Its My Tickets projection exposes the effective state and expiry computed using the current clock. An expired deadline can project `EXPIRADO` for purchased or active tickets while preserving the database row and existing terminal states.

## API Contracts

| Route | Request | Result |
|---|---|---|
| `GET /api/v1/ticketing/ticket-types` | Public | `200` with available types and configured fares. Returns an empty array if none is available. |
| `POST /api/v1/ticketing/purchases` | Passenger JWT, `Idempotency-Key` and `ticketTypeId` in JSON | `201` for new completed issuance, `200` for completed replay, `202` for pending with no ticket ID. |
| `GET /api/v1/ticketing/tickets` | Passenger JWT | `200` with owned tickets in reverse creation order. |

Purchase results expose purchase ID, purchase status, ticket ID and state when present, and the saved amount and currency. My Tickets exposes ticket ID, type ID and name, effective state, remaining journeys, first-validation time and effective expiry. The ticket list excludes owner identifiers and payment data.

Errors use `{"error":{"code":"...","message":"..."}}`. Purchase responses use `400` for invalid input, `401` for invalid or missing authentication, `403` for a forbidden role, `404` for a missing or unavailable type, `409` for incompatible key reuse, and `422` for confirmed rejection or compensation. Core identity unavailability returns `503` on protected routes. Unexpected failures use the standard `500` envelope.

## Purchase Sequence

```mermaid
sequenceDiagram
    participant UI as Passenger UI
    participant T as Ticketing
    participant C as Core
    participant DB as PostgreSQL
    participant P as Simulator
    UI->>T: POST purchase via Nginx with JWT and key
    T->>C: Verify current identity and role
    C-->>T: Verified passenger
    T->>DB: Claim purchase and store fare snapshot
    alt New operation
        T->>P: Authorize using the saved operation ID
        alt Confirmed approval
            T->>DB: Record approval and attempt atomic issuance
            alt Issuance committed
                T-->>UI: 201 with ticket
            else Issuance failed
                T->>P: Attempt reversal of original payment
                T->>DB: Record confirmed reversal or pending compensation
                T-->>UI: Failure response, no completed sale
            end
        else Confirmed rejection
            T->>DB: Record rejection
            T-->>UI: 422 payment rejected
        else Unknown outcome
            T->>DB: Record outcome as unknown
            T-->>UI: 202 pending
        end
    else Replay of the same request
        T->>DB: Read the existing outcome
        T-->>UI: 200 completed, 202 pending or terminal error
    end
```

## Risks / Trade-offs

- **Simulator restart.** Payment-operation status is held in process memory. A restart can leave an uncertain payment without a definitive simulator result. Reconciliation preserves the original operation and avoids a second authorization. Background reconciliation defaults to disabled. The historical tests establish recovery while the simulator has the outcome and persistence for completed tickets, as recorded in [the validation log](../../../.ai/sdd/specs/ticket-purchase/validation.md).
- **Catalogue configuration.** The seeded fares are illustrative. The deployed catalogue is authoritative for displayed prices, and a purchase preserves its initial fare snapshot.
