# Project Implementation Report

**NextGen HRMS – Training & Learning Management Module** · upgrade of 29 November 2026

This report explains what the project was, what it is now, and why each important choice was made.

**Status**

* Backend (105 tests) and frontend (32 tests) pass. The browser scenarios were last run before skill-gap scores were added.
* Skill-gap scores are available through the API and the assistant, and course prerequisites through the API. Neither has screens yet.
* The AI integration has **not** been tested against the live Claude service. It was tested against a local imitation of the API.

**Contents:** [1 Original project](#1-original-project-analysis) · [2 Original architecture](#2-original-architecture) · [3 Problems](#3-problems-identified) · [4 Documentation comparison](#4-documentation-comparison) · [5 Final architecture](#5-final-architecture) · [6 Folders](#6-final-folder-structure) · [7 Removed](#7-files-removed-and-why) · [8 Created](#8-files-created) · [9 Modified](#9-files-modified) · [10 Backend](#10-backend-implementation) · [11 Frontend](#11-frontend-implementation) · [12 Database](#12-database-architecture) · [13 Security](#13-authentication-and-security) · [14 Chatbot](#14-ai-chatbot-architecture) · [15 API](#15-api-endpoints) · [16 Dependencies](#16-dependencies) · [17 Environment](#17-environment-variables-and-setup) · [18 Frontend](#18-running-the-frontend) · [19 Backend](#19-running-the-backend) · [20 Database](#20-database-setup) · [21 AI setup](#21-configuring-the-chatbot) · [22 Testing](#22-testing-and-results) · [23 Limitations](#23-known-limitations-and-incomplete-items) · [24 Deployment](#24-deployment) · [25 Future](#25-future-improvements)

---

## 1. Original project analysis

The repository held a one-page React form for training records plus a small Spring Boot API with four endpoints.

Later prototypes of the module, kept outside this repository, contained the newest work: sign-in and an approval workflow. An existing development database had been created by a backend newer than any available source code, which is how the review fields (`approval_status`, `admin_remarks`) were recovered.

This upgrade started from commit `bde05f3` (upload hardening). The full audit is in [docs/PHASE0_AUDIT.md](docs/PHASE0_AUDIT.md).

## 2. Original architecture

```text
Browser ── one React page ──fetch──▶ TrainingRecordController ──▶ TrainingRecordService ──▶ JPA ──▶ PostgreSQL
                                     (also called the repository directly)        schema changed by ddl-auto=update
```

Frontend and backend shared one root folder. There was no authentication, no migrations and one context-load test.

## 3. Problems identified

| Area | Problem | Resolution |
|---|---|---|
| Security | No authentication or authorization | JWT sign-in, roles, ownership checks |
| Security | Configuration secrets were not handled safely | Environment variables only; `.env` is ignored |
| Bug | File path saved into `file_type`, so downloads always failed (at `eb4719b`; fixed upstream in `bde05f3`) | Migration repairs old rows |
| Bug | "Delete" only removed the card on screen | Real delete endpoint |
| Bug | Code could not insert into the newer database schema (status values and `NOT NULL` columns) | Schema and entities aligned by migrations |
| Design | Typing any module or department name created a new row | Managed catalog with IDs |
| Design | Controller used repositories; entities returned as JSON | Service layer and DTOs |
| Quality | Lint failed with 44 errors (at `eb4719b`) | Passes |
| UI | One long page, links to a real government portal, FAQ about features that did not exist | Multi-page app, accurate content |

## 4. Documentation comparison

**No SRS, project report or ER diagram was found.** Requirements came from the README history, the newest frontend prototype and the existing database schema.

| Requirement | Status now |
|---|---|
| Submit training records and certificates | Done |
| Track status: Completed, In Progress, Under Review, Expired | Done, plus Rejected |
| Reporting officer views profiles and verifies certificates | Done |
| Training module management, department organisation | Done |
| Search, filter, grid and table views | Done (server-side search, sort, paging) |
| Record deletion | Done |
| Authentication and role-based access | Done |
| Self-registration with approval (newest prototype) | Done |
| Dashboard analytics, AI chatbot (this upgrade) | Done; live AI untested |
| Job roles, skill profiles, required skill levels (skills upgrade) | Done. Gap scores added later (API and assistant); no gap screens or recommendations yet |
| Mandatory training, enrollment, completion figures (assignment upgrade) | Done |
| Leave, attendance, performance (listed as "future") | Not built: outside this module |

### Ambiguities and the decisions taken (all reversible)

| Question | Decision | Reason |
|---|---|---|
| Two different status vocabularies | Store progress (`IN_PROGRESS`/`COMPLETED`) and verdict (`WAITING`/`APPROVED`/`INVALID`); **derive** the five labels | One source of truth; labels cannot drift |
| What makes a record "Expired"? | Optional *Valid until* date | The README lists the status but no rule |
| Is a certificate a separate table? | No | The README lists certificate fields as part of a record (one-to-one) |
| Instructor and training type | Own reference tables | Consistent names, filtering, reporting |
| Who is a reporting officer? | Role `ADMIN`, organisation-wide | No reporting hierarchy is documented |
| Can officers create or delete other people's records? | No | Employees submit, officers review |
| Can records be edited during review? | No (only in progress or rejected) | An officer must approve exactly what they saw |
| Can an officer approve their own record? | No | Separation of duties |
| Can an owner delete an approved record? | No (changed in the assignment upgrade) | Approved certificates are evidence for skills and compliance |
| Government branding | Kept the emblem; removed NIC and ministry badges, official-portal links and claims | A portfolio copy should not pose as an official portal |

## 5. Final architecture

```mermaid
flowchart LR
    B[Browser<br/>React SPA] -->|HTTPS, JSON, Bearer token| W[nginx or Vite dev proxy]
    W -->|/api| S[Spring Security<br/>token check]
    S --> C[Controllers]
    C --> V[Services<br/>business rules and permissions]
    V --> R[Repositories] --> P[(PostgreSQL)]
    V --> F[(Certificate files)]
    C --> A[Assistant service] --> T[Read-only tools] --> V
    A -.optional.-> L[Claude API]
```

**Layers, in one sentence each**

* **Controller:** translates HTTP to Java and back; no business rules.
* **Service:** the rules ("only the owner may edit") and the transaction boundary.
* **Repository:** database queries.
* **Entity:** a table as a Java class. **DTO:** the shape the API accepts or returns.

DTOs matter because returning entities would leak fields such as `passwordHash` and tie the API to the table design.

## 6. Final folder structure

```text
.
├── backend/
│   ├── pom.xml, mvnw, Dockerfile
│   └── src/
│       ├── main/java/com/MyNicProject/hrms/
│       │   ├── controller/   HTTP endpoints
│       │   ├── service/      business rules, file storage
│       │   ├── repository/   queries and search specifications
│       │   ├── entity/       tables and enums
│       │   ├── dto/          request and response records
│       │   ├── security/     tokens, filter chain, rate limiter
│       │   ├── config/       settings, bootstrap, demo data, logging
│       │   ├── exception/    one error format
│       │   └── ai/           assistant, providers, tool/
│       ├── main/resources/   application*.properties, db/migration/
│       └── test/             integration tests
├── frontend/
│   ├── Dockerfile, nginx.conf, vite.config.js
│   └── src/
│       ├── api/         the only code that calls the backend
│       ├── context/     signed-in user, notifications
│       ├── hooks/       useAsync, useDebouncedValue
│       ├── layouts/     app shell, sign-in layout
│       ├── pages/       one component per route
│       ├── features/    assistant, records, catalog, employees
│       ├── components/  reusable UI and charts
│       ├── utils/       formatting, validation, constants
│       ├── styles/      design tokens
│       └── test/
├── docs/PHASE0_AUDIT.md
├── scripts/run-backend.sh
├── .github/workflows/ci.yml
├── docker-compose.yml, .env.example
└── README.md, PROJECT_IMPLEMENTATION_REPORT.md
```

The frontend stays in JavaScript: converting to TypeScript was not needed to meet the requirements.

## 7. Files removed, and why

| Removed | Reason |
|---|---|
| `components/JsonPreview.jsx` | Debug panel showing raw form data |
| `data/trainingData.json` | Mock data; the app uses the API |
| `components/{Header,Hero,Footer,FaqAccordion,BackToTop,TrainingForm,TrainingCards}.jsx`, `pages/Home.jsx`, `services/trainingService.js` | Replaced by the new interface |
| `assets/` (`hero.png`, `react.svg`, `vite.svg`, `meity_logo.svg`, `nic_logo.svg`, two Tripura logos), `public/icons.svg`, `public/tripura_logo.png` | Unused after the redesign; about 2 MB. A smaller `emblem.png` replaces the logo |
| `App.css`, `src/index.css` | Empty, or replaced by `styles/index.css` |
| `config/CorsConfig.java` | CORS is configured in `SecurityConfig` |
| Old `TrainingRecordService`, `TrainingRecordController`, `HrmsApplicationTests`, `application-test.properties` | Rewritten (same class names for the first two) with new tests |
| Uploaded certificate files | Runtime data does not belong in Git |
| `node_modules/`, `target/`, `dist/`, `.DS_Store`, empty folders | Generated; recreated by builds |

### Outside version control

Older copies and archives of the project that sat in the working folder, and a tool-generated `.github/modernize` folder, were removed. None of them were part of this repository.

## 8. Files created

* **Backend:** all packages in section 6 that did not exist (`dto`, `security`, `exception`, `ai`, most of `config`), new entities `TrainingType`, `Instructor` and status enums, new repositories and services, six controllers, three SQL migrations, `application-prod.properties`, seven test files.
* **Frontend:** everything under `src/api`, `context`, `hooks`, `layouts`, `pages`, `features`, `components`, `utils`, `styles`, `test`; `Dockerfile`, `nginx.conf`, `.env.example`, `public/emblem.png`.
* **Root:** `docker-compose.yml`, `.github/workflows/ci.yml`, `scripts/run-backend.sh`, `docs/PHASE0_AUDIT.md`, this report.

`git status` lists every file.

## 9. Files modified

Most were also moved into `backend/` or `frontend/`.

| File | Main change |
|---|---|
| `backend/pom.xml` | Spring Boot 4.0.6 → 4.0.10, new dependencies |
| `backend/Dockerfile`, `.dockerignore` | Runs as a non-root user |
| `application.properties` | Environment-driven; Flyway; Hibernate only validates |
| `HrmsApplication.java`, four entities, four repositories | New model and queries |
| `frontend/package.json`, lock file, `vite.config.js`, `eslint.config.js`, `index.html`, `favicon.svg` | Router, tests, dev proxy, branding |
| `App.jsx`, `main.jsx` | Routing and providers |
| `.gitignore`, `.gitattributes`, `.env.example`, `README.md` | New layout and settings |

## 10. Backend implementation

**Validation in two places.** Annotations on DTOs check shape (`@NotBlank`, `@Size`); services check meaning (issue date not in the future, certificate number unique).

**One error format.** `GlobalExceptionHandler` returns RFC 9457 problem details: `{"title", "status", "detail", "errors"}`. Unexpected errors are logged and return a generic message.

| Status | Meaning here |
|---|---|
| 400 | Invalid input |
| 401 | Not signed in, or the session ended |
| 403 | Signed in but not allowed |
| 404 | Missing, **or someone else's record** (so IDs cannot be probed) |
| 409 | Duplicate, item in use, wrong workflow state, or edited by someone else |
| 413 / 429 | File too large / too many requests |

**Transactions.** A service method either fully succeeds or leaves nothing behind. Files are not part of a database transaction, so `CertificateStorage` removes a newly saved file if the transaction rolls back, and deletes an old file only after commit.

**Two kinds of stale data.** `TrainingRecord.version` makes simultaneous updates fail with 409 instead of silently overwriting. A review must also quote the version the officer was looking at, so a certificate replaced after the page was opened cannot be approved unseen.

**Time zone.** "Today" comes from the configured organisation zone (`APP_TIME_ZONE`, India by default), not from wherever the server runs.

**Skills.** An employee has a *job role* (their job, separate from the login role). Requirements attach a level (1–5) and an importance to a job role, a department or both; training modules list the levels they teach. `SkillProfileCalculator` is plain Java that combines these:

* where several requirements apply, the highest level and importance win;
* the current level is the higher of the officer-verified level and the best level from approved, unexpired training;
* self-ratings are shown but never counted.

The current level is derived each time, so it cannot go stale. Changing what a module teaches therefore also changes what earlier certificates count for.

**Skill gaps.** `SkillGapCalculator` is plain arithmetic on the profile above; no AI model is involved.

```text
gap       = max(0, required level − current level)
gap score = Σ(gap × importance) ÷ Σ(required level × importance) × 100
coverage  = required skills with a verified level or approved training ÷ required skills × 100
```

Example (invented): Financial Rules needs 4, has 2, importance 3; Public Procurement needs 3, has 3, importance 2; Cyber Security needs 2, has 0, importance 2. Score = (6 + 0 + 4) ÷ (12 + 6 + 4) = **45.5%**. Zero means every requirement is met.

* Each skill says what its level rests on: verified, training, self-rated only, or unassessed. The last two count as level 0, so low coverage means a high score may reflect missing assessments.
* A level above the requirement never offsets another gap.
* A department's score is the average of its employees' scores, so each person counts equally. People with nothing required of them are counted separately.
* Organisation figures cover active employees and those without a login. They load everything once and compute in memory.
* A test compares the totals with the same rule written separately in SQL.

**Prerequisites.** An officer can say which courses are advised before another. This is advice for people and for later recommendations: it never blocks enrollment or mandatory training.

* `PrerequisiteGraph` refuses a change that would form a loop, however long, because none of those courses could then be started.
* Two officers saving at the same moment could each pass that check and together form a loop. Each change therefore locks the table until it is saved; reading continues. A test fails if the lock is removed.
* A new inactive course cannot be added to a list; one already listed stays and is marked inactive.
* A course that another one requires cannot be deleted.

**Assignments.** A *mandatory training rule* names a module and optionally a department and job role (neither means everyone). An *enrollment* assigns one person. `TrainingPlanCalculator` produces one line per person and module:

* the earliest due date from any source; a rule’s days count from its start date, or from when the employee was added if later;
* status in this order: completed (approved, unexpired certificate), under review, overdue, correction needed, in progress, not started.

Rules are evaluated when read, so new joiners are covered without any extra step. Completion figures count active employees and those without a login: completed assignments over all assignments, and the share of people who finished all their mandatory modules.

**One unfinished record.** A person can repeat a course, but not start a second record while one is unapproved. A partial unique index also stops two simultaneous submissions where existing data allows the index.

**Search.** `TrainingRecordSpecifications` builds the `WHERE` clause from whichever filters are present. Only listed sort fields are accepted, page size is capped at 100, and `%` and `_` typed by a user are treated as ordinary characters.

**N+1 queries** are avoided with `@EntityGraph`, which loads a record's employee, module and instructor in the same query.

**Logging.** One line per API request with a request ID; sign-in failures and account or review actions are logged. Passwords, tokens and request bodies are not.

## 11. Frontend implementation

| Route | Page | Who |
|---|---|---|
| `/login`, `/register` | Sign in, self-registration | Everyone |
| `/` | Dashboard | Signed in |
| `/records`, `/records/new`, `/records/:id`, `/records/:id/edit` | List, create, detail, edit | Signed in (own data for employees) |
| `/catalog`, `/help`, `/profile` | Reference data, help, password | Signed in (catalog editing: officers) |
| `/skills` | Own skill profile and self-rating | Signed in |
| `/training` | Own training plan and enrollment | Signed in |
| `/review`, `/employees`, `/employees/:id`, `/requirements`, `/assignments` | Review queue, directory, skill verification, requirements, rules and compliance | Officers |

* **`api/client.js`** adds the token, converts errors to one `ApiError` type and signals an ended session.
* **`useAsync`** gives every screen the same loading, error and retry behaviour and cancels outdated requests, so a slow old search cannot overwrite a newer one.
* **Filters live in the URL**, so a filtered list can be bookmarked.
* **Route guards only hide screens.** The server is what enforces access; anyone can edit JavaScript in their own browser.
* **Accessibility:** labelled fields with linked error text, keyboard-friendly native dialogs, a skip link, status shown by icon and text as well as colour, reduced-motion support. No formal accessibility audit was run.
* **Charts** (donut, trend line, bars) are hand-written SVG and CSS, so no chart library is needed. Every value is printed, and status legends link to the filtered list.
* **Motion and interaction** use CSS only: staggered entrances, counting numbers, animated charts, hover effects, a record progress tracker, a password reveal and strength meter, and **quick search** (`Ctrl`/`⌘` + `K`). People who ask their system for reduced motion get a still interface. There is no animation library, and the script is about 105 KB compressed.

## 12. Database architecture

```mermaid
erDiagram
    DEPARTMENT ||--o{ EMPLOYEE : "has"
    EMPLOYEE ||--o{ TRAINING_RECORD : "owns"
    EMPLOYEE |o--o{ TRAINING_RECORD : "reviews"
    TRAINING_TYPE ||--o{ TRAINING_MODULE : "classifies"
    TRAINING_MODULE ||--o{ TRAINING_RECORD : "is taken in"
    INSTRUCTOR |o--o{ TRAINING_RECORD : "teaches"
    TRAINING_MODULE ||--o{ MANDATORY_TRAINING : "is required by"
    DEPARTMENT |o--o{ MANDATORY_TRAINING : "targets"
    JOB_ROLE |o--o{ MANDATORY_TRAINING : "targets"
    EMPLOYEE ||--o{ ENROLLMENT : "is enrolled"
    TRAINING_MODULE ||--o{ ENROLLMENT : "has"

    MANDATORY_TRAINING {
        bigint rule_id PK
        bigint module_id FK
        bigint department_id FK
        bigint job_role_id FK
        int due_within_days
        date start_date
    }
    ENROLLMENT {
        bigint enrollment_id PK
        string employee_id FK
        bigint module_id FK
        date due_date
        string assigned_by FK
    }
    JOB_ROLE |o--o{ EMPLOYEE : "describes"
    JOB_ROLE |o--o{ SKILL_REQUIREMENT : "needs"
    DEPARTMENT |o--o{ SKILL_REQUIREMENT : "needs"
    SKILL ||--o{ SKILL_REQUIREMENT : "is required"
    SKILL ||--o{ MODULE_SKILL : "is taught"
    TRAINING_MODULE ||--o{ MODULE_SKILL : "teaches"
    TRAINING_MODULE ||--o{ MODULE_PREREQUISITE : "requires"
    TRAINING_MODULE ||--o{ MODULE_PREREQUISITE : "is required by"
    SKILL ||--o{ EMPLOYEE_SKILL : "is rated"
    EMPLOYEE ||--o{ EMPLOYEE_SKILL : "has"

    SKILL_REQUIREMENT {
        bigint requirement_id PK
        bigint skill_id FK
        bigint department_id FK
        bigint job_role_id FK
        int required_level
        int importance
    }
    MODULE_SKILL {
        bigint module_id FK
        bigint skill_id FK
        int level_taught
    }
    EMPLOYEE_SKILL {
        string employee_id FK
        bigint skill_id FK
        int self_level
        int verified_level
        string verified_by FK
    }

    DEPARTMENT {
        bigint department_id PK
        string department_name UK
    }
    EMPLOYEE {
        string employee_id PK
        string employee_name
        bigint department_id FK
        string password_hash
        string role
        string account_status
        int token_version
    }
    TRAINING_TYPE {
        bigint type_id PK
        string type_name UK
    }
    TRAINING_MODULE {
        bigint module_id PK
        string module_name
        bigint type_id FK
        boolean active
    }
    INSTRUCTOR {
        bigint instructor_id PK
        string instructor_name UK
        string organization
        boolean active
    }
    TRAINING_RECORD {
        bigint record_id PK
        string employee_id FK
        bigint module_id FK
        bigint instructor_id FK
        string status
        string approval_status
        date issue_date
        date expiry_date
        string certificate_number UK
        string file_path
        string reviewed_by FK
        bigint version
    }
```

* **Integrity** is enforced by foreign keys, `NOT NULL`, `CHECK` constraints on every status and role, and unique indexes (case-insensitive names where existing data allows).
* **Indexes** cover the columns used to join and filter.
* **Normalisation:** a module's type is stored once, on the module, instead of being typed on every submission.

### Migrations

| Script | Does |
|---|---|
| `V1__legacy_baseline` | Creates the original tables, or adds missing legacy columns. No-op on a database created by the latest prototype |
| `V2__normalise_and_harden` | New tables and columns, copies free text into them, repairs known bad values, adds constraints |
| `V3__reference_data` | Adds the departments, types and modules from the original drop-downs, if missing |
| `V4__skills` | Job roles, skills, requirements, module skills and employee ratings. Adds only |
| `V5__training_assignments` | Mandatory training rules, enrollments, one open record per module. Adds only |
| `V6__module_prerequisites` | Which courses are advised before which. Adds only |

The strategy is **expand, then contract**. This release only expands: `training_module.training_type`, `training_record.instructor_name` and `employee.can_login` are kept (now optional) so nothing is lost. A later migration can drop them once the data has been checked.

V2 changes some **values**: free-text statuses are mapped to the new ones (an unknown status becomes *In progress* with the original noted in the review remarks), blank certificate numbers become empty, and file paths stored in the wrong column are moved.

Never edit a migration that has already run; add a new numbered script instead. Flyway rejects changed scripts.

## 13. Authentication and security

```mermaid
sequenceDiagram
    participant U as Browser
    participant A as API
    participant D as Database
    U->>A: POST /api/auth/login
    A->>D: find employee
    A->>A: BCrypt check, account must be ACTIVE
    A-->>U: signed token (8 hours)
    U->>A: request with Authorization header
    A->>A: verify signature and expiry
    A->>D: re-read account, role, token version
    A-->>U: data allowed for this person
```

| Control | How |
|---|---|
| Passwords | BCrypt, cost 12, 8–72 bytes; older hashes still work |
| Tokens | HMAC-SHA256 JWT with Spring Security's own support. Role is **not** trusted from the token |
| Revocation | Disabling an account or changing a password bumps `token_version`, ending sessions at once |
| Authorization | URL rules, `@PreAuthorize`, and ownership checks inside services |
| Registration | New accounts cannot sign in until approved. An ID already in the system cannot be registered, except to retry a rejected request; an officer sets up those logins |
| Enumeration | Same sign-in error and timing for unknown ID and wrong password |
| Rate limits | Sign-in (per address, per address and account, and a higher account-wide cap), registration, password change, chat (per minute and per day) |
| Files | Type decided by file content, random names, path confined to the upload folder, download requires permission |
| Injection | Parameterised queries only; React escapes all output |
| CSRF | Not applicable: the token is sent in a header, never as a cookie |
| CORS and headers | One configured origin; CSP, `nosniff`, frame blocking, no referrer |
| Secrets | Environment variables only; production refuses to start without `JWT_SECRET` |

**Why re-read the database on each request?** A plain JWT stays valid until it expires, even if the person is disabled. One lookup by primary key buys immediate revocation.

**Trade-off: token in `sessionStorage`.** Script injected into the page could read it. The mitigations are React's escaping, a Content Security Policy and a short lifetime. `HttpOnly` cookies would prevent reading but require CSRF protection.

## 14. AI chatbot architecture

```mermaid
sequenceDiagram
    participant U as Chat window
    participant S as AssistantService
    participant M as AiProvider (Claude)
    participant T as ToolSession (bound to user)
    participant H as HRMS services
    U->>S: message + recent history
    S->>M: instructions, question, tool list for this role
    M->>S: "call search_training_records"
    S->>T: run tool
    T->>H: same permission-checked service the pages use
    H-->>T: only permitted rows
    T-->>M: trimmed result
    M-->>U: answer in plain text
```

This pattern is called **tool use** (or function calling): the model never touches the database. It can only ask for one of these read-only functions:

| Tool | Returns | Role |
|---|---|---|
| `get_training_summary` | Counts by status | Both, scoped |
| `search_training_records` | Up to 25 records | Both, scoped |
| `get_training_record` | One record | Both, scoped |
| `list_training_modules` | Modules, types, descriptions and advised order | Both |
| `list_reference_data` | Departments, types, instructor names | Both |
| `search_employees` | Directory entries | Officers only |
| `get_help` | How-to steps | Both |
| `get_skill_gaps` | One person's gaps, score and coverage | Own; officers anyone |
| `get_training_plan` | Assigned courses and status | Own; officers anyone |
| `get_organisation_skill_gaps` | Scores by department, gap points by skill | Officers only |
| `get_training_compliance` | Completion by module and department | Officers only |
| `list_skill_requirements` | Required levels | Officers only |

**Safety design**

* The user's identity is fixed in `ToolSession` by the server. Nothing the model says can change it.
* Administrator tools are not offered to employees **and** are refused if requested anyway.
* No SQL, no write operations.
* The skill, plan and organisation tools return no employee names, and every score and percentage is calculated in Java, so the model never has to. The system prompt and the record and directory tools still send names to the provider.
* Passwords, file paths, remarks, certificate numbers and instructor emails are never given to the model. Leaving remarks out also removes an easy route for **prompt injection** (hostile text in data).
* Conversation history comes from the browser and is treated as untrusted. Forging it grants nothing.
* Replies are displayed as text, never as HTML.
* Limits: 20 messages a minute and 100 in 24 hours, 2,000 characters per message, 20 history turns of up to 4,000 characters, only the newest 12,000 characters of history passed on, 5 tool rounds and a timeout. Token use is logged without message text.

**Configurable provider.** `AiProvider` is an interface with two implementations: `AnthropicAiProvider` (official Java SDK) and `OfflineAiProvider` (keyword matching). The model is a setting. Another vendor means one new class and one line in `AiProviderConfig`; only Claude is implemented.

**Failure behaviour.** If the provider errors or times out, the offline provider answers and the chat shows a notice. The offline provider says when it cannot answer a question instead of listing unrelated data. If no key is set, the window says "Basic mode: no AI model connected".

**Context.** The browser sends recent turns with each question; the server stores no conversations. Signing out clears them.

## 15. API endpoints

Run with `API_DOCS_ENABLED=true` for interactive documentation at `/swagger-ui.html`.

| Method and path | Purpose | Access |
|---|---|---|
| `POST /api/auth/login` | Sign in | Public |
| `POST /api/auth/register` | Request an account | Public |
| `GET /api/public/departments` | Department names for registration | Public |
| `GET /api/auth/me` | Current user | Signed in |
| `POST /api/auth/change-password` | Change password, returns a new token | Signed in |
| `GET /api/dashboard` | Summary numbers | Signed in, scoped |
| `GET /api/training-records` | Search: `q, status, moduleId, departmentId, typeId, instructorId, employeeId, hasCertificate, page, size, sort, direction` | Signed in, scoped |
| `GET /api/training-records/{id}` | One record | Owner or officer |
| `POST /api/training-records` | Create (multipart `data`, `certificateFile`) | Signed in, for self |
| `PUT /api/training-records/{id}` | Edit while in progress or rejected | Owner |
| `POST /api/training-records/{id}/certificate` | Submit or replace certificate | Owner |
| `GET /api/training-records/{id}/certificate` | Download | Owner or officer |
| `POST /api/training-records/{id}/review` | `decision` (`APPROVED` or `INVALID`), `remarks`, and the record’s `version` | Officer, not own |
| `DELETE /api/training-records/{id}` | Delete an unapproved record and its file | Owner |
| `GET /api/employees` | Search directory | Officer |
| `GET /api/employees/{id}` | Profile | Officer or self |
| `POST /api/employees`, `PUT /api/employees/{id}` | Add, edit | Officer |
| `POST /api/employees/{id}/approve`, `/reject`, `/disable` | Account decisions | Officer, not self |
| `PUT /api/employees/{id}/account` | Set password and role | Officer, not self |
| `GET /api/{departments,training-types,instructors,training-modules}` | Lists | Signed in |
| `POST`, `PUT /{id}`, `DELETE /{id}` on those four | Manage catalog | Officer |
| `GET /api/job-roles`, `GET /api/skills` | Lists | Signed in |
| `POST`, `PUT /{id}`, `DELETE /{id}` on job roles and skills | Manage them | Officer |
| `GET`, `POST /api/skill-requirements`; `PUT`, `DELETE /{id}` | Required levels | Officer |
| `GET /api/employees/{id}/skill-gaps` | Gap score, coverage and each gap explained | Officer or self |
| `GET /api/skill-gaps` | Departments, skills and people ranked (optional `departmentId`, `jobRoleId`) | Officer |
| `GET /api/training-modules/{id}/skills` | Skills a module teaches | Signed in |
| `PUT /api/training-modules/{id}/skills` | Replace that list | Officer |
| `GET /api/training-modules/{id}/prerequisites` | Courses advised first | Signed in |
| `PUT /api/training-modules/{id}/prerequisites` | Replace that list (`moduleIds`, at most 10) | Officer |
| `GET /api/employees/{id}/skills` | Skill profile | Officer or self |
| `PUT /api/employees/{id}/skills/{skillId}/self` | Self-rating (`level`, null clears) | Self |
| `PUT /api/employees/{id}/skills/{skillId}/verified` | Verified level | Officer, not own |
| `GET`, `POST /api/mandatory-training`; `PUT`, `DELETE /{id}` | Mandatory training rules | Officer |
| `GET /api/employees/{id}/training-plan` | Assigned courses and status | Officer or self |
| `POST /api/enrollments` | Enroll (`moduleId`, optional `employeeId`, `dueDate`) | Self; officer for anyone |
| `DELETE /api/enrollments/{id}` | Cancel | Officer; self for own choice |
| `GET /api/training-compliance` | Completion figures and overdue list | Officer |
| `GET /api/assistant/status`, `POST /api/assistant/chat` | Assistant | Signed in |
| `GET /actuator/health` | Health check | Public |

The old `/api/certificates/*` endpoints were **replaced**; clients of the old API will not work.

## 16. Dependencies

| | Added | Why |
|---|---|---|
| Backend | `starter-validation` | Input validation |
| | `starter-security`, `starter-security-oauth2-resource-server` | Authentication and JWT |
| | `starter-flyway`, `flyway-database-postgresql` | Migrations |
| | `starter-actuator` | Health endpoint |
| | `springdoc-openapi-starter-webmvc-ui` 3.0.3 | API documentation |
| | `anthropic-java` 3.14.0 | Claude SDK |
| Backend tests | `starter-security-test`, `embedded-postgres` (+ ARM binaries) | Tests on real PostgreSQL |
| Frontend | `react-router-dom` | Pages and URLs |
| Frontend tests | `vitest`, `jsdom`, Testing Library (`react`, `dom`, `user-event`, `jest-dom`) | Tests |

| Removed | Why |
|---|---|
| `h2` | Tests now use real PostgreSQL, which migrations require |
| `starter-data-jpa-test` | Unused |
| `framer-motion` | Animations removed |
| `@types/react`, `@types/react-dom` | No TypeScript |

Lombok is kept (now actually used). `npm audit fix` resolved all reported frontend advisories; `npm audit` reports 0 after it. No equivalent vulnerability scan was run on the Java dependencies.

## 17. Environment variables and setup

| Variable | Default | Notes |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/hrms` | |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / empty | |
| `JWT_SECRET` | random per start | 32+ characters; required in `prod` |
| `JWT_TTL` | `8h` | Token lifetime |
| `FRONTEND_ORIGIN` | `http://localhost:5173` | Comma-separate several |
| `APP_TIME_ZONE` | `Asia/Kolkata` | Decides what "today" is |
| `FILE_UPLOAD_DIR` | `uploads/certificates` | Relative to the working folder |
| `ADMIN_BOOTSTRAP_ID`, `_NAME`, `_PASSWORD` | empty | First administrator |
| `AI_PROVIDER` | `auto` | `auto`, `anthropic`, `offline` |
| `AI_API_KEY` | empty | Server only |
| `AI_MODEL` | `claude-opus-5-5` | |
| `AI_EFFORT` | `medium` | Empty if the model has no effort setting |
| `AI_DAILY_LIMIT` | `100` | Messages per user in 24 hours |
| `AI_BASE_URL`, `AI_TIMEOUT` | empty, `60s` | |
| `SPRING_PROFILES_ACTIVE` | none | `prod` or `demo` |
| `DEMO_PASSWORD` | empty | `demo` profile only |
| `API_DOCS_ENABLED` | `false` | |
| `PORT` | `8080` | |
| `LOGIN_LIMIT_PER_MINUTE` | `30` | Per address |
| `FORWARD_HEADERS_STRATEGY` | `none` | `native` behind a trusted proxy |
| `WEB_PORT` | `8081` | Docker Compose |
| `PUBLIC_ORIGIN` | localhost on `WEB_PORT` | Docker Compose, public address |
| `VITE_API_BASE_URL` | empty (same origin) | Frontend build time |
| `API_PROXY_TARGET` | `http://localhost:8080` | Frontend dev server |

Spring Boot does not read `.env` by itself. `scripts/run-backend.sh` and Docker Compose do.

## 18. Running the frontend

```bash
cd frontend
npm ci
npm run dev        # http://localhost:5173, forwards /api to the backend
npm run build      # production files in dist/
npm run lint && npm test
```

## 19. Running the backend

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
./scripts/run-backend.sh
# or, from backend/, with variables already exported:
./mvnw spring-boot:run
./mvnw verify      # tests
```

Use the wrapper `./mvnw` with JDK 21: a system-wide `mvn` may pick up a different Java version.

## 20. Database setup

**New database:** `createuser --pwprompt hrms_user`, `createdb --owner hrms_user hrms`, start the backend.

**Existing database** from an earlier prototype:

1. Set `DB_USERNAME` to the owner of the existing tables, because the upgrade alters them.
2. Make sure you can sign in as an existing administrator, and change the password if it was ever a default or shared one. The README explains how to recover access.
3. Take a backup, then start the backend:

```bash
pg_dump -h localhost -d hrms -Fc -f hrms-before-upgrade.dump
```

**Rollback** (before real new data exists): `createdb hrms_restored && pg_restore -d hrms_restored --no-owner <dump>`, then point `DB_URL` at it.

The tests use their own temporary PostgreSQL and never touch other databases.

## 21. Configuring the chatbot

1. Create an API key in the Anthropic Console.
2. In `.env`: `AI_API_KEY=...` (never in frontend files or Git).
3. Optional: `AI_MODEL`. `claude-opus-5-5` is the default; a smaller model such as `claude-haiku-5-5` costs much less.
4. Restart. The log says `Assistant mode: ai (...)` and the chat header shows the model.
5. **Verify the live integration**, which has not been tested: ask the example questions as an officer and as an employee, check the numbers against the pages, and confirm an employee cannot get others' data. If you see "The AI model is unavailable", the backend log shows the HTTP status.

Set spending limits in the provider console. Before using real employee data, check that sending it to an external provider is permitted.

## 22. Testing and results

| Check | Result |
|---|---|
| Backend `./mvnw clean verify` | **105 / 105 pass** |
| Frontend `npm run lint` / `npm test` / `npm run build` | clean / **32 / 32 pass** / builds |
| Skills browser scenario | 9 / 9 steps, including on-screen levels checked against a separate database query |
| Assignment browser scenario | 9 / 9 steps, including completion figures checked against a separate database query |
| Browser scenario, production build | **20 / 20 steps**, no console errors |
| Same on Vite dev server | 20 / 20 |
| Same on Docker Compose with nginx (demo profile) | 20 / 20 |
| Docker Compose, `prod` profile | First administrator created; sign-in, directory and basic assistant work |
| Upgrade of a copy of an existing prototype database | All three migrations applied; administrator preserved |
| Phone width (320 px) | No sideways page scrolling on the pages checked |

| Backend test class | Tests | Covers |
|---|---|---|
| `AuthenticationTest` | 18 | Sign-in, registration and ID claims, revocation, lockout and rate limits, CORS, headers |
| `TrainingRecordWorkflowTest` | 14 | Workflow, one unfinished record, protected approvals, stale reviews, time zone, files, search, catalog |
| `AuthorizationTest` | 5 | Roles and ownership |
| `AssistantTest` | 5 | Example questions, data isolation, input limits |
| `AnthropicProviderTest` | 5 | Request format, tool loop, history trimming, token log, fallback, refusal (**imitation API**) |
| `AssistantDailyLimitTest` | 2 | Daily allowance, oversized history |
| `SkillTest` | 8 | Permissions, validation, overlapping requirements, which training counts, protected items |
| `SkillProfileCalculatorTest` | 3 | Combining rules, without Spring |
| `EmployeeSkillServiceTest` | 3 | Permission rules with Mockito mocks |
| `SkillGapTest` | 5 | Scores through the API, evidence and expiry, access, filters, agreement with separate SQL |
| `SkillGapCalculatorTest` | 6 | Hand-worked examples, evidence, averaging, same result in any order |
| `AssistantInsightsTest` | 5 | Skill and completion answers, refusals, no names in tool results |
| `ModulePrerequisiteTest` | 8 | Permissions, validation, loops (also from simultaneous changes), inactive courses, delete protection, advice only |
| `PrerequisiteGraphTest` | 4 | Chains, direct and long loops, replaced links, without Spring |
| `AssignmentTest` | 7 | Rules, enrollment permissions, status, compliance figures, protected items |
| `TrainingPlanCalculatorTest` | 5 | Targets, due dates, status order, expiry |
| `LegacyMigrationTest` | 2 | Upgrading both old schema generations without losing rows |

**Bugs that testing caught and that were fixed:** a dashboard query PostgreSQL rejected; sideways scrolling on phones (twice); records editable while under review (found in review); two questions the basic assistant answered wrongly; later, unrelated lists given as answers to skill and completion questions (found in the AI audit).

**Not tested:** live AI, load or performance, penetration testing, browsers other than Chrome, screen readers, and the GitHub Actions workflow (it runs only after a push). The browser script was temporary and is not part of the repository.

## 23. Known limitations and incomplete items

### Limitations of the software

* Rate limits, including the daily assistant allowance, live in memory: they reset on restart and are per server.
* Someone who knows an employee ID and uses several network addresses can still block that account’s sign-in for a few minutes.
* Registration reveals whether an ID already has an account.
* No refresh tokens, email, self-service password reset, or multi-factor authentication.
* No malware scanning of uploads. Files are on local disk, so several servers would need shared storage.
* Reviews have no history: only the latest decision is kept. There is no audit table.
* A change of department or job role does not restart a rule’s period.
* Cancelled enrollments are removed without history. Nobody is notified of assignments or due dates.
* Compliance figures are calculated in memory on each request, which suits one organisation, not a very large one.
* On older data that already repeats an unfinished record, the database index is skipped and only the application check applies.
* Catalog lists load completely and are paged in the browser.
* The basic assistant matches keywords; it does not understand follow-up questions.
* AI replies are not streamed; a slow answer shows only "thinking". With retries and several tool rounds it can exceed the proxy's 3-minute limit.
* The interface is English only and has no dark mode.
* Gap scores have no screens yet. They are computed on each request with no history, so there are no trends.
* Unassessed skills count as level 0. Coverage is reported beside the score for that reason.
* There are no course recommendations or learning roadmaps yet, and the assistant says so.
* Prerequisites have no editing screen yet, and nothing checks whether a person has met them.
* The new assistant tools have been exercised in basic mode and by permission tests, not by a live model.
* Verifications keep only the latest value. Choosing "another skill" saves it at level 1 immediately.

## 24. Deployment

**Docker Compose (one server)**

1. Install Docker; clone the repository.
2. Create `.env` with `DB_PASSWORD`, `JWT_SECRET` (`openssl rand -base64 48`) and `ADMIN_BOOTSTRAP_*`.
3. `docker compose up -d --build`
4. Put an HTTPS reverse proxy in front of `127.0.0.1:8081` and set `PUBLIC_ORIGIN=https://your-domain` in `.env`. The bundled nginx records the address of whoever connects to it, so behind a second proxy **every user shares one rate limit** until you configure nginx `real_ip` to trust that proxy. This setup was not tested.
5. After the first sign-in, remove `ADMIN_BOOTSTRAP_PASSWORD` from `.env`.
6. Back up both the database and the certificate volume regularly, and practise restoring.

**Separately:** run `java -jar backend/target/hrms-1.0.0.jar` with `SPRING_PROFILES_ACTIVE=prod`, serve `frontend/dist` from any static host, and forward `/api` to the backend.

**CI:** `.github/workflows/ci.yml` runs tests and builds on pushes to `main` and on pull requests. It does not deploy.

## 25. Future improvements

1. Verify the assistant against the live API; add streaming replies.
2. Audit table for review decisions and enrollments.
3. Email notices for approval, rejection and upcoming expiry.
4. `HttpOnly` cookie sessions with refresh tokens; optional multi-factor sign-in.
5. Object storage and malware scanning for certificates.
6. Reporting lines, so officers review only their department.
7. CSV export and richer reports.
8. Shared rate limiting (Redis or the gateway).
9. Commit the browser tests (Playwright) and run them in CI.
10. A later migration to drop the legacy columns.
