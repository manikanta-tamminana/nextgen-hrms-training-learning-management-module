# NextGen HRMS – Training and Learning Management Module

Software for recording employee training, verifying certificates, measuring skill gaps and planning what to learn next. A language model, when configured, **explains** results and answers questions. It never calculates or decides them.

**Stack:** Java 21 · Spring Boot 4 · Spring Data JPA · Spring Security (JWT) · PostgreSQL · Flyway · React 19 · Vite · Tailwind CSS 4 · Python · FastAPI · Pydantic · Claude (optional)

## Internship context

This project began during an HRMS internship associated with NIC (National Informatics Centre), Tripura State Centre, as the training and learning management module of a larger HRMS.

It is a personal internship and portfolio project. **It is not an official government system**, it is not in production use, and any emblem shown in the interface does not imply official endorsement.

The repository history has two clearly different periods:

| Period | Content |
|---|---|
| June 2026 | The first version: a React training form and record list, a Spring Boot REST API, PostgreSQL storage and certificate upload. It includes work by other contributors |
| October – November 2026 | Hardening, a full rebuild with sign-in and roles, management screens, skills, planning, AI features, tests and a new interface |

What was part of the first version, what was added later and what is still missing is listed requirement by requirement in [Requirement traceability](docs/REQUIREMENT_TRACEABILITY.md).

## Features

| Feature | How it is produced |
|---|---|
| Registration with officer approval, two roles, employee directory | Application rules |
| Departments, job roles, training types, courses (modules), instructors | Officer management |
| Training records created by employees, or by a reporting officer for an employee | Application rules |
| Certificate upload, download, review and expiry | Application rules |
| Mandatory training, enrollment, completion figures | Calculation |
| Skills, requirements, **skill-gap scores** with coverage | Calculation |
| Course prerequisites | Application rules |
| **Recommendations** of real courses, history, officer review | Ranking formula; model explanation optional |
| **Learning roadmaps** with milestones and progress | Planning rules; model guidance optional |
| **Workforce metrics and insights** | Calculation and rule findings; model interpretation optional |
| **Assistant** with 16 permission-checked, read-only tools | Model, or keyword-based basic mode |
| AI limits, usage and cost estimates; audit history | Application rules |

**Screens:** the web app covers accounts, records, certificate review, the catalog, skills, skill-gap analytics, prerequisites, assignments and the assistant. Recommendations, roadmaps, workforce insights, record history, audit events and AI usage **have no screens yet**: use the API ([contract](docs/FRONTEND_API_INTEGRATION.md)). The assistant can read saved recommendations and roadmaps but cannot create them. In the sign-in footer, **Contact Us**, **Terms of Use** and **About This Website** have no pages yet and say "Not available yet".

> **Model status:** the AI features are tested against local stand-ins for the model API. They have **not** been run against a live model.

## Screenshots

All people and data shown are fictional.

| Sign in | Officer dashboard |
|---|---|
| ![Sign-in page](docs/screenshots/sign-in.jpg) | ![Reporting officer dashboard](docs/screenshots/officer-dashboard.jpg) |

| Employee dashboard | Training records |
|---|---|
| ![Employee dashboard](docs/screenshots/employee-dashboard.jpg) | ![Training records list](docs/screenshots/training-records.jpg) |

| My skills | Analytics |
|---|---|
| ![Skill gaps of one employee](docs/screenshots/my-skills.jpg) | ![Organisation analytics](docs/screenshots/analytics.jpg) |

On a phone:

<p>
<img src="docs/screenshots/sign-in-phone.jpg" alt="Sign-in page on a phone" width="180">
<img src="docs/screenshots/employee-dashboard-phone.jpg" alt="Employee dashboard on a phone" width="180">
<img src="docs/screenshots/training-records-phone.jpg" alt="Training records on a phone" width="180">
<img src="docs/screenshots/my-skills-phone.jpg" alt="Skills page on a phone" width="180">
</p>

## Architecture

```mermaid
flowchart LR
    B[React app] -->|REST + user token| S[Spring Boot<br/>permissions, scores, ranking, history]
    S --> P[(PostgreSQL)]
    S --> F[Certificate files]
    S -->|short-lived service token| A[FastAPI AI service<br/>prompts, model calls, output checks]
    A --> M[Claude API]
```

Spring Boot owns data, permissions and calculations. The AI service has no database access. Without it, everything calculated keeps working; only model-written text is missing. Details: [implementation report](PROJECT_IMPLEMENTATION_REPORT.md).

## How the numbers work

```text
gap score = Σ(missing levels × importance) ÷ Σ(required level × importance) × 100
course score = Σ(levels the course closes × importance) ÷ Σ(gap × importance) × 100
```

A higher gap score means a larger gap. Only officer-verified levels and approved, unexpired training count. Unassessed skills count as zero, so coverage is shown beside the score. Examples: [implementation report](PROJECT_IMPLEMENTATION_REPORT.md#19-skill-gap-calculation-formula).

## Folder structure

```text
backend/      Spring Boot API, database migrations and Java tests
ai-service/   FastAPI AI service, request contracts and Python tests
frontend/     React app and its tests
e2e/          Browser checks of the running application
docs/         API contract, OpenAPI file, traceability, audits, screenshots
scripts/      run-backend.sh, run-ai-service.sh
docker-compose.yml, .env.example, .github/workflows/ci.yml
```

## Prerequisites

| Tool | Version | Needed for |
|---|---|---|
| JDK | 21 | Backend |
| Node.js | 22 or newer | Frontend and browser checks |
| PostgreSQL | 15 or newer (developed on 17) | Database |
| [uv](https://docs.astral.sh/uv/) and Python 3.12+ | – | AI service (optional) |
| Google Chrome | – | Browser checks (optional) |
| Docker with Compose | – | Container setup (optional) |

## Installation

```bash
git clone https://github.com/manikanta-tamminana/nextgen-hrms-training-learning-management-module.git
cd nextgen-hrms-training-learning-management-module
cp .env.example .env          # settings; .env is ignored by Git
(cd frontend && npm ci)       # frontend packages
```

Maven (through `./mvnw`) and uv download the backend and AI packages on first use.

## Environment configuration

Edit `.env`. Every variable is described in [.env.example](.env.example); the full table is in [report section 30](PROJECT_IMPLEMENTATION_REPORT.md#30-environment-variables).

| Setting | Meaning |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | At least 32 characters; required in production and in Docker |
| `ADMIN_BOOTSTRAP_ID`, `_NAME`, `_PASSWORD` | The first reporting officer |
| `APP_TIME_ZONE`, `FILE_UPLOAD_DIR`, `FRONTEND_ORIGIN` | Time zone, certificate folder, allowed web address |
| `AI_SERVICE_SECRET`, `AI_API_KEY` | Only for AI features |

Never commit `.env`, and never put an API key in the frontend.

## Database setup

```bash
createuser --pwprompt hrms_user
createdb --owner hrms_user hrms
```

The backend creates and upgrades the tables itself (Flyway) when it starts.

**Existing database:** back it up first (`pg_dump -d hrms -Fc -f hrms-backup.dump`), use the owner of the existing tables as `DB_USERNAME`, and try the upgrade on a restored copy before the real one. To go back, restore the backup.

An existing administrator keeps their password. If it was ever a default or shared one, change it on the **My profile** page. If nobody knows it, run `UPDATE employee SET account_status = 'DISABLED' WHERE employee_id = '<admin-id>';`, set `ADMIN_BOOTSTRAP_ID` to that ID with a new password, and restart.

## Running the project

```bash
# 1. API on http://localhost:8080
export JAVA_HOME=/path/to/jdk-21      # macOS Homebrew: /opt/homebrew/opt/openjdk@21
./scripts/run-backend.sh

# 2. Web app on http://localhost:5173 (second terminal)
cd frontend && npm run dev

# 3. Optional AI service on http://localhost:8000 (third terminal; set AI_SERVICE_SECRET in .env)
./scripts/run-ai-service.sh
```

Sign in with the administrator from `.env`. Add an instructor under **Training catalog**, then job roles, skills and requirements.

### Sample data

Use an empty database and add `SPRING_PROFILES_ACTIVE=demo` and `DEMO_PASSWORD=pick-a-password` to `.env`. Accounts: `DEMO-ADMIN` (reporting officer), `DEMO-101` to `DEMO-104` (employees), `DEMO-105` (awaiting approval). Everything is fictional.

### Enabling AI

| Goal | Settings in `.env` |
|---|---|
| Real model through the AI service | `AI_SERVICE_SECRET` (32+ characters), `AI_API_KEY` |
| Try the flow without a key or cost | `AI_SERVICE_SECRET`, `AI_SERVICE_PROVIDER=mock` — fixed text labelled as **not AI** |
| Chat only, without the AI service | `AI_API_KEY` |
| No model at all | `AI_PROVIDER=offline` |

In AI modes, data needed for an answer is sent to the model provider.

## Docker

```bash
cp .env.example .env     # DB_PASSWORD, JWT_SECRET, ADMIN_BOOTSTRAP_*, AI_SERVICE_SECRET
docker compose up --build
```

Open <http://localhost:8081>. Only the web server is published, on this machine only; put an HTTPS proxy in front before exposing it.

> **Verification status:** checked locally on 29 November 2026 with fictional data and the mock AI provider: all four containers healthy, browser journey 23/23, page checks 10/10. The [CI workflow](.github/workflows/ci.yml) repeats this on every push to `main`. It has not been run with a live model or on a public server.

## Testing

```bash
cd backend && ./mvnw verify                  # 189 tests on a throw-away PostgreSQL
cd ai-service && uv run pytest               # 53 tests, no key needed
cd frontend && npm run lint && npm test && npm run build    # 123 tests
```

Browser checks against a running demo installation are described in [e2e/README.md](e2e/README.md): a 23-step journey and a check of every page for both roles at three screen widths.

## API overview

All paths start with `/api`. Everything except sign-in, registration and the public department list needs `Authorization: Bearer <token>`. Errors are RFC 9457 problem details.

| Area | Paths |
|---|---|
| Accounts | `/auth/*` |
| Employees | `/employees/*` |
| Catalog | `/departments`, `/training-types`, `/instructors`, `/training-modules`, `/job-roles`, `/skills` |
| Training records and certificates | `/training-records/*` |
| Assignments | `/mandatory-training`, `/enrollments`, `/training-compliance`, `/employees/{id}/training-plan` |
| Skills and gaps | `/skill-requirements`, `/employees/{id}/skills`, `/employees/{id}/skill-gaps`, `/skill-gaps` |
| Recommendations and roadmaps | `/employees/{id}/recommendation-runs`, `/recommendations`, `/employees/{id}/roadmaps`, `/roadmaps` |
| Workforce | `/workforce/metrics`, `/workforce/insights` |
| AI, history, dashboard | `/assistant/*`, `/ai/*`, `/audit-events`, `/dashboard` |

The full description of all 93 operations is [docs/openapi.json](docs/openapi.json). Set `API_DOCS_ENABLED=true` for Swagger UI at `/swagger-ui.html`.

## Documentation

| Document | Contents |
|---|---|
| [Implementation report](PROJECT_IMPLEMENTATION_REPORT.md) | How everything works and why, database, security, testing, limitations |
| [Requirement traceability](docs/REQUIREMENT_TRACEABILITY.md) | Each requirement, where it is implemented and how it was checked |
| [Frontend API integration](docs/FRONTEND_API_INTEGRATION.md) · [OpenAPI](docs/openapi.json) | Contracts and examples |
| [AI architecture audit](docs/AI_ARCHITECTURE_AUDIT.md) | Options compared and the current state |
| [First repository audit](docs/PHASE0_AUDIT.md) | The project as it was before the rebuild |
| [Interview preparation](docs/INTERVIEW_PREPARATION.md) | Design questions and answers |
| [Changelog](CHANGELOG.md) | What changed, by date |

## Security notes

BCrypt password hashes, signed expiring tokens re-checked on every request, role and ownership checks on the server, rate limits, content-based file validation, minimal data to the AI service, checks on model output, and configuration secrets read from the environment. Known limits are listed in the [report](PROJECT_IMPLEMENTATION_REPORT.md#38-known-limitations).

## Author and contributors

**Manikanta Tamminana** · [github.com/manikanta-tamminana](https://github.com/manikanta-tamminana)

The June 2026 version includes work by **abSenpai** (first frontend) and **Sanjhuk Chakma** (first backend and Docker setup), as recorded in the Git history.
