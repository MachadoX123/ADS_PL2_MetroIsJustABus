# Specification Validation & Review: Ticket Purchase & Issuance

**PR #9 catalogue bootstrap — locally validated 2026-11-23:** Full Maven verify plus Checkstyle/PMD: **156 tests PASS, zero failures/errors/skips, BUILD SUCCESS**. The rebuilt local Ticketing service is healthy; the catalogue API exposes all four V3 types and preserves the older local demo row. Three Playwright API cases passed; after installing the missing Chromium executable, the UI purchase/new-login case passed separately. The Notifications-outage case was intentionally skipped in this run. Shared dev deployment, the new commit's CI and overall PR approval remain pending; the simulator restart limitation is unchanged.

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/review.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 5: Specification Validation and AI Review  
**Status:** V3 catalogue bootstrap locally validated (2026-11-23): 156 Java tests, Checkstyle/PMD, local runtime catalogue and four applicable Playwright cases PASS (API and UI in separate runs). Shared dev deployment, new-commit CI and PR approval remain pending. RF-023 uncertain-payment recovery after simulator restart and RF-026 validation ownership remain as documented.
**Reviewed artifacts:** [`requirements.md`](requirements.md), [`design.md`](design.md), [`tasks.md`](tasks.md)  
**Authoritative context:** Course Project Statement v1.1 (repository baseline after 2026-11-20 merge), `REQ/REQUISITOS.md`, `.ai/steering/{product,tech-stack,conventions,principles}.md`, PL6 and PL7 instructions.

> **Evidence boundary:** The ten original findings below document a **PL6 document review**, not execution evidence or a team vote. Subsequent **PL7 test evidence is recorded separately in `validation.md`**, and the current checkpoint is summarized below. Findings labeled **Accept** mean that an AI-assisted *draft correction* was made or recommended; they do not imply a decision already made by the team. Pending team decisions remain **Defer**.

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
| **Finding 8 — JWT integration was presented as more unknown than it is.** At the original PL6 review checkpoint, Core `JwtTokenProvider.java` already issued `sub` UUID and `role`, and Compose shared `JWT_SECRET`, but the Ticketing verifier had not yet been implemented. Core `signWith(signingKey)` does not force HS256. | **AI** (Core Java/Compose source comparison) | **Accept factual clarification; Ticketing implementation subsequently locally tested** | G3 facts were corrected in `requirements.md`, `design.md` and `tasks.md`. TASK-TKP-05 later added the verifier and passed 15 security tests in the 33-test selected run; a real Core-issued-token/logout integration check is still pending. |
| **Finding 9 — A pre-existing remote payment service was being implied.** The updated repository contains no payment simulator or HTTP contract, while the official requirement only demands simulated payments with configurable failures. | **AI** (Ticketing source and project statement comparison) | **Accept removal of artificial external-service dependency; team choice pending** | Clarified that an in-process `PaymentGateway` Java adapter or a separate simulator can satisfy the boundary if correctly tested; the team must select the implementation. `TASK-TKP-08` may start with port/tests, but integrated behavior cannot be marked complete without a real configured simulator. |
| **Finding 10 — Design text and runtime configuration diverged.** `design.md` still said Scenarios 1–8, despite eleven scenarios, and its flow labeled the SPA–Nginx path HTTPS although the current Nginx configuration only has `listen 80`. `conventions.md` uses a generic route shape while Nginx uses a service prefix. | **AI** (document/Nginx comparison) | **Accept targeted editorial correction; shared convention clarification deferred** | Corrected the scenario range to 1–11; labeled HTTP as the current dev transport and HTTPS as a production goal; retained the implemented `/api/v1/ticketing/` prefix and flagged the shared convention for team clarification. No TLS deployment was claimed. |

**Original PL6 review outcome:** The three omitted acceptance cases and the task-graph discrepancy were corrected in the **draft documents**. An additional cross-repository check corrected the scenario count and clarified JWT, simulator, HTTP and state-encoding facts. The current baseline still contains **12 atomic feature requirements**, **11 Gherkin acceptance scenarios** and **16 implementation/validation tasks**. That original review did not establish test results or team approval; subsequent local PL7 evidence is recorded in `validation.md`.

**No unsupported expansion:** This review did **not** add actual payment providers, ticket refunds/transfers, arbitrary fares, new cross-database foreign keys, real-time GPS, a new staff-management feature, or unrequested `purchase.*` events. Staff catalogue editing, ticket validation and occupancy remain outside this bounded feature. The distinction between technical Saga compensation and a passenger refund feature is preserved. **Next implementation checks:** ensure ticket owner/type match the referenced purchase in TASK-TKP-10, provide reproducible runtime demo data as now requested in PR #9 (without presenting illustrative prices as official fares), and verify production JWT secret/configuration before delivery.

---

## 1.1 Provisional Implementation Decisions — Pending Team Confirmation

**Historical decision table:** Implementation-status wording below records its original checkpoint. The current implementation and local evidence are summarized in the header and final verification section; completed implementation does not imply team approval of the proposal.

**Decision status:** On **2026-11-20**, the feature author authorized provisional implementation assumptions to unblock development. These choices remain **pending team confirmation** and do not override the official assignment, `REQ/REQUISITOS.md`, or shared steering. Review the affected contracts before final PR approval and adjust the implementation if necessary.

| Reference | Provisional implementation choice | Team confirmation still needed | Affected work |
|---|---|---|---|
| `DEC-TKP-01` / G1 | **One ticket per purchase request** (one purchase creates at most one issued ticket) | Yes — team approval before finalizing database uniqueness/API | Scenario 1; `TASK-TKP-01/03/10` |
| `DEC-TKP-02` / G1 | Newly issued ticket starts **`COMPRADO`**, with no activation or journeys consumed | Yes — also resolve Portuguese `RF-025` states vs English `tech-stack.md` labels | Scenario 1; schema, DTOs |
| `DEC-TKP-03` / G1 | `POST /api/v1/ticketing/purchases` (JSON `{ticketTypeId}` + `Idempotency-Key`) and `GET /api/v1/ticketing/tickets`; `201 Created` on first success | Yes — team REST contract/DTO agreement | Scenario 1; controller/frontend |
| G2 | **Test-only** payment simulator mode `ticketing.payment.simulator.default-outcome=APPROVED` proposed for the initial test; actual `PaymentGateway` adapter and its controls **not yet implemented** | Yes — team decides in-process vs separate simulator and failure/reconciliation contract | `TASK-TKP-08/10/12` |
| G3 (Core PR #7) | **Integration approach aligned with Core contributor:** local HMAC/expiry/role verification plus Core `GET /api/v1/auth/me` on protected requests; compare verified identity and role. Core owns `tokenVersion`/logout revocation; Core unavailable → `503` fail closed | **Implementation verified locally (15 new security tests within 33/33 selected tests); live Core login/logout→Ticketing verification still pending.** Reconfirm contract if Core endpoint changes | `TASK-TKP-05`, secure integrated tests |
| Process | Keep existing SDD `.ai/sdd/specs/ticket-purchase/*.md` while developing; do not duplicate an OpenSpec proposal without group instruction | Yes — confirm whether OpenSpec has become mandatory for new work | PL7 artifacts / PR |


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

**Traceability limitations:** The matrix remains a *plan for feature-level verification*. `REQ-TKP-02` now has **local JWT/authorization tests** (15 new tests passed), but **not** a live Core logout or protected purchase-controller test; `REQ-TKP-03/07` still require a working simulator/recovery contract; Scenario 11 still requires a persistent-volume restart test. Actual test identifiers for TASK-TKP-01/02/03/04/05 are documented in source and `validation.md`; identifiers for future unimplemented scenarios are not invented.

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

**Testability result:** Preconditions, headers, observable HTTP statuses and negative side effects are defined using established authentication/authorization rules. In PL7, Ticketing security/HTTP-contract tests have now passed locally (15 new tests, 2026-11-20), including negative authorization checks with a controlled Core boundary. The **actual purchase controller and payment side effects are not implemented**, so the challenge is not yet fully proven end to end. An unverified/decode-only JWT or a constant `401/403` would not suffice; real Core-issued JWT/login/logout revocation and post-controller zero-payment/zero-ticket effects remain to be verified.

---

## 4. AI-Assisted Engineering Record

- **AI model / assistant:** OpenAI GPT-6 via ChatGPT, used to review the actual draft artifacts and available source documents in this interaction. No external coding agent, repository commit, code execution, or test execution is claimed.
- **Representative instructions received from the user:**
  1. Follow the official project, PL6/PL7 statements and the format already adopted in the repository when creating the Ticket Purchase spec.
  2. Reconsider whether the official project statement resolves apparently open questions; reduce unsupported uncertainty rather than inventing stakeholder answers.
  3. Critically review `requirements.md`, `design.md` and `tasks.md`, producing a careful `review.md` consistent with the team's existing model.
- **Review method:** Compare all 12 atomic requirements with the 8 original Gherkin cases, the six-section technical design, the 16 task definitions and the dependency graph. Cross-check against the official course statement, team `REQ/REQUISITOS.md`, PL5 steering and PL6/PL7 criteria. Check testability and traceability, not just wording or formatting.
- **AI-assisted draft corrections:** Added acceptance Scenarios **9** (Notifications outage), **10** (ambiguous gateway timeout) and **11** (durability across application restart); updated the `design.md` verification matrix and `tasks.md` test coverage; repaired the `T10 --> T13` edge. These corrections are documented in Findings 1–4 and still require normal human review.
- **Human input actually observed:** The user explicitly questioned excessive open questions in an earlier requirements draft, prompting a source-based recheck and reduction to four team-decision items. **This original PL6 review predates the later G3 alignment with the Core contributor and implementation preparation. `DEC-TKP-01`–`04` and the simulator contract still lack documented team approval.** Their acceptance/deferral must not be fabricated.
- **Updated-repository cross-check (15 November 2026):** Four additional, source-based findings (7–10) were recorded against the updated repository ZIP: state-label mismatch, already-known JWT claims versus missing verifier, absent payment simulator, and design/runtime transport/route discrepancy. The factual document changes were made only in the draft artifacts. No test or deployment was executed in this cross-check.
- **Human review still required:** Verify all ten findings against project sources; accept/reject the proposed corrections; decide **G1** (cardinality, initial state, state encoding, paths/DTOs), **G2** (simulator implementation), and **G4** (retry/status/key retention). For **G3**, the `/auth/me` approach was aligned with a Core contributor; executable verification against a real Core login/logout remains outstanding before integration acceptance. Record the responsible member and decision in the next review revision.
- **Original review / later implementation boundary:** At the time of the original PL6 review, no tests, pipelines, Docker deployments or DB migrations were executed *as part of that review*. Later PL7 work was executed locally and is recorded with its commands/results in `validation.md`. The initial RED and 33/33 selected-test success are **observed developer results**, not independently executed by the assistant or proof of real Core/payment integration.

**PL6 → PL7 current checkpoint (2026-11-20):** Specification, design, task traceability and the three-case challenge remain **drafts for team approval**. Scenario 1 **has an executable test and observed initial RED** (404 instead of 201), while the supporting persistence and security tests passed locally through TASK-TKP-05. This is not a complete passing acceptance scenario. G1 proposals remain provisional pending team review; G2 simulator and G4 retry details are still open. G3 `/auth/me` approach was aligned with the Core contributor, but a live Core logout test remains outstanding. Continue the minimal complete scenario and record actual evidence before final acceptance.


## Current local verification checkpoint — 2026-11-21

Local TKP-15 validation checkpoint complete (2026-11-21): full Ticketing Maven verify **153/153 PASS**, frontend **54/54 Vitest PASS**, post-wording TypeScript/Vite build and ESLint PASS, default real-stack Playwright **4 PASS + 1 opt-in SKIP**, separate Notifications-outage run **1 PASS**, and completed-ticket restart/SQL/browser reread PASS. **TKP-16 CI/CD, team approvals and simulator restart-safe recovery of uncertain payments remain open.** This is not blanket production or all-scenarios live-E2E approval.

`validation.md` final scenario matrix supersedes implementation-status wording in earlier dated checkpoints. All 12 requirements, 11 acceptance scenarios and 16 planned tasks are retained; no new business rules, fares, migration or feature scope were introduced by this documentation synchronization. Java tests use real PostgreSQL with controlled dependencies; live E2E evidence separately exercises Core/Nginx/Ticketing. Compensation/unknown-payment tests passing within one process do not establish durable recovery after simulator restart.


## Catalogue bootstrap review — PR #9 (2026-11-23)

**Review finding:** A new local/dev database needs purchasable ticket types without manual SQL insertion. This follow-up addresses that bootstrap gap; pending design decisions and overall PR approval remain separate.

**Finding:** V1/V2 create/update the schema; the four fixture rows existed only under test resources. The historical manually inserted local demo row was not shipped by Git, so a new local/dev DB had an empty catalogue.

**Resolution implemented and locally validated:** V3 supplies the four demo types using existing codes/policies and the same illustrative amounts as the fixtures. Preserve existing configured rows and purchase/ticket references. Isolate test fixtures rather than disabling the new migration. Update obsolete bootstrap instructions; preserve historical test evidence. Current validation and remaining deployment evidence are recorded in `validation.md`.
