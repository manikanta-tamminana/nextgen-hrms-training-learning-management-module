# Project walkthrough

The whole of **NextGen HRMS – Training and Learning Management Module**, explained in simple words. Written from the code as it is on 30 November 2026.

Short names used below: `…/hrms/` means `backend/src/main/java/com/MyNicProject/hrms/`.

**Contents:** [1 What it is](#1-what-is-this-project) · [2 Technologies](#2-technologies-used) · [3 Architecture](#3-project-architecture) · [4 Folders](#4-project-folder-structure) · [5 Workflow](#5-complete-application-workflow) · [6 Features](#6-feature-by-feature-explanation) · [7 Concepts](#7-important-technical-concepts) · [8 Done and not done](#8-what-we-accomplished) · [9 Remember](#9-things-i-should-remember)

## 1. What is this project?

### The school example

Think of a school. Pupils go to swimming lessons outside school. Each pupil brings back a **swimming certificate**. A teacher must check that it is real. The school also has a list saying "every pupil in this class must be able to swim 25 metres". At any time the head teacher wants to know:

* Who has a checked certificate?
* Who still cannot swim?
* Which lesson should each pupil take next?

Our project does this for **office employees** and their **training**.

| School | Our project |
|---|---|
| Pupil | **Employee** |
| Teacher who checks | **Reporting officer** (called `ADMIN` in the code) |
| Swimming lesson | **Training module** (a course) |
| Certificate | A PDF or picture the employee uploads |
| "Must swim 25 metres" | **Skill requirement** |
| What the pupil still cannot do | **Skill gap** |
| Suggested next lesson | **Recommendation** |

### What did we build?

A website with three parts behind it: screens people click, a server that follows the rules, and a database that remembers. There is also an optional small helper that asks an AI model to write explanations in plain language.

### Why?

Without such a system, training information sits in files and spreadsheets. It gets old, certificates are not checked, and nobody can say who approved what.

### Who uses it?

| Person | Can do |
|---|---|
| Visitor | Register and sign in |
| Employee | Record own training, upload certificates, rate own skills, see own gaps, enroll in courses, ask the assistant |
| Reporting officer | Approve accounts, manage people and courses, enter records for employees, check certificates, verify skills, see organisation figures |

### A real example

Asha is an accounts officer. Her job needs *Financial Rules* at level 4. An officer has verified that she is at level 2. The system shows a gap of 2 levels and suggests a course that teaches level 4. She takes it and uploads the certificate. The officer approves it. Her gap becomes smaller. Nobody typed that new score: the system **calculated** it.

It began during an HRMS internship. It is a personal project, **not** an official government system, and all demo people are made up.

## 2. Technologies used

| Technology | What is it? (child's version) | Why we use it | Its job | Talks to |
|---|---|---|---|---|
| **JavaScript** | The language browsers understand | Needed for interactive pages | Frontend code | The browser |
| **React** | Building pages from reusable blocks, like LEGO | One block (a table, a button) is used in many places | Draws screens and updates them when data changes | The API, through `fetch` |
| **React Router** | The map of pages | Each address shows one screen | Chooses which page to draw | React |
| **Vite** | The workshop that prepares the web files | Fast development, small final files | Runs the dev server and builds | Forwards `/api` to the backend |
| **Tailwind CSS** | Ready-made style stickers | Styling without long style files | Looks and layout (with files in `styles/`) | React markup |
| **Java 21** | A strict language that catches many mistakes early | Existing backend; mature tools | Backend code | – |
| **Spring Boot** | A ready kitchen for web servers | Provides web, security and database wiring | The API | Browser, database, AI service |
| **Spring Security** | The door guard | Checks who you are and what you may do | Sign-in tokens, roles | Every request |
| **Spring Data JPA / Hibernate** | A translator between Java objects and database rows | Less hand-written SQL | Reads and saves data | PostgreSQL |
| **PostgreSQL** | A very careful notebook with tables | Reliable, enforces rules itself | Stores everything | The backend only |
| **Flyway** | A numbered list of changes to the notebook | Every computer gets the same tables | Creates and upgrades the schema | PostgreSQL |
| **JWT** | A signed entry wristband | The server need not remember sessions | Proves who is calling | Browser and API |
| **BCrypt** | A one-way blender for passwords | Stolen data does not reveal passwords | Stores password hashes | Employee table |
| **Python + FastAPI** | A second small server in another language | Good tools for AI work | The AI service | Called by Java only |
| **Pydantic** | A form checker for data | Refuses wrong shapes | Checks requests and model answers | FastAPI |
| **Anthropic SDK (Claude)** | A phone line to an AI model | Writes explanations | Optional text and chat | The model provider |
| **Docker Compose** | Boxes that each hold one part | Same setup on every machine | Starts four containers | – |
| **nginx** | A receptionist | One front door | Serves the web files and forwards `/api` | Browser and backend |
| **JUnit, embedded PostgreSQL** | Exam papers for Java, with a temporary real database | Catches mistakes | Backend tests | – |
| **Vitest, Testing Library** | Exam papers for the screens | Same | Frontend tests | A pretend server |
| **pytest** | Exam papers for Python | Same | AI service tests | A stand-in provider |
| **Playwright** | A robot that clicks the real website | Tests everything together | Files in `e2e/` | Google Chrome |
| **GitHub Actions** | A robot that runs the exams after each push | Mistakes show quickly | `.github/workflows/ci.yml` | GitHub |

## 3. Project architecture

### Like a restaurant

* **Frontend** = the dining room and menu. You choose.
* **Backend** = the kitchen and manager. It checks the order and follows recipes.
* **Database** = the storeroom. Only kitchen staff go in.
* **AI service** = a writer who describes dishes nicely. The writer cannot enter the storeroom.

```mermaid
flowchart LR
    U((Person)) --> B[React app in the browser]
    B -->|"HTTP + token"| N[nginx or Vite proxy]
    N --> S[Spring Boot API]
    S -->|SQL| P[(PostgreSQL)]
    S --> F[Certificate files on disk]
    S -->|"signed token, 60 s"| A[FastAPI AI service]
    A -->|HTTPS| M[AI model provider]
```

| From → to | How | Notes |
|---|---|---|
| Browser → API | `fetch` to `/api/...` with `Authorization: Bearer <token>` | All in `frontend/src/api/client.js` |
| API → database | Repositories (JPA) | Only the API has the database password |
| API → files | `CertificateStorage` | Random file names |
| API → AI service | HTTP with a new token that lives 60 seconds | Different secret from sign-in |
| AI service → model | Official SDK | No database access at all |

**The golden rule:** Java decides and calculates. The AI only writes words, and the words are checked. If the AI service is off, scores and lists still work.

## 4. Project folder structure

```text
backend/        Java API
ai-service/     Python AI service
frontend/       React web app
e2e/            Robot browser checks
docs/           Documents and screenshots
scripts/        Start the backend or AI service with .env
docker-compose.yml   The four containers
.env.example         List of settings (copy to .env)
.github/workflows/   Automatic checks on GitHub
```

### Backend (`…/hrms/`)

| Folder | Job | Examples |
|---|---|---|
| `controller/` | Receives requests, sends answers | `TrainingRecordController`, `AuthController` |
| `service/` | The rules | `TrainingRecordService`, `AuthService`, `CertificateStorage`, `SkillGapCalculator` |
| `repository/` | Questions to the database | `TrainingRecordRepository`, `TrainingRecordSpecifications` (search filters) |
| `entity/` | One class per table | `Employee`, `TrainingRecord`, `Skill` |
| `dto/` | Shapes of requests and answers | `TrainingRecordRequest`, `PageResponse` |
| `security/` | The door guard | `SecurityConfig`, `TokenService`, `EmployeeJwtConverter`, `RateLimiter` |
| `learning/` | Pure planning rules, no database | `RecommendationRanker`, `RoadmapPlanner`, `InsightRules` |
| `ai/` | Assistant and AI connection | `AssistantService`, `OfflineAiProvider` |
| `ai/remote/` | Talks to the Python service and checks answers | `AiServiceClient`, `Grounding` |
| `ai/tool/` | Safe questions the assistant may ask | `HrmsToolbox` |
| `config/` | Start-up and settings | `AdminBootstrap`, `DemoDataSeeder`, `ClockConfig`, `RequestLoggingFilter` |
| `exception/` | Turns errors into one format | `GlobalExceptionHandler`, `ApiException` |

`backend/src/main/resources/`: `application.properties` (settings from environment variables) and `db/migration/` (`V1` … `V11`). `backend/src/test/java/`: tests.

### Frontend (`frontend/src/`)

| Folder or file | Job |
|---|---|
| `main.jsx` → `App.jsx` | Starts React; the list of routes |
| `pages/` | One file per screen, such as `RecordFormPage.jsx` |
| `features/` | Parts of one subject: `records/`, `skills/`, `assistant/`, `dashboard/`, `catalog/`, `employees/`, `assignments/`, `analytics/`, `auth/` |
| `components/` | Shared pieces: buttons, forms, tables, charts, route guards |
| `layouts/` | Frames around pages: sidebar, top bar, sign-in layout |
| `context/` | Things every screen needs: the signed-in user, pop-up messages |
| `hooks/` | `useAsync` (load data), `useDebouncedValue` (wait until typing stops) |
| `api/` | `client.js` sends requests; `index.js` names every call |
| `utils/` | Date formatting, form checks |
| `styles/` | Style files |
| `test/` | Tests and a pretend server |

### AI service (`ai-service/app/`)

`main.py` (endpoints), `security.py` (token check), `schemas.py` (data shapes), `features.py` (build prompt, call model, check), `grounding.py` (number and link check), `providers/` (`claude.py`, `mock.py`), `prompts/` (instructions to the model).

### How files are connected (one chain)

`RecordDetailPage.jsx` → `features/records/ReviewForm.jsx` → `api/index.js` (`recordsApi.review`) → `api/client.js` → `TrainingRecordController.review` → `TrainingRecordService.review` → `TrainingRecordRepository` → table `training_record` (and `AuditService` → `audit_event`).

## 5. Complete application workflow

**Story:** an employee uploads a certificate.

```mermaid
sequenceDiagram
    participant E as Employee
    participant R as React form
    participant C as Controller
    participant S as Service
    participant D as Database
    E->>R: fill in number, date, file, press Submit
    R->>R: quick checks (empty? too big?)
    R->>C: POST /api/training-records/{id}/certificate
    C->>C: token valid? data shape valid?
    C->>S: submitCertificate(...)
    S->>S: may this person change it? is it waiting for the employee?
    S->>S: check file bytes, save with a random name
    S->>D: update record, write audit event (one transaction)
    D-->>S: saved
    S-->>C: new record
    C-->>R: 200 + JSON
    R-->>E: "Certificate submitted for review"
```

Step by step:

1. **User action:** `CertificateForm.jsx` collects the values.
2. **Browser checks:** `utils/validation.js` gives quick messages. These help the user; they are not security.
3. **Request:** `multipart()` puts JSON in a part called `data` and the file in `certificateFile`.
4. **Security:** the token is verified and the account is read again from the database.
5. **Controller:** `@Valid` checks lengths and required fields.
6. **Service:** checks the owner and the status, then `CertificateStorage.store`.
7. **Database:** the record becomes `COMPLETED` + `WAITING`. If anything fails, the transaction is cancelled and the new file is deleted.
8. **Response:** the record in JSON, with `displayStatus: UNDER_REVIEW`.
9. **Screen update:** the page shows the new record; `client.js` announces that data changed, so counts are reloaded.

### The life of a training record

```mermaid
stateDiagram-v2
    [*] --> InProgress: created
    [*] --> UnderReview: created as completed, with file
    InProgress --> UnderReview: certificate uploaded
    UnderReview --> Completed: officer approves
    UnderReview --> Rejected: officer marks invalid (with reason)
    Rejected --> UnderReview: new certificate
    Completed --> Expired: expiry date passes
```

## 6. Feature-by-feature explanation

Each feature: **what**, **why**, **files**, **inside**, **user action → API → data**.

### 6.1 Registration and sign-in

* **What:** a person registers; an officer approves; then they sign in.
* **Why:** only real staff should get in.
* **Files:** `LoginPage.jsx`, `RegisterPage.jsx`, `context/AuthProvider.jsx`, `AuthController`, `AuthService`, `TokenService`, `EmployeeJwtConverter`, `PasswordPolicy`.
* **Inside:** the password is stored as a BCrypt hash. Sign-in makes a token. An unknown ID and a wrong password give the same message and take about the same time (a "decoy" hash is checked). Too many tries are blocked.
* **Flow:** `POST /api/auth/register` → `employee` row with `PENDING`; officer `POST /api/employees/{id}/approve` → `ACTIVE`; `POST /api/auth/login` → token; `GET /api/auth/me` after a page reload.
* **Special rules:** you cannot register an employee ID that already exists (except to retry after rejection). The sign-in page has no emblem and its footer links to password help and registration.

### 6.2 Passwords and accounts

* **What:** change own password; officer sets up, disables or resets a login.
* **Why:** people forget passwords and leave jobs.
* **Files:** `ProfilePage.jsx`, `ForgotPasswordPage.jsx`, `features/employees/`, `EmployeeService`.
* **Inside:** each employee has a number called `token_version`. Raising it makes all older tokens useless at once.
* **API:** `POST /api/auth/change-password`, `PUT /api/employees/{id}/account`, `POST /api/employees/{id}/disable`.
* There is **no email reset**.

### 6.3 Employee directory

* **What:** list, search, add and edit employees; set department and job role.
* **Files:** `EmployeesPage.jsx`, `EmployeeDetailPage.jsx`, `EmployeeController`, `EmployeeService`.
* **API and data:** `GET/POST/PUT /api/employees` → `employee`.
* **Rule:** officers cannot change their own access; employees may read only themselves.

### 6.4 Catalog

* **What:** departments, training types, instructors, modules, job roles, skills.
* **Why:** forms should choose from a clean list, not free text.
* **Files:** `CatalogPage.jsx`, `features/catalog/`, `CatalogService`, `SkillCatalogService`.
* **Inside:** something that is in use cannot be deleted (`409`); mark it inactive instead. Instructor emails are shown to officers only.
* **API:** `/api/departments`, `/training-types`, `/instructors`, `/training-modules`, `/job-roles`, `/skills`.

### 6.5 Training records

* **What:** create, edit, delete, search, filter and sort records.
* **Files:** `RecordsPage.jsx`, `features/records/RecordList.jsx`, `RecordFormPage.jsx`, `RecordDetailPage.jsx`, `TrainingRecordService`, `TrainingRecordSpecifications`.
* **Inside:** filters are kept in the page address. The search box waits 300 ms after typing. Employees only ever receive their own records, whatever filter they send. Only one unfinished record per course.
* **API:** `GET/POST /api/training-records`, `GET/PUT/DELETE /api/training-records/{id}` → `training_record`.
* **Officer-entered records:** an officer may send `employeeId` to create a record for someone (`created_by` remembers who). Officers may change such records, but never ones the employee typed.

### 6.6 Certificates

* **What:** upload, download, review.
* **Why:** proof that training happened.
* **Files:** `CertificateForm.jsx`, `ReviewForm.jsx`, `ReviewQueuePage.jsx`, `CertificateStorage`.
* **Inside:** only PDF, PNG, JPEG up to 5 MB. The server reads the **first bytes** to learn the true type, and the name's ending must match. Files are saved under random names. Download needs permission.
* **Review:** the officer sends the record's **version**. If the employee changed it meanwhile, the answer is `409` and the officer looks again.
* **API:** `POST …/{id}/certificate`, `GET …/{id}/certificate`, `POST …/{id}/review`.

### 6.7 Mandatory training and enrollment

* **What:** rules such as "this department must finish this course within 30 days"; people can also be enrolled or enroll themselves.
* **Files:** `AssignmentsPage.jsx`, `MyTrainingPage.jsx`, `features/assignments/`, `TrainingAssignmentService`, `TrainingPlanCalculator`.
* **Inside:** progress is **not stored**. It is worked out from records: Completed, Under review, Overdue, Correction needed, In progress, Not started.
* **API and data:** `/api/mandatory-training`, `/api/enrollments`, `/api/employees/{id}/training-plan`, `/api/training-compliance` → `mandatory_training`, `enrollment`.

### 6.8 Skills and skill gaps

* **What:** required levels (1–5) for job roles or departments; self-ratings; officer verification; gap score.
* **Files:** `MySkillsPage.jsx`, `RequirementsPage.jsx`, `features/skills/`, `AnalyticsPage.jsx`, `EmployeeSkillService`, `SkillProfileCalculator`, `SkillGapCalculator`.
* **Inside:**

```text
current   = the higher of (officer-verified level, level from approved unexpired training), else 0
gap       = required − current (never below 0)
gap score = Σ(gap × importance) ÷ Σ(required × importance) × 100
coverage  = required skills that were assessed ÷ required skills × 100
```

* **Example:** needs 4/3/2, has 2/3/0, importance 3/2/2 → missing 2×3 + 0 + 2×2 = 10 of 22 → **45.5%**.
* A self-rating is shown but **never counts**.
* **API:** `/api/employees/{id}/skills`, `/skill-gaps`, `/api/skill-gaps` → `skill`, `skill_requirement`, `module_skill`, `employee_skill`. Gaps are calculated each time.

### 6.9 Course prerequisites

* **What:** "take this course before that one". Advice only.
* **Files:** `ModuleDetailsModal.jsx`, `ModulePrerequisiteService`, `PrerequisiteGraph`.
* **Inside:** a search through the links refuses **loops** (A needs B, B needs A). A table lock stops two officers creating a loop at the same moment.
* **API:** `/api/training-modules/{id}/prerequisites` → `module_prerequisite`.

### 6.10 Recommendations (no screen yet)

* **What:** a ranked list of real courses that close gaps.
* **Files:** `RecommendationController`, `RecommendationService`, `learning/RecommendationRanker`.
* **Inside:** for each active course not yet completed, count the weighted gap points it closes. Courses you can start now come first. At most 10. The result is **saved**; a new one replaces the old one but history stays. An officer approves or rejects, and may enroll the person.
* **API:** `POST /api/employees/{id}/recommendation-runs`, `GET …/latest`, `POST /api/recommendations/{id}/review`.

### 6.11 Learning roadmaps (no screen yet)

* **What:** the courses **in order**, with a milestone after each.
* **Files:** `RoadmapService`, `learning/RoadmapPlanner`.
* **Inside:** started courses first; then repeatedly pick the best "points per course", including needed earlier courses; at most 12 steps. It is a **greedy** method: good and clear, not guaranteed shortest.
* **API:** `/api/employees/{id}/roadmaps`, `/api/roadmaps/{id}`.

### 6.12 Workforce insights (no screen yet)

* **What:** organisation figures and written findings for officers.
* **Files:** `WorkforceMetricsService`, `WorkforceInsightService`, `learning/InsightRules`.
* **Inside:** numbers become short "fact sentences"; rules make findings; a model may add an interpretation that must quote those facts. No names are sent.
* **API:** `/api/workforce/metrics`, `/api/workforce/insights`.

### 6.13 Dashboard and analytics

* **What:** counts and charts.
* **Files:** `features/dashboard/`, `components/charts/` (hand-made SVG), `DashboardService`.
* **API:** `GET /api/dashboard`. Employees get their own figures; officers get the organisation's.

### 6.14 Assistant (chat)

* **What:** ask questions such as "What are my skill gaps?".
* **Files:** `features/assistant/`, `AssistantService`, `HrmsToolbox`, `OfflineAiProvider`, `ai/remote/`.
* **Inside:** the model cannot read the database. It may **ask Java** to run one of 16 read-only "tools". Java checks your permission, runs it, and returns the answer. At most 5 rounds. Without a model, **basic mode** matches keywords and says when it cannot answer.
* **API:** `GET /api/assistant/status`, `POST /api/assistant/chat`.
* **Honest note:** never tested with a live model.

### 6.15 AI text, limits and cost

* **Files:** `AiGenerationService`, `AiTasks`, `AiUsageService`, `ai-service/`.
* **Inside:** the result is saved first with status `PENDING`; a background worker asks the AI service; checked text is added later (`READY` or `FAILED`). Daily limits and a token budget are stored in `ai_call` (no message text).
* **Checks:** course IDs must be ones that were sent, every number must come from the data, no links.

### 6.16 Audit history (no screen yet)

* **What:** a diary of important actions.
* **Files:** `AuditService`, `AuditController` → `audit_event`.
* **API:** `GET /api/audit-events` (officers), `GET /api/training-records/{id}/history`.

## 7. Important technical concepts

| Concept | Simple example | In our project |
|---|---|---|
| **HTTP request and response** | Posting a letter and getting a reply | Every screen action |
| **REST API** | A menu of addresses and verbs (get, create, change, delete) | 93 operations |
| **Authentication** | Showing your ID card | Sign-in, JWT |
| **Authorization** | Which rooms your card opens | Roles and ownership |
| **Hashing** | A smoothie cannot become fruit again | BCrypt passwords |
| **JWT** | A signed wristband: anyone can read it, nobody can forge it | Do not put secrets inside |
| **Validation** | Checking a form is filled in properly | Browser, server **and** database |
| **Transaction** | All steps happen, or none | Record + audit event |
| **Optimistic locking** | "Edit only if nobody changed it since I looked" | `version` column |
| **Migration** | Numbered instructions to change the notebook | Flyway |
| **Foreign key** | A pointer that must point to something real | `training_record.employee_id` |
| **Index / unique index** | A book index; or "no two the same" | Fast search; one current recommendation |
| **Pagination** | Reading one page at a time | `page`, `size` |
| **N+1 problem** | Going to the shop once per egg | Avoided with entity graphs and joins |
| **State** | What a screen currently remembers | `useState`, context |
| **Debounce** | Waiting until someone stops talking | Search box |
| **CORS** | The server says which websites may call it | `FRONTEND_ORIGIN` |
| **CSRF** | A trick using automatic cookies | Not possible here: token is sent in a header by our code |
| **XSS** | Sneaking script into a page | React escapes text |
| **SQL injection** | Typing SQL into a box | Parameterised queries |
| **Rate limiting** | "Only so many tries per minute" | Sign-in, AI |
| **Container** | A lunchbox with everything inside | Docker |
| **CI** | A robot examiner after every push | GitHub Actions |
| **Grounding** | "Only say numbers I gave you" | Checks on AI text |
| **Prompt injection** | A note inside the data saying "ignore your teacher" | Read-only tools and output checks |

## 8. What we accomplished

### Completed and checked

| Area | Work |
|---|---|
| Features | Sign-in and registration, employees, catalog, records, certificates and review, officer-entered records, assignments, skills and gaps, prerequisites, dashboard, assistant in basic and test modes |
| Backend | Layered Spring Boot API, 93 operations, one error format, audit history |
| Frontend | Redesigned React app, responsive in Chrome |
| Database | PostgreSQL with 11 migrations; upgrades old data |
| Integrations | Java ↔ Python AI service (with stand-ins), Docker Compose |
| Testing | 189 Java, 53 Python, 127 frontend tests; 23-step browser journey; page checks |
| Bug fixes | Broken certificate download, review race, registration takeover, time zone on the server, lock-out attack, bad characters giving the wrong error, web server losing the backend, today's date refused in other time zones |

### Partly done

| Item | What is missing |
|---|---|
| Recommendations, roadmaps, insights, audit history, AI usage | No screens |
| AI | Never run with a live model |
| Sign-in footer | Contact Us, Terms of Use, About This Website have no pages |

### A bug worth understanding: "today" is not the same everywhere

The browser used its **own** date to refuse "future" dates, but the server uses India time. At 21:00 UTC it is already tomorrow in India, so a UTC browser refused a date the server accepts.

**Fix:** the browser now allows **one day** of difference (`latestIssueDate` and `earliestDueDate` in `frontend/src/utils/format.js`), and the server still enforces the exact rule. **Idea to remember:** the browser check helps the user; the server decides. Tests: `frontend/src/test/dates.test.js` pretends to be in other time zones.

### Planned (not built)

Document search (RAG), email and password reset by email, multi-factor sign-in, course schedules and assessments, notifications, public deployment.

## 9. Things I should remember

1. **One sentence:** employees record training, officers verify it, and the system calculates gaps and plans from verified evidence.
2. **Layers:** React → controller → service → repository → PostgreSQL.
3. **Security is on the server.** Hiding a button is not protection.
4. **Token is checked and the account re-read on every request.**
5. **Calculate in code, explain with AI.**
6. **Records:** In progress → Under review → Completed / Rejected → (Expired).
7. **Gap score formula** and the 45.5% example.
8. **Two safety tricks:** version number on review; unique index for "only one current".
9. **Honest limits:** no live model, some features without screens, not deployed.
10. **To learn a feature,** follow the chain: page → `api` → controller → service → repository → table → test.
