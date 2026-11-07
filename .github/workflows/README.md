# MetroIsJustABus — CI/CD Pipeline Documentation
#
# RP-012 … RP-027: CI/CDE/CD and Deployment requirements
# See REQ/REQUISITOS.md Section 3 for full requirement text
#
# ─── Pipeline Overview ──────────────────────────────────────────────────────
#
#   PR / push to main
#     │
#     ▼
#   ┌─────────────────────────────────────────┐
#   │  ci.yml — CI: Build, Test & Quality     │
#   │  • Frontend: ESLint + tsc + Vitest      │
#   │  • Core (Java): Checkstyle/PMD + JUnit  │
#   │  • Ticketing (C#): format + xUnit       │
#   │  • Notifications: Checkstyle + tests   │
#   │  • Disruptions (C#): format + tests     │
#   │  • Docker images → GHCR (tagged w/ SHA) │
#   └─────────────────────────────────────────┘
#     │ (on success, main branch only)
#     ▼
#   ┌─────────────────────────────────────────┐
#   │  cd-dev.yml — Auto-deploy to DEV        │
#   │  • Self-hosted runner on dev machine    │
#   │  • Rolling update per service           │
#   │  • Health checks after deploy           │
#   │  • System/E2E tests (Playwright)        │
#   │  • Deployment record → DEP/dev/         │
#   └─────────────────────────────────────────┘
#     │ (manual trigger with git SHA)
#     ▼
#   ┌─────────────────────────────────────────┐
#   │  cd-prod.yml — Gated deploy to PROD     │
#   │  • Manual approval (GitHub Environment) │
#   │  • Rolling update per service           │
#   │  • Health check → rollback on failure   │
#   │  • Deployment record → DEP/prod/        │
#   │  • Git tag: prod-YYYYMMDD-HHMMSS-SHA    │
#   └─────────────────────────────────────────┘
#
# ─── Required GitHub Secrets ────────────────────────────────────────────────
#
#   GITHUB_TOKEN          — automatic, for GHCR push/pull
#   DEV_HOST              — (optional) dev server hostname
#   DEV_USER              — (optional) SSH user for dev server
#   POSTGRES_PASSWORD     — production DB password (RP-026)
#   RABBITMQ_PASSWORD     — production RabbitMQ password (RP-026)
#   JWT_SECRET            — production JWT signing secret (RP-026)
#
# ─── Required GitHub Environments ───────────────────────────────────────────
#
#   dev   — no protection rules (auto-deploy)
#   prod  — required reviewers (manual approval gate, RP-017)
#
# ─── Self-Hosted Runners (RP-020) ───────────────────────────────────────────
#
#   Dev machine must have a runner with labels: [self-hosted, dev, docker]
#   Prod machine must have a runner with labels: [self-hosted, prod, docker]
#
#   Setup: GitHub → Settings → Actions → Runners → New self-hosted runner
#
# ─── Local Development ──────────────────────────────────────────────────────
#
#   docker compose up                    # full stack (base config)
#   docker compose -f docker-compose.yml -f docker-compose.dev.yml up   # dev
#   docker compose -f docker-compose.yml -f docker-compose.prod.yml up  # prod (needs secrets)
#
# ─── Traceability (RP-018) ──────────────────────────────────────────────────
#
#   Every Docker image is tagged with the git SHA.
#   Deployment records in DEP/{env}/last-deployment.json link
#   git SHA → image tag → environment → timestamp.
