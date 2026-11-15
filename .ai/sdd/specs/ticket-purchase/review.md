# Specification Validation & Review: Ticket Purchase & Issuance

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/review.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 5: Specification Validation and AI Review  
**Status:** AI-Assisted Critical Review Completed — **Draft for Human/Team Approval**  
**Reviewed artifacts:** [`requirements.md`](requirements.md), [`design.md`](design.md), [`tasks.md`](tasks.md)  
**Authoritative context:** Course Project Statement v1.0 (2026-09-29), `REQ/REQUISITOS.md`, `.ai/steering/{product,tech-stack,conventions,principles}.md`, PL6 and PL7 instructions.

> **Evidence boundary:** This review compares documentation and identifies *actual* gaps in the reviewed drafts. It is **not** evidence of code execution, tested integration, or team approval. Findings labeled **Accept** mean that an AI-assisted *draft correction* was made or recommended; they do not represent a vote or decision already made by the five students. Any remaining team decision is explicitly marked **Defer**.

---

## 1. Review Findings & Decisions

The review evaluated requirement provenance, testability, coverage of normal/failure cases, architectural constraints, consistency between specification/design/tasks, and dependencies that must be settled before PL7 implementation.

| Finding | Identified by (AI/Human) | Decision (accept/reject/defer) | Justification |
|---|---|---|---|
| **Finding 1 — Missing observable failure-isolation scenario.** `REQ-TKP-12` requires a valid purchase not to depend on Notifications, following `RNF-004` / `AS-17`, but the original eight Gherkin scenarios did not test a Notifications outage explicitly. `TASK-TKP-12` mentioned this test without a matching acceptance scenario. | **AI** (document comparison) | **Accept — draft corrected; team review pending** | Added **Scenario 9** to `requirements.md`: complete an approved purchase while Notifications is unavailable. Added coverage to `design.md` §6.4 and `tasks.md` `TASK-TKP-12`/`15`. This tests an existing team requirement rather than introducing a new business rule. |
| **Finding 2 — Ambiguous payment timeout lacked its own acceptance scenario.** `REQ-TKP-03`, `REQ-TKP-05` and `REQ-TKP-12` distinguish a definitive rejection from an **unknown** result, yet Scenario 3 only covered rejection and Scenario 4 focused on a lost *client* response. An unknown *payment gateway* result was not independently tested. | **AI** (scenario vs. requirement comparison) | **Accept — draft corrected; team review pending** | Added **Scenario 10** requiring no false success, no usable ticket based only on a timeout, durable recovery information and no duplicate issuance on same-key retry. Updated `design.md` §6.4 and `tasks.md` `TASK-TKP-12`/`15`. No exact HTTP status, simulator API, or final payment outcome was invented. |
| **Finding 3 — Durability on restart was not directly testable.** `REQ-TKP-11` / `RNF-015` explicitly require persistence across application restarts, but no original acceptance scenario exercised a restart. `TASK-TKP-03` checked migration persistence, which is not the same as proving an **issued ticket** survives restart. | **AI** (traceability comparison) | **Accept — draft corrected; team review pending** | Added **Scenario 11**: restart the Ticketing application while retaining PostgreSQL persistent data, retrieve the same issued ticket, and verify no additional payment or issuance. Mapped to `design.md` §6.4 and `TASK-TKP-15`. This is an integration/system check, not a unit-test claim. |
| **Finding 4 — Scenario 1 dependency missing from the task graph.** Scenario 1 includes retrieving the newly issued ticket through `GET .../tickets`. `TASK-TKP-13` correctly lists `TASK-TKP-10` as a prerequisite for complete retrieval, but the Mermaid graph originally did not display `T10 --> T13`. | **AI** (graph vs. task text comparison) | **Accept — draft corrected; team review pending** | Added the missing **`T10 --> T13`** dependency to `tasks.md` §1. `TASK-TKP-01` may define the end-to-end test first, but **Scenario 1 cannot be declared fully passing** until purchase issuance *and* ticket-list retrieval work. No implementation or test result is claimed. |
| **Finding 5 — Purchase cardinality, initial state and response behavior are still proposals.** `DEC-TKP-01` (one ticket per request), `DEC-TKP-02` (initial `COMPRADO`), `DEC-TKP-03` (routes/DTOs) and `DEC-TKP-04` (replay/status/key scope) are *not* dictated at that specificity by the official statement. Some affect DB uniqueness, exact API responses and PL7 assertions. | **AI** (provenance/assumption review, following user's earlier question about unnecessary open questions) | **Defer — explicit team decision required for affected tasks** | Keep these items identified as **team proposals**, not facts or accepted stakeholder requirements. **G1** blocks finalizing one-ticket-per-request schema, initial-state expectations and the complete Scenario 1 contract; **G4** blocks exact same-key/different-payload error semantics and retention. Continue unblocked draft and test-planning work meanwhile. |
| **Finding 6 — External simulator and cross-service JWT verification remain unverified integration boundaries.** `design.md` describes a payment adapter and Ticketing verification of Core-issued JWTs, but the examined ZIP did not establish a working payment simulator contract or a completed verifier in Ticketing. An external-boundary test double cannot, by itself, prove the deployed scenario. | **AI** (design/task vs. observed repository baseline) | **Defer — integration evidence and team approval required** | Keep **G2** (simulator approve/reject/timeout/reconcile/compensate) and **G3** (validated JWT signature, algorithm, expiry, `sub` and `role`) as implementation gates. `TASK-TKP-08` may define an interface and use labeled test doubles, but its real adapter is **Blocked** until the simulator is confirmed. PL7 must not label unrun or mocked-only system behavior as fully integrated. |
| **Finding 7 — Ticket state labels differ between team sources.** `RF-025`/`AS-08` specify `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`; `.ai/steering/tech-stack.md` uses their English equivalents. Both sets describe five states, not two distinct models. | **AI** (updated-repository source comparison) | **Defer canonical encoding to team; document discrepancy now** | Preserved `RF-025` terms in `requirements.md`/`design.md` and added an explicit DB/API mapping decision to `TASK-TKP-03/04`. No new ticket state or migration was introduced. |
| **Finding 8 — JWT integration was presented as more unknown than it is.** Core `JwtTokenProvider.java` already issues `sub` UUID and `role`, and Compose shares `JWT_SECRET`. But its `signWith(signingKey)` does not explicitly choose HS256, and Ticketing does not currently verify tokens. | **AI** (Core Java/Compose source comparison) | **Accept factual clarification; Ticketing implementation still pending** | Updated source-grounded G3 in `requirements.md`, `design.md` and `tasks.md`: claim shape and secret wiring are known; signed-token compatibility, allowed algorithm, expiry and role checks still need implementation/testing. No authorization success was claimed. |
| **Finding 9 — A pre-existing remote payment service was being implied.** The updated repository contains no payment simulator or HTTP contract, while the official requirement only demands simulated payments with configurable failures. | **AI** (Ticketing source and project statement comparison) | **Accept removal of artificial external-service dependency; team choice pending** | Clarified that an in-process `PaymentGateway` Java adapter or a separate simulator can satisfy the boundary if correctly tested; the team must select the implementation. `TASK-TKP-08` may start with port/tests, but integrated behavior cannot be marked complete without a real configured simulator. |
| **Finding 10 — Design text and runtime configuration diverged.** `design.md` still said Scenarios 1–8, despite eleven scenarios, and its flow labeled the SPA–Nginx path HTTPS although the current Nginx configuration only has `listen 80`. `conventions.md` uses a generic route shape while Nginx uses a service prefix. | **AI** (document/Nginx comparison) | **Accept targeted editorial correction; shared convention clarification deferred** | Corrected the scenario range to 1–11; labeled HTTP as the current dev transport and HTTPS as a production goal; retained the implemented `/api/v1/ticketing/` prefix and flagged the shared convention for team clarification. No TLS deployment was claimed. |

**Review outcome:** The three omitted acceptance cases and the task-graph discrepancy have been corrected in the **draft documents**. An additional cross-repository check corrected the design scenario count and clarified JWT, simulator, HTTP and state-encoding facts. The updated baseline contains **12 atomic feature requirements**, **11 Gherkin acceptance scenarios** and **16 implementation/validation tasks**. This is a documentation consistency result, **not** a claim that the team approved the outstanding decisions or that any tests passed.

**No unsupported expansion:** This review did **not** add actual payment providers, ticket refunds/transfers, arbitrary fares, new cross-database foreign keys, real-time GPS, a new staff-management feature, or unrequested `purchase.*` events. Staff catalogue editing, ticket validation and occupancy remain outside this bounded feature. The distinction between technical Saga compensation and a passenger refund feature is preserved.

---

## 2. Feature-Level Traceability Matrix

Each requirement below has a project statement/team-source reference, a concrete design element, an implementation/verification task and an observable criterion. **Scenario numbers refer to `requirements.md` §6, not to tests already executed.** Proposed design contracts remain subject to the approval gates in Section 1.

| Project source or documented assumption | Requirement ID | Design element | Task ID | Acceptance criterion |
|---|---|---|---|---|
| Course Project Statement p. 7 (*ticket types*); `RF-018`, `RF-019`, `AS-06` | **REQ-TKP-01** | `design.md` §2.1 (`ticket_types`), §3 (`GET .../ticket-types`), §5 (catalogue boundary) | `TASK-TKP-03`, `04`, `06`, `07`, `14`, `15` | **Scenario 8:** configured catalogue exposes all four team-defined types, prices and relevant conditions without changing staff-managed prices. |
| Course Project Statement p. 7 (*account-bound purchases*); `RF-016`, `RF-017`, `RF-020`, `RNF-009`; `principles.md` (server authorization) | **REQ-TKP-02** | `design.md` §§1, 3 and 6.1 (verified Core JWT, passenger-only authorization) | `TASK-TKP-05`, `06`, `11`, `14`, `15` | **Scenario 2 + testability challenge:** missing/invalid credentials produce `401`, valid non-passenger role produces `403`; no payment request or ticket is created. |
| Course Project Statement pp. 7–9 (*acquisition and failure handling*); `RF-021`, `AS-05` | **REQ-TKP-03** | `design.md` §1 (`PaymentGateway` boundary), §3 (outcomes), §6.2 | `TASK-TKP-08`, `10`, `12`, `15` | **Scenarios 1, 3, 10:** simulated approval permits issuance; definite rejection prevents it; timeout is never treated as confirmed success. |
| Course Project Statement p. 7 (*acquire tickets*); `RF-020`, `RF-022`, `RNF-015`, proposed `DEC-TKP-01` | **REQ-TKP-04** | `design.md` §2.1 (`purchases` + `tickets`), §4 (purchase sequence), §6.3 (local transaction) | `TASK-TKP-01`, `03`, `04`, `09`, `10`, `11`, `13`, `15` | **Scenario 1 (conditional on `DEC-TKP-01`):** after approved simulated payment, one committed purchase and one ticket exist for that operation, with owner/type recorded and retrievable. |
| Course Project Statement p. 8 (*no duplicate issuance*); `RF-022`, `RNF-007`, `AS-18` | **REQ-TKP-05** | `design.md` §§2.1, 3, 6.2 (unique passenger+key, stable operation, retry/claim) | `TASK-TKP-03`, `04`, `06`, `09`, `12`, `15` | **Scenarios 4, 10:** same operation/key retried after lost/uncertain response does not cause a second purchase outcome, payment effect or issued ticket. |
| `RF-021`, `RF-023`, `AS-05`; `conventions.md` (error envelope) | **REQ-TKP-06** | `design.md` §3 (non-success API contract), §6.2 (definite rejection) | `TASK-TKP-06`, `08`, `12`, `15` | **Scenario 3:** a definitively rejected simulated payment produces no usable ticket, no successful purchase response and a documented error envelope. |
| Course Project Statement pp. 8–9 (*cross-component consistency*); `RF-023`, `RNF-008`, `AS-18` | **REQ-TKP-07** | `design.md` §4 (post-payment failure), §5 (Saga), §6.2 (recovery/compensation) | `TASK-TKP-08`, `09`, `10`, `12`, `15` | **Scenario 5:** issuance failure after payment approval triggers documented compensation/recovery; no permanently uncompensated paid-without-ticket outcome remains after recovery. **G2 required** to verify final outcome. |
| Course Project Statement p. 7 (*consult tickets tied to account*); `RF-024`, `RNF-010`, `AS-19` | **REQ-TKP-08** | `design.md` §2.1 (owner UUID), §3 (`GET .../tickets`), §6.1 (scoped queries) | `TASK-TKP-04`, `05`, `06`, `13`, `14`, `15` | **Scenario 6:** passenger A can see A's tickets and not B's, including when manipulating client-supplied identifiers. |
| `RF-025`, `AS-08`; proposed `DEC-TKP-02` | **REQ-TKP-09** | `design.md` §§2.1–2.2 (`TicketState`, ticket row), §3 (issuance response), §6.3 | `TASK-TKP-03`, `04`, `10`, `13`, `15` | **Scenarios 1, 7:** issuance uses only an approved ticket state, does not validate or consume a journey, and does not activate a time-based pass at purchase. |
| Course Project Statement p. 7 (*ticket validity*); `RF-026`, `AS-07` | **REQ-TKP-10** | `design.md` §2.1 (validity/first validation fields), §6.3 (temporal rules) | `TASK-TKP-03`, `04`, `10`, `13`, `15` | **Scenario 7:** buying a daily pass leaves `first_validated_at` unset; 24-hour validity does not start on purchase. Other expiry details remain owned by validation/catalogue policy. |
| Course Project Statement pp. 8–10 (*stateful/persistent system*); `RNF-014`, `RNF-015`, `AS-01`; `tech-stack.md` (database per service) | **REQ-TKP-11** | `design.md` §§1, 2.1, 6.3 (`ticketing_db`, Flyway, transactions, no Core cross-DB FK) | `TASK-TKP-02`, `03`, `04`, `10`, `13`, `15`, `16` | **Scenarios 1, 11:** records exist durably in Ticketing's DB and the same issued ticket remains retrievable after restarting Ticketing with the PostgreSQL persistent volume retained. |
| Course Project Statement p. 8 (*failure isolation*); `RNF-004`, `RNF-006`, `AS-17` | **REQ-TKP-12** | `design.md` §§1, 3, 6.2 (Notifications-independent path, explicit required-dependency timeouts) | `TASK-TKP-05`, `08`, `12`, `15`, `16` | **Scenarios 9, 10:** Notifications downtime does not block an otherwise valid purchase; unknown payment outcomes are not silently turned into success. |

**Traceability limitations:** The matrix is a *plan for verification*. `REQ-TKP-03/07` cannot be claimed fully verified until a real simulator contract/capabilities are confirmed and tested; `REQ-TKP-02` needs Ticketing-side JWT verification; Scenario 11 needs a container-level persistence test. Planned test names remain unspecified until actual PL7 tests are reviewed, per `conventions.md` (no `Method_Scenario_ExpectedResult` names invented in PL6).

---

## 3. Testability Challenge

**Selected Requirement:** `REQ-TKP-02` — Only an authenticated passenger may initiate a purchase. Ticketing must validate identity/role **on the server** and derive the authenticated owner from trusted context.

**Sources:** `RF-016`, `RF-017`, `RF-020`, `RNF-009`, `AS-19`; `.ai/steering/conventions.md` (`401` unauthenticated / invalid credentials; `403` insufficient permission) and `.ai/steering/principles.md` (server-side authorization). The examples use **the proposed** `POST /api/v1/ticketing/purchases` route, subject to `DEC-TKP-03` approval. They do not establish an exact success response, price or simulator endpoint.

The following **three distinct acceptance test scenarios** can be derived from the already stated requirement **without inventing new business rules**:

### Challenge Scenario A: Missing Authentication Header

```gherkin
Scenario: Anonymous request cannot initiate a ticket purchase
  Given a purchasable ticket type exists
  And the client supplies no Authorization header
  When the client requests POST "/api/v1/ticketing/purchases"
    with that ticket type and a new Idempotency-Key
  Then the HTTP response status is 401
  And no simulated payment request is initiated
  And no purchase or issued ticket is persisted
```

### Challenge Scenario B: Expired Core-Issued Token

```gherkin
Scenario: Expired passenger JWT cannot initiate a ticket purchase
  Given a purchasable ticket type exists
  And a Core-compatible passenger JWT has a valid signature but is expired
  When the client requests POST "/api/v1/ticketing/purchases"
    with that bearer token, ticket type and a new Idempotency-Key
  Then the HTTP response status is 401
  And no simulated payment request is initiated
  And no purchase or issued ticket is persisted
```

### Challenge Scenario C: Valid Non-Passenger Role

```gherkin
Scenario: Staff role cannot use the passenger-only purchase operation
  Given a purchasable ticket type exists
  And the client has a properly signed, unexpired Core-compatible JWT with role "staff"
  When the client requests POST "/api/v1/ticketing/purchases"
    with that bearer token, ticket type and a new Idempotency-Key
  Then the HTTP response status is 403
  And no simulated payment request is initiated
  And no purchase or issued ticket is persisted
```

**Testability result:** Preconditions, headers, observable HTTP statuses and negative side effects are defined using established authentication/authorization rules. In PL7, run MockMvc tests against actual Ticketing security/controller behavior; use a *spy/mock only at the payment boundary* to verify zero calls, plus a real persistence check where feasible. An unverified/decode-only JWT or a test that merely returns a constant `401/403` does **not** prove these scenarios. The claims (`sub` UUID, `role`) and Compose secret wiring are already **observed**; the allowed signing-algorithm policy and actual Ticketing verifier/tests remain **G3** before these cases can count as integrated authorization evidence.

---

## 4. AI-Assisted Engineering Record

- **AI model / assistant:** OpenAI GPT-6 via ChatGPT, used to review the actual draft artifacts and available source documents in this interaction. No external coding agent, repository commit, code execution, or test execution is claimed.
- **Representative instructions received from the user:**
  1. Follow the official project, PL6/PL7 statements and the format already adopted in the repository when creating the Ticket Purchase spec.
  2. Reconsider whether the official project statement resolves apparently open questions; reduce unsupported uncertainty rather than inventing stakeholder answers.
  3. Critically review `requirements.md`, `design.md` and `tasks.md`, producing a careful `review.md` consistent with the team's existing model.
- **Review method:** Compare all 12 atomic requirements with the 8 original Gherkin cases, the six-section technical design, the 16 task definitions and the dependency graph. Cross-check against the official course statement, team `REQ/REQUISITOS.md`, PL5 steering and PL6/PL7 criteria. Check testability and traceability, not just wording or formatting.
- **AI-assisted draft corrections:** Added acceptance Scenarios **9** (Notifications outage), **10** (ambiguous gateway timeout) and **11** (durability across application restart); updated the `design.md` verification matrix and `tasks.md` test coverage; repaired the `T10 --> T13` edge. These corrections are documented in Findings 1–4 and still require normal human review.
- **Human input actually observed:** The user explicitly questioned excessive open questions in an earlier requirements draft, prompting a source-based recheck and reduction to four team-decision items. **No team member has yet approved `DEC-TKP-01`–`04`, the simulator contract or the Ticketing JWT integration during this review.** Their acceptance/deferral must not be fabricated.
- **Updated-repository cross-check (15 November 2026):** Four additional, source-based findings (7–10) were recorded against the updated repository ZIP: state-label mismatch, already-known JWT claims versus missing verifier, absent payment simulator, and design/runtime transport/route discrepancy. The factual document changes were made only in the draft artifacts. No test or deployment was executed in this cross-check.
- **Human review still required:** Verify all ten findings against project sources; accept/reject the proposed corrections; decide **G1** (cardinality, initial state, state encoding, paths/DTOs), **G2** (simulator implementation), **G3** (JWT verifier/algorithm), and **G4** (retry/status/key retention) before implementing their affected behavior. Record the responsible member and decision in the next review revision.
- **Implementation / validation status:** **Not started in this review.** No tests, pipelines, Docker deployments or DB migrations were executed to substantiate this review. Test commands/results belong in PL7's `validation.md`, not as invented successes here.

**PL6 → PL7 readiness verdict:** The feature now has a reviewable specification, technical design, tasks, traceability and a three-case testability challenge. The **documentation draft is ready for team review**, but **Scenario 1 is not yet an approved, executable baseline** until the blocking G1–G3 contracts are confirmed and the test cases are actually derived and run. G4 must be resolved before finalizing the replay/duplicate-response behavior. Implement the smallest *complete* approved acceptance scenario first and report limitations candidly.
