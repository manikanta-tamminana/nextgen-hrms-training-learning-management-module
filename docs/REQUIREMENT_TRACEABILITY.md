# Requirement traceability

Checked on 30 November 2026.

## Sources and how to read this

No requirements specification, SRS or signed project brief exists in the workspace, so nothing here is called mandatory. Two sources are used:

| Source | Meaning |
|---|---|
| **R** – the README of June 2026 (commit `eb4719b`) | Written at the time of the first version: features, entities, APIs, "completed", "in progress" and "future" lists. An earlier version (`8c7a5d3`) adds the employee and reporting officer descriptions |
| **L** – the scope list | The project owner's own list of the internship scope, given in November 2026 |

The **Origin** column states when the working implementation appeared in this repository:

| Origin | Meaning |
|---|---|
| **First version** | Present in the June 2026 code (it may have been rebuilt since) |
| **Partly first** | June 2026 had the data or one part; the rest was added in November 2026 |
| **Later** | Added in October or November 2026. In the scope list, but not in the June code |
| **Extension** | Added in November 2026 and in neither source as internship scope |

Git history shows what was committed and when. It cannot show work done elsewhere, so "Later" means *not in this repository in June*, nothing more.

**Result:** **Pass** = implemented and checked by running tests. **Partial** = implemented with a stated gap. **Missing** = not implemented.

Test names are Java classes in `backend/src/test/java/com/MyNicProject/hrms/` unless a path is shown. "Journey" is `e2e/journey.mjs`.

## Core requirements (sources R and L)

| # | Requirement (source) | Origin | Implementation: main files and endpoints | Verification | Result and gap |
|---|---|---|---|---|---|
| 1 | Employee management (L); employee data model (R) | Partly first | `EmployeeService`, `EmployeeController`; `/api/employees/*`; `EmployeesPage`, `EmployeeDetailPage` | `AuthenticationTest`, `AuthorizationTest`, journey | **Pass.** June had the entity only; records created employees as a side effect |
| 2 | Department management and department-wise organisation (L, R) | Partly first | `CatalogService`; `/api/departments`; catalog screen | `CatalogChangeTest`, `ApiSurfaceTest`, journey | **Pass.** June created departments from form text |
| 3 | Training records: submit, view (L, R) | First version | `TrainingRecordService`, `TrainingRecordController`; `/api/training-records`; records screens | `TrainingRecordWorkflowTest`, `app.test.jsx`, journey | **Pass** |
| 4 | Search and filter records (R) | First version | Query parameters of `/api/training-records`; `RecordsPage` | `TrainingRecordWorkflowTest`, journey | **Pass** |
| 5 | Grid and table views (R) | First version | `RecordsPage` and record components | `redesign.test.jsx`, page checks | **Pass** |
| 6 | Training types (L); type as a text field (R) | Partly first | `training_type` table; `/api/training-types`; catalog screen | `CatalogChangeTest`, journey | **Pass** |
| 7 | Training modules (L, R) | Partly first | `training_module`; `/api/training-modules`; catalog screen | `CatalogChangeTest`, `ModulePrerequisiteTest`, journey | **Pass.** June created modules from form text |
| 8 | Instructor management (L); instructor name as text (R) | Partly first | `instructor` table; `/api/instructors`; catalog screen | `CatalogChangeTest`, `AuditAndPrivacyTest`, journey | **Pass** |
| 9 | Status monitoring (L, R) | First version | `TrainingStatus`, `ApprovalStatus`, derived labels including *Expired* | `TrainingRecordWorkflowTest`, `utils.test.js` | **Pass.** June stored four statuses typed by the user; "Under review" and "Expired" are now derived from the approval and the dates |
| 10 | Certificate management: upload and download (L, R) | First version | `CertificateStorage`; `POST /api/training-records/{id}/certificate`, `GET …/certificate` | `TrainingRecordWorkflowTest`, journey | **Pass** |
| 11 | Certificate management: verification by a reporting officer (L; described in R `8c7a5d3`) | Later | `POST /api/training-records/{id}/review`; review queue | `TrainingRecordWorkflowTest`, journey | **Pass** |
| 12 | Administrative training-record creation and management (L) | Later | `employeeId` on `POST /api/training-records`; `created_by` (migration V11); officer controls on record screens | `OfficerRecordTest`, `officer-records.test.jsx`, journey | **Pass.** Added 29 November 2026. See the note below |
| 13 | Employee-facing functionality (L, R) | First version | Dashboard, records, my training, my skills, profile | `app.test.jsx`, journey, page checks | **Pass** |
| 14 | Database schema and relationships (L, R) | First version | Flyway `V1`–`V11` | `LegacyMigrationTest`, `DatabaseConstraintTest`, upgrade of a copy of an existing database | **Pass** |
| 15 | REST API (L, R) | First version | 93 operations in [openapi.json](openapi.json) | `ApiSurfaceTest`, `CatalogChangeTest` and the other Java tests | **Pass.** The June paths under `/api/certificates` were replaced |
| 16 | React integration with the API (L, R) | First version | `frontend/src/api/` | `contracts.test.js`, journey | **Pass** for the screens that exist |
| 17 | PostgreSQL persistence (L, R) | First version | Spring Data JPA repositories | All integration tests run on real PostgreSQL | **Pass** |
| 18 | Form validation (R) | First version | Bean validation, service rules, database constraints | `ApiSurfaceTest`, `DatabaseConstraintTest` | **Pass** |
| 19 | Responsive interface (R) | First version | Tailwind and the style sheets | Every page at 390, 768 and 1440 px in Chrome | **Pass** in Chrome only |
| 20 | Technology: Java 21, Spring Boot, Spring Data JPA, React, PostgreSQL (L, R) | First version | `backend/pom.xml`, `frontend/package.json` | Build and tests | **Pass** |
| 21 | Report and ER diagram (June README names internship tasks) | Later | [Implementation report](../PROJECT_IMPLEMENTATION_REPORT.md), section 16 | Reading | **Pass** for the current version; no June report exists |

**Note on requirement 12.** A reporting officer can enter a record for an active employee and then correct it, submit its certificate or delete it, until it is approved. The employee owns the record. Officers cannot change records that employees entered. The same officer may enter a record and approve its certificate; both actions are in the audit history, but there is no second-person rule.

## Listed in June as "in progress" or "future" (source R)

| Item | Listed as | Now | Result |
|---|---|---|---|
| Record deletion | In progress | `DELETE /api/training-records/{id}` | Pass (approved records cannot be deleted) |
| Better validation | In progress | See requirement 18 | Pass |
| Authentication and authorization, role-based access | In progress / future | JWT, two roles, ownership checks | Pass (`AuthenticationTest`, `AuthorizationTest`, `ApiSurfaceTest`) |
| Employee dashboard | Future | Dashboard | Pass |
| Analytics and reporting | Future | Analytics screen, workforce API | Partial: no export; workforce metrics have no screen |
| Certificate file management | Future | Private storage, type check, replace, delete | Partial: no malware scan; local disk only |
| Leave, attendance, performance modules | Future | – | Missing; outside this module |
| Notifications | Future | – | Missing |

## Extensions developed after the first version

None of these should be described as part of the June internship work.

| Extension | Verification | Result and gap |
|---|---|---|
| Registration with approval, directory, audit history | Java tests, journey | Pass for the API; audit history has no screen |
| Mandatory training and enrollment | `AssignmentTest` | Pass |
| Job roles, skills, skill-gap scores | `SkillTest`, `SkillGapTest` | Pass |
| Course prerequisites | `ModulePrerequisiteTest` | Pass |
| Recommendations and learning roadmaps | `RecommendationTest`, `RoadmapTest` | Partial: API only, no screens |
| Workforce insights | `WorkforceTest` | Partial: API only, no screens |
| Python AI service | `ai-service/tests`, `AiServiceIntegrationTest` | Partial: never run with a live model |
| Assistant | `AssistantTest`, `AssistantInsightsTest`, journey | Partial: basic and test modes only were run; live model not verified |
| AI limits and cost estimates | `AiServiceIntegrationTest`, `AssistantDailyLimitTest` | Partial: usage has no screen |
| Redesigned interface | Frontend tests, page checks | Pass; an adaptation of reference designs, not a pixel-exact copy |
| Docker Compose, CI workflow | Local stack and browser checks; CI repeats them | Pass with the mock AI provider; not deployed |

## Not implemented

| Item | State |
|---|---|
| Document search (RAG) | Missing by decision: there are no approved documents |
| Email, self-service password reset, multi-factor sign-in | Missing |
| Course sessions, schedules, capacity, assessments | Missing |
| Public deployment | Not done |
