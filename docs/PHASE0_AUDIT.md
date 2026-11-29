# Phase 0 — Repository Discovery and Audit

Audit date: 2026-11-29. This describes the project **as found**, before any change.

## 1. What was examined

| Location | What it is |
|---|---|
| Repository root (`src/`, `pom.xml`, `package.json`) | React frontend and Spring Boot backend mixed in one folder |
| `origin/main` | Latest commit `bde05f3` "Harden HRMS configuration and certificate uploads" |
| Older copies in the working folder | Untracked earlier variants of the frontend and backend |

Later prototypes outside this repository added JWT sign-in and roles, then self-registration, admin approval, "complete training" and approving or invalidating certificates.

An existing development database had a schema **newer than any backend source available**: it had `employee.role`, `employee.password_hash`, `employee.can_login`, `training_record.approval_status` and `training_record.admin_remarks`.

## 2. Documentation found

No SRS, project report, ER diagram or requirements document exists in the workspace. The requirement sources used, in order of weight:

1. `README.md` (current and earlier versions in Git history).
2. The earlier README (`8c7a5d3`): "employees can submit training details and upload certificates, while reporting officers can review employee records and verify training information".
3. The latest frontend prototype, which defines the newest API contract and workflow.
4. The existing database schema.

No other project documentation was found.

## 3. Architecture as found

```
React 19 + Vite + Tailwind 4  --fetch-->  Spring Boot 4.0.6 / Java 21  --JPA-->  PostgreSQL 17
(single page, no router)                  (1 controller, 1 service)              (ddl-auto=update)
```

API at `eb4719b`: `POST /api/certificates/save`, `GET /api/certificates/all`, `GET /api/certificates/employee/{id}`, `GET /api/certificates/download/{id}`.

## 4. Baseline verification (commit `eb4719b`)

| Check | Result |
|---|---|
| `npm run build` | passes |
| `npm run lint` | **fails, 44 errors** |
| `mvn test` | 1 test passes (context load only) |

## 5. Problems identified

### Security
| # | Severity | Problem |
|---|---|---|
| S1 | Critical | No authentication or authorization. Anyone can read, create and download all employee data. |
| S2 | High | Configuration secrets were not fully supplied through the environment. |
| S3 | High | Upload stores the client's filename on disk with no content check (path traversal and arbitrary file types). Partly fixed in `bde05f3`. |
| S4 | Medium | `@CrossOrigin("*")`. Fixed in `bde05f3`. |
| S5 | Medium | Exception messages returned to clients. |

### Correctness
| # | Problem |
|---|---|
| B1 | `record.setFileType(path)` instead of `setFilePath(path)`: downloads always 404 and the MIME type is overwritten. |
| B2 | Frontend sends the certificate's **file name**, not the file. |
| B3 | "Delete" only removes the card in the browser; no delete API. Table view passes the wrong arguments. |
| B4 | `EmployeeRepository extends JpaRepository<Employee, Long>` but the key is a `String`. |
| B5 | Any submitted department or module name silently creates a new row. |
| B6 | Employee name/department in a submission are ignored when the ID already exists. |
| B7 | The current code cannot insert into the newer database schema: status values (`Completed`) violate the check constraint and `role` / `approval_status` are `NOT NULL`. |

### Structure and quality
* Frontend and backend share one root and one `.gitignore`.
* Five overlapping copies of the project in the workspace.
* Unused files: `JsonPreview.jsx` (debug panel), `trainingData.json`, `hero.png`, `react.svg`, `vite.svg`, `icons.svg`, empty `App.css`.
* About 1 MB of oversized logo assets.
* No validation layer, DTOs, exception handler, pagination, logging policy, migrations or API docs.
* Dockerfile only builds the backend; no compose file; no CI.
* UI links point to a real government portal and the footer claims to be an official portal.
* FAQ text describes OTP and password-reset features that do not exist.

## 6. Documentation comparison

| Requirement (source) | State at `eb4719b` | Plan |
|---|---|---|
| Submit training record (README) | Partial (B2, B7) | Rebuild |
| Upload certificate (README) | Broken (B1, B2) | Fix, validate |
| Track status: Completed, In Progress, Under Review, Expired (README) | Free text | Enum plus derived display status |
| Reporting officer verifies records (old README) | Missing | Review workflow |
| View employee profiles (old README) | Missing | Employee pages |
| Training module management (README) | Missing | CRUD |
| Department-wise organisation (README) | Partial | CRUD and filters |
| Search and filter, grid/table (README) | Client side only | Server side search, sort, pagination |
| Record deletion (README "in progress") | Missing | Owner-only delete |
| Authentication, RBAC (README "in progress") | Missing | Implement |
| Self-registration and approval (latest frontend, DB) | Missing | Implement |
| Dashboard analytics (README "future") | Missing | Implement (also requested for this upgrade) |
| AI chatbot (upgrade request) | Missing | Implement |
| Leave, attendance, performance (README "future") | Missing | **Out of scope** |

## 7. Ambiguities and decisions

All are reversible.

| Ambiguity | Decision |
|---|---|
| Two status vocabularies (README four values; database `IN_PROGRESS`/`COMPLETED` plus approval) | Keep the database values; derive "Under review", "Rejected", "Expired" for display. |
| "Expired" has no date to expire on | Optional `expiry_date` on a record. |
| Is a certificate its own entity? | No. The README lists certificate details as fields of a training record. |
| Is an instructor an entity? | Yes, a small reference table, so names stay consistent. |
| Who is a reporting officer? | Role `ADMIN`, organisation-wide. No per-employee reporting line is documented. |
| Can admins delete records? | No (latest frontend: owner only; admins reject instead). |
| Can a rejected certificate be re-uploaded? | Yes, by the owner. |
| Can an admin approve their own record? | No (separation of duties). |

## 8. Roadmap

| Phase | Outcome |
|---|---|
| 1 | Sync with `origin/main`, split into `backend/` and `frontend/`, archive duplicates, clean up |
| 2 | Layered backend with DTOs, validation, errors, pagination, API docs |
| 3 | Flyway migrations that upgrade the legacy schema without losing data |
| 4 | New multi-page UI |
| 5 | JWT authentication, role checks, rate limiting, secret handling |
| 6 | Chatbot with permission-checked read-only tools and a configurable provider |
| 7 | Automated tests and end-to-end verification |
| 8 | README and implementation report |
| 9 | Git review, then ask before commit and before push |
