# NextGen HRMS – Training & Learning Management

A full-stack application for recording employee training, uploading certificates and having a reporting officer verify them, with a built-in assistant that answers questions about the data each person is allowed to see.

**Stack:** React 19 · Vite · Tailwind CSS 4 · Spring Boot 4 (Java 21) · PostgreSQL 17 · Flyway · Spring Security (JWT) · Claude (optional)

This is an internship / portfolio project. It is not an official government system.

## Features

| Employees | Reporting officers (administrators) |
|---|---|
| Register and wait for approval (IDs already in the directory get a login from an officer) | Approve or reject registrations, reset or disable logins |
| Record training as *In progress* or *Completed* | See all records, search, filter, sort |
| Upload a certificate (PDF, PNG, JPEG, 5 MB) | Download certificates; approve them or mark them invalid with a reason |
| Follow the status, correct a rejected certificate | Manage departments, modules, training types and instructors |
| Personal dashboard | Organisation dashboard |
| See required and current skill levels; rate yourself | Define job roles, skills and requirements; verify skill levels |
| See mandatory and enrolled courses with due dates; enroll yourself | Set mandatory training, assign courses, follow completion and overdue work |
| See their own skill-gap score (API and assistant) | Rank departments and skills by gap (API and assistant) |
| Ask the assistant about their own records, skills and assigned training | Ask the assistant about records, gaps and training completion |

Record statuses:

```text
In progress ──submit certificate──▶ Under review ──approve──▶ Completed ──expiry date passes──▶ Expired
                                        ▲    └──mark invalid──▶ Rejected
                                        └──────submit corrected certificate──────┘
```

## Project layout

```text
backend/    Spring Boot API        (controller → service → repository)
frontend/   React single-page app  (pages, features, components, api)
docs/       Phase 0 audit of the original project
scripts/    run-backend.sh
docker-compose.yml, .env.example
PROJECT_IMPLEMENTATION_REPORT.md   how and why it is built this way
```

## Quick start (local)

Requirements: JDK 21, Node.js 22 or newer, PostgreSQL 15 or newer.

```bash
# 1. Database (new installation)
createuser --pwprompt hrms_user
createdb --owner hrms_user hrms

# 2. Settings
cp .env.example .env          # set DB_USERNAME, DB_PASSWORD, JWT_SECRET, ADMIN_BOOTSTRAP_*

# 3. API on http://localhost:8080
export JAVA_HOME=/path/to/jdk-21     # macOS Homebrew: /opt/homebrew/opt/openjdk@21
./scripts/run-backend.sh

# 4. Web app on http://localhost:5173 (second terminal)
cd frontend
npm ci
npm run dev
```

Sign in with the administrator ID and password you put in `.env`. Then add at least one instructor under **Training catalog**; employees need one to create a record.

### Try it with sample data

Use an empty database and add these to `.env`:

```bash
SPRING_PROFILES_ACTIVE=demo
DEMO_PASSWORD=pick-a-demo-password
```

Accounts: `DEMO-ADMIN` (reporting officer), `DEMO-101` to `DEMO-104` (employees), `DEMO-105` (awaiting approval). All use `DEMO_PASSWORD`. All names, records, job roles, skills, course descriptions and prerequisites are fictional. A new installation starts with no job roles or skills: add them under **Training catalog**, then set **Skill requirements**.

## Upgrading an existing database

Flyway upgrades databases created by the earlier prototypes automatically on first start. Rows are kept; old columns are left in place.

1. Back up first: `pg_dump -d hrms -Fc -f hrms-backup.dump`
2. Set `DB_USERNAME` to the **owner of the existing tables** (the upgrade alters them). Check with `psql -d hrms -c '\dt'`.
3. Start the backend.

An existing administrator keeps their password. If it was ever a default or shared password, change it on the **My profile** page. If nobody knows it:

```sql
UPDATE employee SET account_status = 'DISABLED' WHERE employee_id = '<admin-employee-id>';
```

then set `ADMIN_BOOTSTRAP_ID` to that ID with a new `ADMIN_BOOTSTRAP_PASSWORD`, and restart.

## Run with Docker

```bash
cp .env.example .env     # set DB_PASSWORD, JWT_SECRET, ADMIN_BOOTSTRAP_ID, ADMIN_BOOTSTRAP_PASSWORD
docker compose up --build
```

Open <http://localhost:8081>. The database and certificates live in named volumes. The port is bound to this machine only; put a TLS proxy in front before exposing it.

## Configuration

Everything is set through environment variables; see [.env.example](.env.example). The important ones:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | Signs sign-in tokens, 32+ characters. Required in the `prod` profile |
| `ADMIN_BOOTSTRAP_ID`, `ADMIN_BOOTSTRAP_PASSWORD` | First administrator, used only while none exists |
| `FRONTEND_ORIGIN` | Browser origin allowed by CORS |
| `APP_TIME_ZONE` | Decides what "today" is (default `Asia/Kolkata`) |
| `FILE_UPLOAD_DIR` | Where certificates are stored (relative to `backend/`) |
| `AI_PROVIDER`, `AI_API_KEY`, `AI_MODEL`, `AI_EFFORT`, `AI_DAILY_LIMIT` | Assistant |
| `API_DOCS_ENABLED=true` | Swagger UI at `/swagger-ui.html` |

## Skill-gap scores

```text
gap       = max(0, required level − current level)
gap score = Σ(gap × importance) ÷ Σ(required level × importance) × 100
```

`0%` means every requirement is met. The current level is the higher of the officer-verified level and approved, unexpired training; self-ratings do not count. **Coverage** shows how many required skills have either, because unassessed skills count as zero. This is a calculation, not an AI model.

| Request | Who |
|---|---|
| `GET /api/employees/{id}/skill-gaps` | The employee or an officer |
| `GET /api/skill-gaps?departmentId=&jobRoleId=` | Officers |

There are no screens for these yet.

## Course prerequisites

Officers can set which courses are advised before another with `PUT /api/training-modules/{id}/prerequisites` and a body such as `{"moduleIds": [3]}`; anyone signed in can read them with `GET`. Loops are refused. The order is advice and never blocks enrollment. There is no editing screen yet.

## The assistant

Without an API key it runs in **basic mode**: keyword matching over the same data, clearly labelled in the chat window. To use Claude, put a key in `.env` and restart:

```bash
AI_API_KEY=your-key
AI_MODEL=claude-opus-5-5
```

In AI mode, questions and the data needed to answer them are sent to the provider. The assistant can only read, and only what the signed-in user may see.

> The Claude integration is tested against a local stand-in for the API. It has **not** been tested against the live service.

## Tests

```bash
cd backend && ./mvnw verify       # 105 tests on a throw-away embedded PostgreSQL
cd frontend && npm run lint && npm test && npm run build    # 32 tests
```

## Security notes

BCrypt password hashes, signed expiring tokens re-checked against the database on every request, role and ownership checks on the server, rate limits on sign-in, registration and chat, content-based file validation, and no secrets in the code. Details and known limits are in the [implementation report](PROJECT_IMPLEMENTATION_REPORT.md#13-authentication-and-security).

## Author

**Manikanta Tamminana** · [github.com/manikanta-tamminana](https://github.com/manikanta-tamminana)

The sign-in, approval and review workflow builds on earlier prototypes of this module and their contributors.
