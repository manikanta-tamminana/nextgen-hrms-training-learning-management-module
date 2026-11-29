# NextGen HRMS – AI-Powered Workforce Intelligence

Training, skills and workforce-development software: record training and verify certificates, measure skill gaps, rank real courses against them, order them into learning plans, and give reporting officers calculated workforce insights. A language model, when configured, **explains** results and answers questions. It never calculates or decides them.

**Stack:** React 19 · Vite · Tailwind CSS 4 · Spring Boot 4 (Java 21) · PostgreSQL 17 · Flyway · Spring Security (JWT) · Python · FastAPI · Pydantic · Claude (optional)

This is an internship / portfolio project, not an official government system.

## Architecture

```mermaid
flowchart LR
    B[React app] -->|REST + user token| S[Spring Boot<br/>permissions, scores, ranking, history]
    S --> P[(PostgreSQL)]
    S -->|short-lived service token| A[FastAPI AI service<br/>prompts, model calls, output checks]
    A --> M[Claude API]
```

The AI service has no database access. Without it, everything calculated keeps working; only model-written text is missing.

## What works

| Feature | How it is produced |
|---|---|
| Registration with approval, roles, employee directory | Application rules |
| Training records, certificate upload and review, expiry | Application rules |
| Mandatory training, enrollment, completion figures | Calculation |
| Skills, requirements, **skill-gap scores** with coverage | Calculation |
| Course prerequisites | Application rules |
| **Recommendations** of real courses, history, officer review | Ranking formula; model explanation optional |
| **Learning roadmaps** with milestones and progress | Planning rules; model guidance optional |
| **Workforce metrics and insights** | Calculation and rule findings; model interpretation optional |
| **Assistant** with 16 permission-checked, read-only tools | Model, or keyword-based basic mode |
| AI limits, usage and cost estimates; audit history | Application rules |

**Screens:** the web app covers accounts, records, review, catalog, skills, skill-gap analytics, prerequisites, assignments and the chat window. Recommendations, roadmaps, workforce insights, history and AI usage **have no screens yet**: use the API ([contract](docs/FRONTEND_API_INTEGRATION.md)). The chat can read saved recommendations and roadmaps but cannot create them.

> **Model status:** the AI features are tested against local stand-ins for the model API. They have **not** been run against a live model.

## How the numbers work

```text
gap score = Σ(missing levels × importance) ÷ Σ(required level × importance) × 100
course score = Σ(levels the course closes × importance) ÷ Σ(gap × importance) × 100
```

A higher gap score means a larger gap. Only officer-verified levels and approved, unexpired training count. Unassessed skills count as zero, so coverage is shown beside the score. Details and examples: [implementation report](PROJECT_IMPLEMENTATION_REPORT.md#19-skill-gap-calculation-formula).

## Project layout

```text
backend/      Spring Boot API
ai-service/   FastAPI AI service
frontend/     React app
docs/         API contract, OpenAPI file, audits
scripts/      run-backend.sh, run-ai-service.sh
```

## Quick start

Needs JDK 21, Node.js 22+, PostgreSQL 15+; [uv](https://docs.astral.sh/uv/) for the AI service.

```bash
# 1. Database (new installation)
createuser --pwprompt hrms_user
createdb --owner hrms_user hrms

# 2. Settings: database, JWT_SECRET, ADMIN_BOOTSTRAP_*
cp .env.example .env

# 3. API on http://localhost:8080
export JAVA_HOME=/path/to/jdk-21      # macOS Homebrew: /opt/homebrew/opt/openjdk@21
./scripts/run-backend.sh

# 4. Web app on http://localhost:5173 (second terminal)
cd frontend && npm ci && npm run dev

# 5. Optional AI service on http://localhost:8000 (third terminal; set AI_SERVICE_SECRET in .env)
./scripts/run-ai-service.sh
```

Sign in with the administrator from `.env`. Add an instructor under **Training catalog**, then job roles, skills and requirements.

### Sample data

Use an empty database and add `SPRING_PROFILES_ACTIVE=demo` and `DEMO_PASSWORD=pick-a-password` to `.env`. Accounts: `DEMO-ADMIN` (officer), `DEMO-101` to `DEMO-104` (employees), `DEMO-105` (awaiting approval). Everything is fictional.

## Enabling AI

| Goal | Settings in `.env` |
|---|---|
| Real model through the AI service | `AI_SERVICE_SECRET` (32+ characters), `AI_API_KEY` |
| Try the flow without a key or cost | `AI_SERVICE_SECRET`, `AI_SERVICE_PROVIDER=mock` — fixed text labelled as **not AI** |
| Chat only, without the AI service | `AI_API_KEY` |
| No model at all | `AI_PROVIDER=offline` |

Also available: `AI_MODEL`, `AI_EFFORT`, daily limits, a token budget and prices for cost estimates. See [.env.example](.env.example). In AI modes, data needed for an answer is sent to the model provider.

## Docker

```bash
cp .env.example .env     # DB_PASSWORD, JWT_SECRET, ADMIN_BOOTSTRAP_*, AI_SERVICE_SECRET
docker compose up --build
```

Open <http://localhost:8081>. Only the web server is published, on this machine only; put an HTTPS proxy in front before exposing it.

## Upgrading an existing database

Flyway upgrades on first start and keeps existing rows. Back up first (`pg_dump -d hrms -Fc -f hrms-backup.dump`), use the owner of the existing tables as `DB_USERNAME`, and try it on a restored copy before the real database. To go back, restore the backup.

An existing administrator keeps their password. If it was ever a default or shared one, change it on the **My profile** page. If nobody knows it, run `UPDATE employee SET account_status = 'DISABLED' WHERE employee_id = '<admin-id>';`, set `ADMIN_BOOTSTRAP_ID` to that ID with a new password, and restart.

## Tests

```bash
cd backend && ./mvnw verify                  # 168 tests on a throw-away PostgreSQL
cd ai-service && uv run pytest               # 53 tests, no key needed
cd frontend && npm run lint && npm test && npm run build
```

## Documentation

| Document | Contents |
|---|---|
| [Implementation report](PROJECT_IMPLEMENTATION_REPORT.md) | How everything works and why, diagrams, database, security, evaluation, limitations |
| [Frontend API integration](docs/FRONTEND_API_INTEGRATION.md) · [OpenAPI](docs/openapi.json) | Contracts and examples |
| [AI architecture audit](docs/AI_ARCHITECTURE_AUDIT.md) | Options compared and the current state |

## Security notes

BCrypt password hashes, signed expiring tokens re-checked on every request, role and ownership checks on the server, rate limits, content-based file validation, minimal data to the AI service, checks on model output, and no secrets in the code. Known limits are listed in the [report](PROJECT_IMPLEMENTATION_REPORT.md#38-known-limitations).

## Author

**Manikanta Tamminana** · [github.com/manikanta-tamminana](https://github.com/manikanta-tamminana)

The sign-in, approval and review workflow builds on earlier prototypes of this module and their contributors.
