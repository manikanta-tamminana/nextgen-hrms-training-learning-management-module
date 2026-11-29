# Project Implementation Report

**NextGen HRMS – Training and Learning Management Module**
Last updated 30 November 2026

This report explains what the project was, what it is now, how each part works and why it was built that way. It began during an HRMS internship associated with NIC, Tripura State Centre; it is not an official government system. Which requirement belongs to which period is set out in [requirement traceability](docs/REQUIREMENT_TRACEABILITY.md).

**Status**

| Area | State |
|---|---|
| Backend | 189 tests pass on a throw-away PostgreSQL |
| AI service | 53 tests pass, using a local stand-in for the model API |
| Model integration | **Never run against a live model** (no API key was available) |
| Frontend | 123 tests, lint and build pass; browser checks in Chrome pass |
| Docker Compose | Checked end to end with the mock AI provider; CI repeats this on every push to `main` |
| Screens | Redesigned. **No screens** yet for recommendations, roadmaps, workforce insights, history or AI usage (section 15) |
| Production use | None. This is a portfolio project, not an official government system |

## Contents

[1](#1-project-overview) Overview · [2](#2-original-project-architecture) Original architecture · [3](#3-initial-repository-audit) Initial audit · [4](#4-problems-identified) Problems · [5](#5-existing-features-reused) Reused · [6](#6-features-added) Added · [7](#7-features-modified) Modified · [8](#8-final-architecture) Architecture · [9](#9-technology-choices-and-reasoning) Technology · [10](#10-complete-folder-structure) Folders · [11](#11-important-files-created) Created · [12](#12-important-files-modified) Changed files · [13](#13-files-removed-and-reasons) Removed · [14](#14-backend-architecture-and-module-guide) Modules · [15](#15-frontend-architecture-and-ownership-boundaries) Frontend · [16](#16-database-schema-and-relationships) Database · [17](#17-migration-history) Migrations · [18](#18-authentication-and-authorization) Authorization · [19](#19-skill-gap-calculation-formula) Skill gaps · [20](#20-training-recommendation-algorithm) Recommendations · [21](#21-learning-roadmap-generation) Roadmaps · [22](#22-ai-architecture) AI · [23](#23-llm-provider-integration) Provider · [24](#24-ai-assistant-tools-and-workflows) Assistant · [25](#25-rag-decision) RAG · [26](#26-api-endpoint-documentation) API · [27](#27-ai-evaluation-strategy-and-results) Evaluation · [28](#28-security-improvements) Security · [29](#29-testing-performed-and-results) Testing · [30](#30-environment-variables) Environment · [31](#31-local-setup) Setup · [32](#32-database-setup) Database setup · [33](#33-starting-the-frontend) Frontend start · [34](#34-starting-the-backend) Backend start · [35](#35-starting-the-ai-service) AI start · [36](#36-docker) Docker · [37](#37-deployment) Deployment · [38](#38-known-limitations) Limitations · [39](#39-future-improvements) Future · [40](#40-git-status-and-pending-changes) Git status

---

## 1. Project overview

Organisations need to know who must take which training, whether certificates are genuine, which skills are missing and what to do about it. NextGen HRMS records training, has a reporting officer verify it, compares each person's skills with what their job needs, ranks real courses against those gaps, orders them into a plan, and summarises the workforce for officers. A language model, when configured, **explains** these results and answers questions. It never decides them.

| Role | Can do |
|---|---|
| Employee | Record training and certificates, rate own skills, enroll, see own gaps, recommendations and roadmap, ask the assistant |
| Reporting officer (`ADMIN`) | Manage people and catalog; enter training records for employees; verify certificates and skills; review recommendations and roadmaps; see organisation figures and insights |

## 2. Original project architecture

```text
Browser ── one React page ──fetch──▶ TrainingRecordController ──▶ TrainingRecordService ──▶ JPA ──▶ PostgreSQL
                                     (also called the repository directly)        schema changed by ddl-auto=update
```

Frontend and backend shared one folder. There was no sign-in, no migrations and one context-load test.

## 3. Initial repository audit

The starting point was commit `bde05f3`. Later prototypes outside the repository held the newest sign-in and approval work, and an existing database had been created by a newer backend than any source available. Details: [docs/PHASE0_AUDIT.md](docs/PHASE0_AUDIT.md). The AI audit and architecture comparison: [docs/AI_ARCHITECTURE_AUDIT.md](docs/AI_ARCHITECTURE_AUDIT.md).

| Requirement source | Finding |
|---|---|
| SRS, report, ER diagram | None existed |
| README history | Records, certificates, verification, catalog, search |
| Newest prototype and database | Registration, approval, review remarks |

## 4. Problems identified

| Area | Problem | Resolution |
|---|---|---|
| Security | No authentication or authorization | JWT sign-in, roles, ownership checks |
| Security | Configuration secrets not handled safely | Environment variables only |
| Security | Certificate could be replaced between review and approval | A review must quote the record version |
| Security | A known employee ID could be claimed at registration | Refused; an officer sets up that login |
| Security | Strangers could lock someone out | Limits per address and account; the usual address is exempt from the account-wide cap |
| Privacy | Instructor emails visible to employees | Officers only |
| Privacy | Assistant sent the user's name and ID to the model provider | Removed from the instructions |
| Correctness | Downloads failed, delete only hid the card | Rebuilt |
| Correctness | "Today" depended on the server's time zone | Configured organisation zone |
| Integrity | Approved evidence could be deleted; no history of decisions | Protected; audit history added |
| Quality | Lint errors, one test | Layered code, automated tests |
| AI | Basic assistant listed unrelated data as answers; no skill or completion tools | Says when it cannot answer; new tools |
| AI | Usage limits reset on restart; no limit on a question's total time | Limits in the database; time budget |
| Dependencies | Two moderate advisories in `opentelemetry-api`, brought in by the model SDK | Version raised |

## 5. Existing features reused

| Existing piece | Reused for |
|---|---|
| `SkillProfileCalculator` (current levels) | Gaps, recommendations, roadmaps, insights |
| Skill requirements and course skills | The only source of what a job needs and a course teaches |
| `TrainingAssignmentService` | Completion figures, "approve and assign" |
| `ToolSession` permission binding | All new assistant tools |
| `AiProvider` interface | The AI service added as a third provider |
| Problem-detail errors, paging shape, version checks | All new APIs |

## 6. Features added

| Feature | Deterministic part | Model part (optional) |
|---|---|---|
| Skill-gap analysis | Scores, coverage, rankings | None |
| Course prerequisites | Advice with loop prevention | None |
| Recommendations with history and review | Ranking and rule explanation | Extra explanation |
| Learning roadmaps with progress and review | Course order, milestones, projection | Guidance text |
| Workforce metrics and saved insights | All figures and rule findings | Interpretation citing facts |
| Python AI service | Validation, grounding checks | Model requests |
| Assistant (16 tools) | Data and permissions | Wording, tool choice |
| AI usage, limits, cost estimates | All | – |
| Audit history | All | – |

## 7. Features modified

| Feature | Change |
|---|---|
| Assistant | AI service provider; time budget; limits stored in the database; modes `ai`, `mock`, `offline` |
| Basic assistant mode | Answers skill, plan, recommendation, roadmap and workforce questions; admits what it cannot do |
| Sign-in limits | Usual address exempt from the account-wide cap |
| Instructor list | No email for employees |
| Deleting courses and skills | Refused when saved history mentions them |

## 8. Final architecture

```mermaid
flowchart LR
    B[React single-page app] -->|REST + user token| N[nginx]
    N --> S[Spring Boot API<br/>permissions, rules, scores, history]
    S -->|JDBC| P[(PostgreSQL)]
    S --> F[Certificate files]
    S -->|REST + 60 s service token| A[FastAPI AI service<br/>prompts, model calls, output checks]
    A -->|HTTPS| M[Claude API]
    S -. optional direct mode for chat .-> M
```

**The rule that shapes everything:** Spring Boot owns data, permissions, calculations and storage. The AI service holds no data and cannot reach the database. If it is down, only model-written text is missing.

| Option considered | Decision |
|---|---|
| A: Spring Boot calls the model itself | Simpler. Kept as an optional mode for the chat, not the main design: validation, prompts and evaluation are easier to manage apart |
| B: Python service reads HRMS data and ranks | Rejected: permissions and rules would exist in two languages |
| C: hybrid (chosen) | One owner of data and rules; AI work isolated and testable without a database |

Cost of C: a second language and deployment, and a request format that must match. Shared files in `ai-service/contracts/` are checked by both test suites.

## 9. Technology choices and reasoning

| Technology | Why | Instead of |
|---|---|---|
| Java 21, Spring Boot 4 | Existing backend; mature security and transactions | Rewriting |
| PostgreSQL, Flyway | Existing database; versioned, repeatable upgrades | Hibernate auto-update |
| React, Vite, Tailwind | Existing frontend | – |
| Python 3.12+, FastAPI | Strong validation and AI libraries | Flask, Django |
| Pydantic | Declares request and model-output shapes | Manual checks |
| Anthropic SDK with a JSON schema | Retries, errors and structured output | Raw HTTP |
| Spring Security JWT, PyJWT | Standard signed tokens | A fixed shared password |
| uv | Locked, repeatable Python installs | Unpinned requirements |
| Java `HttpClient`, a small thread pool | One caller, little traffic | Message broker |
| **Not used:** LangChain, LangGraph | One provider; the only loop is a short tool loop | Revisit for complex workflows |
| **Not used:** vector database, embeddings | No documents (section 25) | – |

## 10. Complete folder structure

```text
backend/src/main/java/com/MyNicProject/hrms/
  controller/    HTTP endpoints
  service/       business rules and transactions
  learning/      plain-Java rules: ranking, roadmap, prerequisites, insight rules
  ai/            assistant, providers, background text jobs
  ai/remote/     client, contract records and grounding checks for the AI service
  ai/tool/       permission-bound read-only tools
  repository/    database queries
  entity/        tables as classes
  dto/           request and response shapes
  security/      tokens, current user, rate limits
  config/        settings, demo data, startup tasks
  exception/     error format
backend/src/main/resources/db/migration/    V1 … V11
backend/src/test/java/…                     tests (ai/, learning/, service/, integration)
ai-service/
  app/            main, config, security, schemas, features, grounding, errors
  app/providers/  claude, mock
  app/prompts/    versioned instructions
  contracts/      JSON agreed with the backend
  tests/
frontend/        React app and its tests
e2e/             browser checks of the running application
docs/            audits, traceability, API integration, OpenAPI file, screenshots
scripts/         run-backend.sh, run-ai-service.sh
docker-compose.yml, .env.example, .github/workflows/ci.yml
```

## 11. Important files created

**Finalisation:** migration `V11__officer_records_and_constraints.sql`; tests `ApiSurfaceTest`, `DatabaseConstraintTest`, `OfficerRecordTest`, `officer-records.test.jsx`, `contracts.test.js`; `e2e/`; `docs/REQUIREMENT_TRACEABILITY.md`, `docs/screenshots/`, `CHANGELOG.md`.

**AI and workforce work:**

| Files (Java paths under the package above) | Purpose |
|---|---|
| `service/SkillGapCalculator`, `SkillGapService`, `controller/SkillGapController` | Gap scores |
| `service/ModulePrerequisiteService`, `PrerequisiteGraph` | Prerequisites |
| `learning/RecommendationRanker`, `RoadmapPlanner`, `Prerequisites`, `InsightRules` and their data records | The deterministic engine |
| `service/LearningContextService` | Gathers one person's planning data |
| `service/RecommendationService`, `RecommendationExplanationService`, `controller/RecommendationController` | Recommendations |
| `service/RoadmapService`, `RoadmapGuidanceService`, `controller/RoadmapController` | Roadmaps |
| `service/WorkforceMetricsService`, `WorkforceInsightService`, `controller/WorkforceController` | Workforce intelligence |
| `ai/remote/*`, `ai/AiGenerationService`, `ai/AiTasks`, `ai/AiReply` | Talking to the AI service safely |
| `service/AiUsageService`, `controller/AiController` | Limits, usage, status |
| `service/AuditService`, `controller/AuditController` | History |
| `config/PendingAiRecovery`, `config/DemoCourseSeeder` | Startup tasks |
| Migrations `V6`–`V10` with entities and repositories | Storage |
| `ai-service/**`, `scripts/run-ai-service.sh` | The AI service |
| `docs/FRONTEND_API_INTEGRATION.md`, `openapi.json` | Documentation |

The earlier rebuild created the security, DTO, exception and assistant packages, migrations V1–V5, the multi-page frontend, and the Docker and CI files.

## 12. Important files modified

| File | Change in the finalisation |
|---|---|
| `TrainingRecordService`, `TrainingRecord`, `TrainingRecordRepository`, request and response records | Officer-entered records |
| `GlobalExceptionHandler` | Unstorable characters are a bad request, not a conflict |
| `RecordFormPage`, `RecordDetailPage`, `EmployeeDetailPage` | Screens for officer-entered records |
| `Sidebar`, `index.html`, `OpenApiConfig`, package descriptions | Project name |
| `frontend/nginx.conf` | Backend address re-resolved; headers on static files |

| File | Change in the AI and workforce work |
|---|---|
| `ai/AssistantService`, `AiProvider`, `AiProviderConfig`, `AnthropicAiProvider`, `OfflineAiProvider` | Usage tracking, service provider, time budget, new answers |
| `ai/tool/HrmsToolbox`, `HelpTopic` | New tools |
| `service/AuthService` | Lock-out fix, audit |
| `service/{Employee, EmployeeSkill, TrainingRecord, TrainingAssignment, ModulePrerequisite}Service` | Audit events |
| `service/{Catalog, SkillCatalog}Service` | Delete protection, instructor privacy |
| `service/SkillGapService` | Skill candidates, shared calculation input |
| `config/AppProperties`, `application.properties` | AI service, limits, prices |
| `pom.xml` | Vulnerable library version raised |
| `docker-compose.yml`, `.env.example`, `.gitignore`, `ci.yml` | AI service |
| Existing tests | Updated for new behaviour; none removed |

## 13. Files removed and reasons

**Finalisation and AI work:** none.

**Earlier rebuild:** unused components and mock data (replaced by the new interface), unused images, empty style files, the old `CorsConfig` (CORS moved to `SecurityConfig`), rewritten service, controller and test files, and generated folders. Runtime uploads do not belong in Git.

## 14. Backend architecture and module guide

```text
request → security filter → controller (shape, role) → service (rules, ownership, transaction) → repository → database
```

Common behaviour: validated requests; errors as problem details (`400` input, `401` not signed in, `403` role, `404` missing **or someone else's**, `409` conflict, `413`/`429` limits); one log line per request with a request ID and no bodies; "today" from `APP_TIME_ZONE`.

### 14.1 Accounts and employees

| | |
|---|---|
| Problem | Only real, approved staff may sign in; officers manage the directory |
| How | Register → officer approves → token. Disabling or changing a password ends sessions at once |
| Files | `AuthService`, `EmployeeService`, `security/*` |
| Screens → API | Sign in, register, profile, employees → `/api/auth/*`, `/api/employees/*` |
| Database | `employee`, `department`, `job_role` |
| AI | None |
| Security | BCrypt, rate limits, no self-approval, audit events |
| Tests | `AuthenticationTest`, `AuthorizationTest`, `AuditAndPrivacyTest` |

### 14.2 Training records and certificates

| | |
|---|---|
| Problem | Prove that training happened |
| How | In progress → certificate → under review → approved, or invalid → corrected. Labels such as *Expired* are derived. A reporting officer may enter a record for an active employee (`employeeId`); `created_by` keeps who entered it |
| Files | `TrainingRecordService`, `CertificateStorage` |
| Screens → API | Records, review queue → `/api/training-records/*` |
| Database | `training_record`; files on disk under random names |
| AI | The assistant can read records the user may see |
| Security | Type decided by file content; the owner, or any officer, may read. The owner may change a record; officers may also change records an officer entered, never ones the employee entered. An `employeeId` sent by an employee is ignored. Officers cannot review their own records; review quotes the version; approved records cannot be deleted |
| Tests | `TrainingRecordWorkflowTest`, `OfficerRecordTest` |

### 14.3 Mandatory training and enrollment

| | |
|---|---|
| Problem | Who must take what, by when, and have they |
| How | Rules by department and job role plus individual enrollments; `TrainingPlanCalculator` derives one status per person and course |
| Screens → API | My training, assignments → `/api/mandatory-training`, `/api/enrollments`, `/api/training-compliance` |
| Database | `mandatory_training`, `enrollment`; progress is never stored |
| AI | None; the assistant reports the figures |
| Security | Officers manage rules; employees enroll and cancel only their own choices |
| Tests | `AssignmentTest`, `TrainingPlanCalculatorTest` |

### 14.4 Skills and gap analysis

| | |
|---|---|
| Problem | What does each job need, and what is missing |
| How | Section 19 |
| Files | `SkillCatalogService`, `EmployeeSkillService`, `SkillProfileCalculator`, `SkillGapCalculator`, `SkillGapService` |
| Screens → API | Skills, requirements, analytics → `/api/employees/{id}/skills`, `/skill-gaps`, `/api/skill-gaps` |
| Database | `skill`, `skill_requirement`, `module_skill`, `employee_skill`; gaps are computed, not stored |
| AI | None, on purpose: scores must be reproducible and explainable |
| Security | Own data for employees; organisation figures for officers, checked at the endpoint **and** in the service |
| Tests | `SkillTest`, `SkillGapTest`, calculator tests |

### 14.5 Course prerequisites

| | |
|---|---|
| Problem | Some courses should come first |
| How | Officers list them; loops are refused, including from simultaneous changes (table lock); advice only |
| Screens → API | Course editing → `/api/training-modules/{id}/prerequisites` |
| Database | `module_prerequisite` |
| AI | Course list tool shows the advised order |
| Security | Officers write; signed-in users read |
| Tests | `ModulePrerequisiteTest`, `PrerequisiteGraphTest` |

### 14.6 Recommendations

| | |
|---|---|
| Problem | Which real course helps most |
| How | Section 20. Saved as a *run* with a snapshot; a new run supersedes the old one |
| Files | `RecommendationRanker`, `RecommendationService`, `RecommendationExplanationService` |
| Screens → API | Generate, latest, history, review |
| Database | `recommendation_run`, `recommendation_run_gap`, `recommendation`, `recommendation_skill` |
| AI | Adds text after saving; the run is complete without it |
| Security | Employee sees own, never rejected ones; officers review, never their own; version check |
| Tests | `RecommendationRankerTest`, `RecommendationTest`, evaluation |

### 14.7 Learning roadmaps

| | |
|---|---|
| Problem | In what order to learn |
| How | Section 21. Progress is read from records when viewed |
| Files | `RoadmapPlanner`, `RoadmapService`, `RoadmapGuidanceService` |
| Screens → API | Generate, latest, history, review → `/api/.../roadmaps` |
| Database | `learning_roadmap`, `roadmap_target`, `roadmap_step`, `roadmap_step_skill` |
| AI | Guidance per step and an overview |
| Security | As for recommendations |
| Tests | `RoadmapPlannerTest`, `RoadmapTest` |

### 14.8 Workforce intelligence

| | |
|---|---|
| Problem | Where should the organisation invest in training |
| How | `WorkforceMetricsService` calculates department gaps and coverage, priority skills, level distribution, course impact, skills no course can close, completion and follow-up verification. `InsightRules` turns them into fact sentences and rule findings |
| Screens → API | `/api/workforce/metrics`, `/api/workforce/insights`, `/api/skills/{id}/gaps` |
| Database | `workforce_insight` with facts and findings |
| AI | Interprets the facts; each finding must cite them |
| Security | Officers only; insight facts contain no names or IDs |
| Tests | `WorkforceTest`, `AiServiceIntegrationTest` |

"Training follow-up" counts officer verifications made after a certificate and whether they reached the taught level. It hints at effectiveness; it does not prove the course caused it.

### 14.9 Audit history

`AuditService` writes an event in the same transaction as each important change (accounts, certificates, skill verification, rules, enrollments, prerequisites, generations, reviews), into `audit_event`. The application offers no way to edit or delete events. Officers query all of them; an employee sees the history of their own records. Tests: `AuditAndPrivacyTest`.

The assistant and AI usage are described in sections 22–24.

## 15. Frontend architecture and ownership boundaries

A React app: `api/` (one client and endpoint functions), `context/`, `hooks/`, `layouts/`, `pages/`, `features/`, `components/`, `styles/`, SVG charts. Route guards only hide screens; the server enforces access. It talks to the backend only through `/api` with the user's token.

**Sign-in page:** it carries no emblem; registration, the sidebar and the loading indicator do. Its footer links to password help and registration; Contact Us, Terms of Use and About This Website say "Not available yet" (`signin.test.jsx`).

**How it was built:** the interface was redesigned in a separate work stream around supplied reference designs, then connected and checked against the real backend. It follows the references closely in layout and style; it is not a pixel-exact copy. `contracts.test.js` compares every API function with `docs/openapi.json`, and `e2e/` drives the screens in Chrome.

| Backend feature | Screen |
|---|---|
| Skill gaps | Yes |
| Course prerequisites | Yes |
| Assistant, including the "test stand-in" label | Yes |
| Instructor email hidden from employees | Yes |
| Officer-entered training records | Yes |
| Recommendations and their review | **No** |
| Learning roadmaps | **No** |
| Workforce metrics and insights | **No** |
| Record history, audit events | **No** |
| AI status and usage | **No** |

The missing screens are specified in [docs/FRONTEND_API_INTEGRATION.md](docs/FRONTEND_API_INTEGRATION.md). Until they exist, these features are reachable through the API, and saved recommendations and roadmaps can be read in the chat, which cannot create them.

## 16. Database schema and relationships

```mermaid
erDiagram
    department ||--o{ employee : has
    job_role |o--o{ employee : describes
    employee ||--o{ training_record : owns
    training_type ||--o{ training_module : classifies
    training_module ||--o{ training_record : "is taken in"
    instructor |o--o{ training_record : teaches
    training_module ||--o{ mandatory_training : "is required by"
    employee ||--o{ enrollment : "is enrolled"
    training_module ||--o{ enrollment : has
    skill ||--o{ skill_requirement : "is required"
    department |o--o{ skill_requirement : needs
    job_role |o--o{ skill_requirement : needs
    training_module ||--o{ module_skill : teaches
    skill ||--o{ module_skill : "is taught"
    employee ||--o{ employee_skill : has
    skill ||--o{ employee_skill : "is rated"
    training_module ||--o{ module_prerequisite : requires
    training_module ||--o{ module_prerequisite : "is required by"
    employee ||--o{ recommendation_run : has
    recommendation_run ||--o{ recommendation_run_gap : records
    recommendation_run ||--o{ recommendation : ranks
    training_module ||--o{ recommendation : "is suggested"
    recommendation ||--o{ recommendation_skill : closes
    employee ||--o{ learning_roadmap : follows
    learning_roadmap ||--o{ roadmap_target : aims
    learning_roadmap ||--o{ roadmap_step : orders
    training_module ||--o{ roadmap_step : uses
    roadmap_step ||--o{ roadmap_step_skill : closes
    employee ||--o{ workforce_insight : generates
    workforce_insight ||--o{ workforce_insight_fact : states
    workforce_insight ||--o{ workforce_insight_finding : concludes
    employee ||--o{ audit_event : "acts or is concerned"
    employee ||--o{ ai_call : makes
```

| Rule enforced by the database | How |
|---|---|
| One current recommendation run and roadmap per person | Partial unique index `where superseded_at is null` |
| One unfinished record per person and course | Partial unique index (skipped on old data that already repeats) |
| Certificate numbers unique ignoring case; expiry not before issue; only completed training approved | Index and checks (each skipped on old data that breaks it) |
| Statuses, sources and outcomes from fixed lists | Check constraints |
| No duplicate requirement, course skill or prerequisite | Unique indexes |
| Levels 1–5, importance 1–3, no self-prerequisite | Check constraints |
| History keeps readable names | Course and skill names are copied into runs and plans |
| Referenced courses and skills cannot vanish | Foreign keys, plus clear 409 messages |

## 17. Migration history

| Migration | Contents |
|---|---|
| V1 | Legacy baseline |
| V2 | Normalise and harden |
| V3 | Reference data |
| V4 | Skills and job roles |
| V5 | Mandatory training and enrollment |
| V6 | Course prerequisites |
| V7 | Audit events and AI usage |
| V8 | Recommendations |
| V9 | Learning roadmaps |
| V10 | Workforce insights |
| V11 | Record creator; database checks for certificate numbers, dates and fixed values |

V4–V11 only add structures; a V11 rule that old rows already break is skipped. Never edit a migration that has run; add a new one. **Recovery:** back up before upgrading; to go back, restore the backup into a new database and run the earlier version against it. Do not point an earlier backend at an upgraded database.

## 18. Authentication and authorization

```mermaid
sequenceDiagram
    participant U as Browser
    participant A as Spring Boot
    participant D as Database
    participant S as AI service
    U->>A: sign in
    A->>D: find employee, check BCrypt, must be ACTIVE
    A-->>U: token (8 hours)
    U->>A: request with token
    A->>D: re-read account, role, token version
    A->>A: role and ownership checks
    A->>S: minimal data + new service token (60 s)
    S->>S: verify signature, audience, issuer, lifetime
```

| Layer | Check |
|---|---|
| URL | Everything under `/api` needs a user except sign-in, registration and the department list |
| Endpoint | `@PreAuthorize` for officer functions; `ApiSurfaceTest` classifies all 93 operations and checks each |
| Service | Ownership; organisation services check the role again because the assistant calls them directly |
| Assistant tools | Officer tools are not offered to employees and are refused if requested |
| Service to service | Separate secret, short-lived token, no published port, refuses everything without a secret |

**Why re-read the database on each request?** A plain token stays valid until it expires. One lookup by primary key gives immediate revocation.

## 19. Skill-gap calculation formula

```text
current   = max(officer-verified level, best approved unexpired training level, 0)
gap       = max(0, required level − current)
gap score = Σ(gap × importance) ÷ Σ(required × importance) × 100
coverage  = required skills with a verified level or approved training ÷ required skills × 100
```

Levels run 1–5; importance is 1 useful, 2 important, 3 essential. Where several requirements apply, the highest level and importance win, so duplicates cannot inflate a score.

**Example (invented):** Financial Rules needs 4, has 2, importance 3; Procurement needs 3, has 3, importance 2; Cyber Security needs 2, has 0, importance 2.
Missing: `2×3 + 0 + 2×2 = 10`. Maximum: `4×3 + 3×2 + 2×2 = 22`. **Score 45.5%.**

* `0%` means all met. Higher is a larger gap.
* A surplus never offsets another gap.
* Self-ratings never count. Each level is shown as Verified, Training, Self-rated only or Unassessed.
* A department score is the average of its employees' scores. People with nothing required are counted separately.
* Unassessed counts as 0, so **always read coverage beside the score**.

## 20. Training recommendation algorithm

```text
closes(skill) = max(0, min(level taught, required) − current)
score         = Σ(closes × importance) ÷ Σ(gap × importance) × 100
```

1. Take the open gaps.
2. Keep offered courses that close something and have no valid certificate.
3. Set readiness: in progress, correction needed, ready, needs prerequisites, under review, or prerequisite unavailable. A prerequisite is met by a valid certificate or by already holding every level it teaches.
4. Order: workable now → needs prerequisites → under review → prerequisite unavailable. Within each group: more points, more essential skills, already assigned, name.
5. Keep at most 10, write a rule explanation, and report gaps no course covers ("No suitable course available").

**Example:** for the person in section 19, a course teaching Financial Rules 4 closes `2×3 = 6` of 10 points (60%); one teaching Cyber Security 3 closes `2×2 = 4` (40%); one teaching Financial Rules 3 closes `1×3 = 3` (30%). If the first is advised after the third, the order is 40%, 30%, 60%.

**Review:** `PROPOSED` → `APPROVED` or `REJECTED` (reason required). Approval may also enroll the person. Each run keeps the formula version.

**Why no machine-learned recommender?** There is no data about which courses actually helped. A formula is honest, testable and explainable.

## 21. Learning roadmap generation

1. Courses already started or awaiting review that help come first.
2. Repeatedly choose the course with the most remaining points **per course needed**, counting unmet prerequisites; add them in prerequisite order.
3. Stop when no course closes anything, or at 12 steps.
4. For each step compute the score afterwards, a milestone and an outcome.

The *projected* score assumes every step ends in an approved certificate. *Progress* and the *current* score come from records at the moment of viewing, so a plan never claims unproven completion. The method is greedy: clear and repeatable, not guaranteed to give the shortest plan.

## 22. AI architecture

| Task | AI service endpoint | Input | Output |
|---|---|---|---|
| Explain recommendations | `/v1/recommendations/explain` | Job role, gaps, ranked courses | Text per supplied course |
| Roadmap guidance | `/v1/roadmaps/narrate` | Targets and ordered steps | Text per supplied step |
| Insights | `/v1/insights/interpret` | Fact sentences with IDs | Findings citing IDs |
| Assistant | `/v1/assistant/turn` | History, question, tool list, results | Answer or tool requests |

```mermaid
sequenceDiagram
    participant U as User
    participant S as Spring Boot
    participant A as AI service
    participant M as Model
    U->>S: generate recommendations
    S->>S: calculate, rank, save (PENDING)
    S-->>U: result with rule explanations
    S->>A: minimal data (in the background)
    A->>M: instructions + data, required JSON shape
    M-->>A: answer
    A->>A: schema and grounding checks
    A-->>S: accepted text + token usage
    S->>S: check again, save (READY or FAILED)
    U->>S: read again
```

**Controls against invented or harmful output**

1. The model receives only courses already chosen by the rules.
2. The answer must match a declared schema; refusals and cut-off answers are rejected.
3. Course, step and fact identifiers must be ones that were sent.
4. Every number in the text must appear in the data sent (insights: in the facts cited); links are refused.
5. Both services check this.
6. The model cannot write data, run SQL or call anything but read-only tools.
7. Course text and chat are treated as data. The instructions say so, and the checks do not rely on the model obeying.
8. Screens receive the source: `RULES`, `AI` or `MOCK`.

**What these do not do:** they cannot prove a sentence is correct or useful, and an invented course *name* inside free text would not be detected unless it carried a new number or link. Officer review and labelling are the remaining protection. Chat answers are not number-checked; they rely on tool data and instructions.

**Data minimisation:** explanation, roadmap and insight requests carry no employee name, ID, certificate number or remarks, and the AI service refuses unknown request fields. The assistant differs: when an officer asks about records or employees, names and IDs from those tools are sent to the provider.

**When AI is unavailable**

| Situation | Result |
|---|---|
| Not configured, not ready, limit or budget reached | `UNAVAILABLE` with the reason; rule results |
| Error or timeout | `FAILED` with a safe note; can be requested again |
| Server restarted while writing | Marked failed at startup |
| Assistant | Basic mode with a notice |

## 23. LLM provider integration

| Topic | Behaviour |
|---|---|
| Provider abstraction | Java `AiProvider` (service, direct, offline); Python `Provider` (Claude, mock) |
| Model | `AI_MODEL`, default `claude-opus-5-5`; effort `AI_EFFORT` |
| Structured output | JSON schema from Pydantic models |
| Timeouts | Model 30 s; backend waits 70 s; one chat question 90 s in total |
| Retries | The SDK retries a transient error once; the backend does not repeat requests |
| Refusals | Server-side fallback requested for supporting models; otherwise handled |
| Limits | Chat 20 a minute and 100 a day; written text 30 a day per user; optional shared token budget |
| Monitoring | `ai_call`: feature, provider, model, prompt version, tokens, estimated cost, duration, outcome, request ID. **No message text** |
| Prompts | Files such as `explain_v1.md`; the version is saved with each answer |
| Mock | Fixed text that says it is not AI, labelled `MOCK` |

To go live: set `AI_SERVICE_SECRET` and `AI_API_KEY`, set your provider's prices, restart, then run the live evaluation in section 27.

## 24. AI assistant tools and workflows

```text
question → provider → model asks for a tool → Spring Boot runs it with the user's permissions → result back → answer
```

The tool loop runs **in Spring Boot**. The AI service performs one model turn at a time and returns the model's reply blocks, which go back unchanged on the next turn.

| Tool | Officers only |
|---|---|
| `get_training_summary`, `search_training_records`, `get_training_record` | No |
| `list_training_modules`, `list_reference_data`, `get_help` | No |
| `get_skill_gaps`, `get_training_plan`, `get_recommendations`, `get_learning_roadmap` (own; officers anyone) | No |
| `search_employees` | Yes |
| `get_organisation_skill_gaps`, `get_training_compliance`, `list_skill_requirements` | Yes |
| `get_workforce_statistics`, `find_employees_needing_skill` | Yes |

All tools are read-only, with at most 5 tool rounds. History sent by the browser is untrusted and trimmed to 12,000 characters.

**Basic mode** is keyword matching, not AI. It covers the documented question types and says when it cannot answer.

## 25. RAG decision

**Not implemented.** There are no approved training documents: courses have only a short description, and uploaded certificates are personal files that must never be indexed. The vector extension was also not available in the development database. Retrieval over nothing would be a demonstration, not a feature, and the application never claims to have searched documents.

**Extension point when documents exist:** an officer uploads and approves a document → the AI service extracts and splits the text → Spring Boot stores it with its course and approval state → search first with PostgreSQL full-text search → pass passages with source and page in the request → require citations and check them like course IDs. Add embeddings and `pgvector` only if they beat full-text search on the same test questions.

## 26. API endpoint documentation

* Detailed contracts with examples: [docs/FRONTEND_API_INTEGRATION.md](docs/FRONTEND_API_INTEGRATION.md)
* All 93 operations and schemas: [docs/openapi.json](docs/openapi.json); live Swagger UI with `API_DOCS_ENABLED=true`

| Area | Paths |
|---|---|
| Accounts, employees | `/api/auth/*`, `/api/employees/*` |
| Catalog | `/api/{departments, training-types, instructors, training-modules, job-roles, skills}`, course `/skills` and `/prerequisites` |
| Records | `/api/training-records/*`, including `/history` |
| Assignments | `/api/mandatory-training`, `/api/enrollments`, `/api/training-compliance`, `/training-plan` |
| Skills | `/api/skill-requirements`, `/api/employees/{id}/skills` and `/skill-gaps`, `/api/skill-gaps`, `/api/skills/{id}/gaps` |
| Recommendations | `/api/employees/{id}/recommendation-runs`, `/api/recommendation-runs/*`, `/api/recommendations/*` |
| Roadmaps | `/api/employees/{id}/roadmaps`, `/api/roadmaps/*` |
| Workforce | `/api/workforce/metrics`, `/api/workforce/insights/*` |
| AI | `/api/assistant/*`, `/api/ai/status`, `/api/ai/usage` |
| History | `/api/audit-events` |

## 27. AI evaluation strategy and results

| Question | Method | Result |
|---|---|---|
| Are scores and rankings correct? | Hand-calculated cases; organisation totals compared with separate SQL | All match |
| Repeatable? | Same data twice; course order shuffled | Identical |
| Invented courses prevented? | Stand-in returns unknown IDs | Rejected |
| Invented figures and links? | Stand-in returns them | Rejected; tests fail if the check is switched off |
| Unsafe plans? | 3,000 random cases | No inactive or completed course, no repeats, advised courses first, score never rises |
| Prompt injection? | Hostile course text and a stand-in that obeys it | Output rejected; the attack stayed in the data part |
| Authorization? | Employee and officer cases for endpoints and tools | No access beyond role |
| Failures and timeouts? | Errors, slow replies, service stopped in Docker | Rule results; core unaffected |
| Privacy? | Captured outgoing requests | No names or IDs in explanation, roadmap or insight requests |

**Recommendation relevance** (15 invented cases, expected courses written down beforehand):

| Measure | Result | Test threshold |
|---|---|---|
| Expected course ranked first | **13 of 15 (0.87)** | 0.80 |
| Mean precision of the top three | **0.98** | 0.90 |

The two misses are real trade-offs of the formula:

| Case | A person might choose | The formula chose |
|---|---|---|
| Small essential gap against a larger useful one | The essential skill | The course closing more points |
| A started course that closes fewer points | Finish it first | The course closing more points |

**Limits of this evidence:** the labels are the developer's own, the data is invented, and **no live model has been evaluated**. Before relying on model text: with a real key, ask about 30 questions and generate explanations for varied profiles; score accuracy, faithfulness, usefulness and refusal behaviour against a written rubric; record the results here.

## 28. Security improvements

| Topic | State |
|---|---|
| Authentication, tokens, passwords | BCrypt cost 12; signed expiring tokens re-checked on each request; revocation by version |
| Roles and object access | Enforced at endpoint and service; others' items reported as missing |
| Uploads and downloads | Content-based type, 5 MB, random names, path confined, permission required |
| SQL injection | Parameterised queries only; no model-generated SQL |
| Unexpected input | About 3,500 malformed requests across all operations produced no server error |
| Prompt injection | Read-only tools, permissions in Java, output checks |
| XSS | React escaping; model text sent as plain text; content security policy |
| CSRF | The token travels in a header, never in a cookie |
| CORS, headers | One configured origin; CSP, `nosniff`, frame blocking |
| Rate limits | Sign-in, registration, password, chat, generation |
| Secrets | Environment only; the AI secret must differ from the sign-in secret; examples are placeholders |
| Errors and logs | No internals returned; no bodies, passwords or model text logged |
| Dependencies | Two advisories found earlier were fixed. On 30 November 2026 OSV reported none for 221 Java and Python packages (including test packages), and `npm audit` none |
| Containers | Unprivileged users; AI container read-only, no extra capabilities, no published port |

**Recommended for the repository owner:** enable secret scanning and branch protection. See also section 38.

## 29. Testing performed and results

Run on 29 and 30 November 2026.

| Check | Result |
|---|---|
| `./mvnw clean verify` | **189 / 189** |
| `uv run pytest` (AI service) | **53 / 53** |
| `ruff check --select F,E9,B --ignore B008 app tests` | passes |
| `npm test` (frontend) | **123 / 123** |
| `npm run lint`, `npm run build` | pass |
| `npm audit` (frontend and browser checks) | no advisories reported |
| Browser journey, mock AI provider, with database checks | **23 / 23** |
| Browser journey, no model (basic mode) | **23 / 23** |
| Every page, both roles, 390 / 768 / 1440 px, keyboard | **10 / 10** |
| Docker Compose, new database, mock AI provider | containers healthy; journey 23 / 23, pages 10 / 10 |
| README setup on a fresh clone with a new database role | API, web app and AI service started; first officer signed in |
| New database `V1`–`V11`; upgrade of a copy of an existing pre-Flyway database | pass; rows kept, original untouched |
| Upgrade of old schemas, including rows that break newer rules | `LegacyMigrationTest` |
| Build and tests from a folder whose name contains spaces | pass |

| Java test group | Tests |
|---|---|
| Accounts, authorization, API surface | 29 |
| Records, officer records, catalog changes, assignments, skills, gaps, prerequisites, database rules, upgrades | 80 |
| Assistant (basic mode, direct provider, daily limit) | 18 |
| Recommendations, roadmaps, workforce, audit and privacy, AI service integration | 35 |
| Planning rules, evaluation, contracts, grounding | 27 |

`ApiSurfaceTest` checks who may call each of the 93 operations and sends them unexpected input. `CatalogChangeTest` covers successful changes and deletions.

**Earlier checks, not repeated:** Spring Boot → AI service (Claude provider) → stand-in model API, end to end (56 / 56). The automated Java and Python tests for that path were run.

**Not tested:** a live model, upgrading an existing database inside Docker, load or performance, penetration testing, browsers other than Chrome, screen readers.

## 30. Environment variables

See [.env.example](.env.example). Spring Boot does not read `.env` itself; the scripts and Docker Compose do.

| Variable | Default | Used by |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local `hrms` | Backend |
| `JWT_SECRET`, `JWT_TTL` | random, `8h` (secret required in `prod`) | Backend |
| `FRONTEND_ORIGIN`, `APP_TIME_ZONE`, `FILE_UPLOAD_DIR` | local, `Asia/Kolkata`, `uploads/certificates` | Backend |
| `ADMIN_BOOTSTRAP_ID`, `_NAME`, `_PASSWORD` | empty | Backend |
| `AI_PROVIDER` | `auto` (`service`, `anthropic`, `offline`) | Backend |
| `AI_SERVICE_URL`, `AI_SERVICE_SECRET` | empty | Backend and AI service |
| `AI_SERVICE_PROVIDER` | `auto` (`claude`, `mock`, `none`) | AI service |
| `AI_API_KEY`, `AI_MODEL`, `AI_EFFORT`, `AI_BASE_URL` | empty, `claude-opus-5-5`, `medium`, empty | AI service and direct mode |
| `AI_TIMEOUT_SECONDS`, `AI_MAX_RETRIES`, `AI_MAX_OUTPUT_TOKENS` | 30, 1, 16000 | AI service |
| `AI_TIMEOUT`, `AI_SERVICE_TIMEOUT`, `AI_ASSISTANT_TIME_BUDGET` | 60 s, 70 s, 90 s | Backend |
| `AI_DAILY_LIMIT`, `AI_GENERATION_DAILY_LIMIT`, `AI_DAILY_TOKEN_BUDGET` | 100, 30, 0 (none) | Backend |
| `AI_PRICE_INPUT_PER_MTOK`, `AI_PRICE_OUTPUT_PER_MTOK` | 0 (unknown) | Backend |
| `SPRING_PROFILES_ACTIVE`, `DEMO_PASSWORD` | none | `prod` or `demo` |
| `API_DOCS_ENABLED`, `PORT`, `LOGIN_LIMIT_PER_MINUTE`, `FORWARD_HEADERS_STRATEGY` | `false`, 8080, 30, `none` | Backend |
| `WEB_PORT`, `PUBLIC_ORIGIN` | 8081 | Compose |
| `VITE_API_BASE_URL`, `API_PROXY_TARGET` | empty, local | Frontend |

## 31. Local setup

Needs JDK 21, Node.js 22+, PostgreSQL 15+, and [uv](https://docs.astral.sh/uv/) for the AI service.

```bash
cp .env.example .env     # database, JWT_SECRET, first administrator; AI settings are optional
```

Then follow sections 32–35.

## 32. Database setup

```bash
createuser --pwprompt hrms_user
createdb --owner hrms_user hrms
```

The backend creates and upgrades tables when it starts. **Existing database:** back it up, use the table owner as `DB_USERNAME`, and try the upgrade on a copy first:

```bash
pg_dump -h localhost -d hrms -Fc -f hrms-before-upgrade.dump
createdb hrms_trial && pg_restore -d hrms_trial --no-owner hrms-before-upgrade.dump
# start the backend with DB_URL pointing at hrms_trial, check it, then upgrade the real one
```

**Sample data** (empty database only): `SPRING_PROFILES_ACTIVE=demo` and `DEMO_PASSWORD=...`. All of it is fictional.

## 33. Starting the frontend

```bash
cd frontend && npm ci && npm run dev     # http://localhost:5173
```

## 34. Starting the backend

```bash
export JAVA_HOME=/path/to/jdk-21
./scripts/run-backend.sh                 # http://localhost:8080
cd backend && ./mvnw verify              # tests
```

## 35. Starting the AI service

```bash
# .env: AI_SERVICE_URL=http://localhost:8000 and one AI_SERVICE_SECRET for both services
./scripts/run-ai-service.sh                                  # real model when AI_API_KEY is set
AI_SERVICE_PROVIDER=mock ./scripts/run-ai-service.sh         # no key: labelled test text
cd ai-service && uv run pytest                               # tests
curl http://localhost:8000/health
```

A value written in `.env` overrides one typed before the command, so keep `AI_SERVICE_PROVIDER` commented out there if you want to choose it on the command line.

## 36. Docker

```bash
cp .env.example .env     # DB_PASSWORD, JWT_SECRET, ADMIN_BOOTSTRAP_*; AI_SERVICE_SECRET for AI
docker compose up --build            # http://localhost:8081
docker compose ps                    # health
docker compose logs -f backend ai
```

Services: `db`, `backend`, `ai`, `web`. Only `web` is published, and only on this machine. The backend does not wait for `ai`.

## 37. Deployment

1. Set strong, different values for `DB_PASSWORD`, `JWT_SECRET` and `AI_SERVICE_SECRET`.
2. `docker compose up -d --build` with the default `prod` profile.
3. Put an HTTPS reverse proxy in front of `127.0.0.1:8081`, set `PUBLIC_ORIGIN`, and configure nginx `real_ip` to trust that proxy; otherwise all users share one rate limit.
4. Remove `ADMIN_BOOTSTRAP_PASSWORD` after the first sign-in.
5. Back up the database and the certificate volume, and practise restoring.
6. For AI: add the key, set prices and a token budget, set a spending limit with the provider, and confirm you may send this data to it.

Run **one** backend instance: rate limits, background jobs and startup recovery assume it. CI tests all three parts and deploys nothing. This setup has not been deployed to a public server.

## 38. Known limitations

* No live model has been used; wording quality, cost and latency are unknown.
* Recommendations, roadmaps, workforce insights, history and AI usage have no screens yet.
* Grounding checks cannot judge meaning (section 22).
* The assistant sends names and IDs to the provider when officers ask about records or people.
* No document retrieval.
* The ranking ignores course length, quality, schedules and personal preference.
* Roadmaps are greedy, not guaranteed shortest.
* Gap scores have no history or trends; unassessed skills count as zero.
* Organisation figures are computed in memory: suitable for one organisation, not a very large one.
* Rate limits and the "usual address" memory are held in memory, per server.
* A service token could be replayed within its 60 seconds by someone able to read internal traffic, which is not encrypted.
* Officers approve or reject recommendations and roadmaps; they cannot edit them.
* No email, self-service password reset, multi-factor sign-in or refresh tokens.
* No malware scanning; certificates are on local disk.
* In the sign-in footer, Contact Us, Terms of Use and About This Website have no pages yet.
* Some foreign keys have no index of their own. At much larger volumes, add indexes where queries need them.
* A database upgraded from the first version keeps an extra unique constraint on course names; it changes no behaviour.
* An officer may enter a record and approve its certificate: both are audited, but no second person is required.
* The officer’s employee list on the new-record form shows the first 100 staff.
* The floating assistant button can cover content at some scroll positions.
* The interface shows a Government of Tripura emblem. Permission to use it has not been established; confirm it or replace it before publishing or deploying.

## 39. Future improvements

1. Live-model evaluation with a rubric; compare a smaller model for cost.
2. Collect outcomes (assessments, verification history), then revisit learned ranking and effectiveness.
3. Document retrieval once approved material exists.
4. Gap history and trends.
5. Course duration, sessions and capacity.
6. Reporting lines, so officers see their own team.
7. Shared rate limiting and a job queue for several instances.
8. Notifications; HttpOnly cookie sessions; object storage and malware scanning.
9. Run the browser checks in CI.

## 40. Git status and pending changes

The history is described in [CHANGELOG.md](CHANGELOG.md). For the current state:

```bash
git log --oneline origin/main..HEAD                          # commits not yet pushed
git status --short --untracked-files=all                     # everything uncommitted
```

Screens depend on the matching backend, so push the history as a whole.
