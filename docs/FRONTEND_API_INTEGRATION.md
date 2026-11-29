# Frontend API integration

For developers building screens for NextGen HRMS – Training and Learning Management Module. [openapi.json](openapi.json) describes all operations. The examples below are real responses from a demo database with **fictional** people; model text in them comes from the labelled mock provider.

## Basics

| Topic | Rule |
|---|---|
| Base path | `/api`; the Vite dev server forwards it to port 8080 |
| Authentication | `Authorization: Bearer <token>` from `POST /api/auth/login` |
| Errors | RFC 9457 problem details: `{"title","status","detail","errors"?}`. Show `detail`; `errors` maps field names to messages |
| Paging | `{"items","page","size","totalElements","totalPages"}`; `page` starts at 0 |
| Dates | `YYYY-MM-DD`; date-times have no zone and are in the organisation's time zone |
| Roles | `ADMIN` is the reporting officer. Hide what a role cannot use, but the server decides |

## Rules for showing AI results honestly

Recommendation runs, roadmaps and insights each carry an `ai` object: `status`, `source`, `model`, `promptVersion`, `note`, `text`.

| `ai.status` | Show |
|---|---|
| `PENDING` | The rule-based result now, and "Writing explanation…". Re-read the item every 2-3 seconds; stop after about 90 seconds |
| `READY` | Model text, labelled by `source` |
| `FAILED` | Rule-based result, `note`, and a "Try again" button |
| `UNAVAILABLE` | Rule-based result and `note`. No retry button unless `/api/ai/status` says generation is available |
| `NOT_REQUESTED` | Rule-based result only |

| `source` | Label |
|---|---|
| `RULES` | "Calculated" or "Rule-based". Never call it AI |
| `AI` | "AI-written", with the model name |
| `MOCK` | "Test text (not AI)" |

Keep these visibly separate: **calculated figures** (scores, ranks, counts), **retrieved facts** (insight `facts`, course names) and **AI interpretation or suggestion** (`aiExplanation`, `guidance`, findings with `source` `AI`). Render all text as plain text, never as HTML.

## Screens and the calls they need

| Screen | Calls | Display |
|---|---|---|
| AI insights | `POST`/`GET /api/workforce/insights` | Findings as cards: title, interpretation, suggested action, `source` badge. Each links to its `facts` by `factIds` |
| Department intelligence | `GET /api/workforce/metrics` | `departmentsByGap` bars with coverage beside each score; `departmentsByLowestCoverage`; `prioritySkills`; `courseImpact`; `skillsCoursesCannotClose`; `skillDistribution` as stacked bars by level 0-5; `training` completion; `trainingFollowUp` with its caveat from `notes` |
| Skill-gap analysis | `GET .../skill-gaps`, `GET /api/skill-gaps`, `GET /api/skills/{id}/gaps` | Score and **coverage together**; higher score means a larger gap. Each row has `explanation`. Mark `SELF_ONLY` and `UNASSESSED` |
| Recommendations | latest, generate, history, review | Rank order as given; `score` as "closes X% of your gap"; `readiness` badge; `requiresFirst`; `explanation`, then `aiExplanation`; `gaps` with `bestCourseLevel` null or too low shown as "No suitable course". Warn when `outdated`. Employees see "Awaiting review" for `PROPOSED` |
| Recommendation review (officers) | queue, review | Send `version`; offer "approve and assign" with a due date |
| Learning roadmap | latest, generate, history, review | Steps as a timeline with `progress`, `milestone`, `outcome`, `guidance`; `startScore` → `currentScore` → `projectedScore`. Say projections need approved certificates |
| Assistant | status, chat | Mode label: `ai` → model name; `mock` → "Test stand-in (not AI)"; `offline` → basic mode |
| Record detail | record history | Timeline of decisions, including earlier certificate numbers and reasons |
| AI usage (officers) | `GET /api/ai/usage` | Calls by feature and outcome, tokens, cost when known |

## Training records entered by an officer

| Topic | Rule |
|---|---|
| Create | `POST /api/training-records` (multipart). An officer may put `employeeId` in the record data to enter it for an active employee. The same field from an employee is ignored |
| Response | `enteredByOfficer` is `true` for such records |
| Change, submit certificate, delete | The owner; an officer only when `enteredByOfficer` is `true`. Otherwise 403 |
| Errors | 400 unknown employee; 409 account not active, or an unfinished record already exists |

The record screens already follow this.

## Behaviour screens rely on

| Change | What to do |
|---|---|
| `GET /api/instructors` returns `email: null` to employees | Hide the email column for employees |
| Assistant `mode` can be `mock` | Label it "Test stand-in (not AI)" |
| Deleting a course or skill named in saved recommendations or roadmaps returns 409 | Show `detail` (already the usual handling) |
| New assistant questions work | Suggested prompts can include "What are my biggest skill gaps?", "Why was this course recommended?", "Show my learning roadmap" |

## Running the backend while building screens

```bash
./scripts/run-backend.sh                                   # API on 8080
AI_SERVICE_PROVIDER=mock ./scripts/run-ai-service.sh       # optional: labelled test text, no key, no cost
```
Set the same `AI_SERVICE_SECRET` (32+ characters) and `AI_SERVICE_URL=http://localhost:8000` in `.env` for both.

## Error examples


`POST /api/recommendations/1/review` → 400

```json
{
  "detail": "Please correct the highlighted fields",
  "instance": "/api/recommendations/1/review",
  "status": 400,
  "title": "Bad Request",
  "errors": {
    "decision": "Choose Approved or Rejected",
    "version": "Version is required"
  }
}
```

`GET /api/skill-gaps` → 401

```json
{
  "title": "Unauthorized",
  "status": 401,
  "detail": "Sign in to continue"
}
```

`GET /api/skill-gaps` → 403

```json
{
  "detail": "You do not have permission to perform this action",
  "instance": "/api/skill-gaps",
  "status": 403,
  "title": "Forbidden"
}
```

`GET /api/employees/DEMO-102/skill-gaps` → 404

```json
{
  "detail": "Employee not found",
  "instance": "/api/employees/DEMO-102/skill-gaps",
  "status": 404,
  "title": "Not Found"
}
```

`PUT /api/training-modules/3/prerequisites` → 409

```json
{
  "detail": "That would create a loop: Financial Rules & Procedures requires Treasury Integration Systems requires Financial Rules & Procedures",
  "instance": "/api/training-modules/3/prerequisites",
  "status": 409,
  "title": "Conflict"
}
```

`POST /api/recommendations/1/review` → 409

```json
{
  "detail": "This recommendation changed after you opened it. Check it again",
  "instance": "/api/recommendations/1/review",
  "status": 409,
  "title": "Conflict"
}
```

## AI status and usage


### `GET /api/ai/status`

What is really answering. Use it to label screens.

- **Role:** Any signed-in user
- **Errors:** 401 not signed in
- **Response:** `AiStatusResponse`

Example: `GET /api/ai/status  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "assistant": {
    "mode": "mock",
    "model": "mock-1"
  },
  "generation": {
    "available": true,
    "provider": "mock",
    "model": "mock-1",
    "reason": null
  }
}
```

### `GET /api/ai/usage`

AI requests, tokens and estimated cost for the last `days` (1-366).

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Notes:** `estimatedCostUsd` is null when no prices are configured; never show it as zero.
- **Parameters:** `days` (query, integer, default 30)
- **Response:** `AiUsageResponse`

Example: `GET /api/ai/usage?days=1  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "days": 1,
  "calls": 7,
  "inputTokens": 0,
  "outputTokens": 0,
  "estimatedCostUsd": null,
  "unpricedCalls": 7,
  "tokensLast24Hours": 0,
  "dailyTokenBudget": null,
  "breakdown": [
    {
      "feature": "ASSISTANT",
      "provider": "mock",
      "model": "mock-1",
      "outcome": "SUCCESS",
      "calls": 1,
      "inputTokens": 0,
      "outputTokens": 0,
      "estimatedCostUsd": null,
      "pricedCalls": 0
    },
    {
      "feature": "RECOMMENDATION_EXPLANATION",
      "provider": "mock",
      "model": "mock-1",
      "outcome": "SUCCESS",
      "calls": 2,
      "inputTokens": 0,
      "outputTokens": 0,
      "estimatedCostUsd": null,
      "pricedCalls": 0
    }
  ]
}
```

## Skill profiles and requirements


### `GET /api/employees/{employeeId}/skills`

Required, self-rated, verified and training levels.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `employeeId` (path, string, required)
- **Response:** `SkillProfileResponse`

Example: `GET /api/employees/DEMO-101/skills  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "employeeId": "DEMO-101",
  "name": "Asha Verma",
  "department": "Agriculture (Horticulture)",
  "jobRole": "Accounts Officer",
  "skills": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "category": "Finance",
      "requiredLevel": 4,
      "importance": 3,
      "selfLevel": 4,
      "verifiedLevel": 2,
      "verifiedBy": "Demo Reporting Officer",
      "trainingLevel": null,
      "trainingModule": null,
      "currentLevel": 2
    },
    {
      "skillId": 1,
      "skill": "Cyber Security",
      "category": "Digital",
      "requiredLevel": 2,
      "importance": 2,
      "selfLevel": 3,
      "verifiedLevel": null,
      "verifiedBy": null,
      "trainingLevel": null,
      "trainingModule": null,
      "currentLevel": 0
    }
  ]
}
```

### `PUT /api/employees/{employeeId}/skills/{skillId}/self`

Own rating 1-5; `{"level": null}` removes it.

- **Role:** Employee themself
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed, 404 missing, or someone else's
- **Notes:** Never counts towards scores.
- **Parameters:** `employeeId` (path, string, required), `skillId` (path, integer, required)
- **Request body:** `SkillLevelRequest`
- **Response:** `SkillProfileResponse`

### `PUT /api/employees/{employeeId}/skills/{skillId}/verified`

Verified level 1-5 or null.

- **Role:** Officer, not for themself
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed, 404 missing, or someone else's, 409 conflicts with current data
- **Parameters:** `employeeId` (path, string, required), `skillId` (path, integer, required)
- **Request body:** `SkillLevelRequest`
- **Response:** `SkillProfileResponse`

### `GET /api/skill-requirements`

All requirements.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Notes:** Create, update and delete use `POST` and `PUT`/`DELETE /{id}`.
- **Response:** `SkillRequirementResponse[]`

Example: `GET /api/skill-requirements  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
[
  {
    "id": 3,
    "skillId": 1,
    "skill": "Cyber Security",
    "departmentId": null,
    "department": null,
    "jobRoleId": 1,
    "jobRole": "Accounts Officer",
    "requiredLevel": 2,
    "importance": 2
  },
  {
    "id": 6,
    "skillId": 1,
    "skill": "Cyber Security",
    "departmentId": null,
    "department": null,
    "jobRoleId": 3,
    "jobRole": "IT Support Officer",
    "requiredLevel": 4,
    "importance": 3
  }
]
```

### `GET /api/training-modules/{moduleId}/skills`

Skills a course teaches.

- **Role:** Any signed-in user
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Notes:** `PUT` (officer) replaces the list: `{"skills":[{"skillId":1,"level":3}]}`, at most 20.
- **Parameters:** `moduleId` (path, integer, required)
- **Response:** `ModuleSkillResponse[]`

Example: `GET /api/training-modules/7/skills  (as DEMO-101)` → 200

Response (long lists shortened):

```json
[
  {
    "skillId": 5,
    "skill": "Financial Rules",
    "level": 4
  }
]
```

### `GET /api/training-modules/{moduleId}/prerequisites`

Courses advised first.

- **Role:** Any signed-in user
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `moduleId` (path, integer, required)
- **Response:** `PrerequisiteResponse[]`

Example: `GET /api/training-modules/7/prerequisites  (as DEMO-101)` → 200

Response (long lists shortened):

```json
[
  {
    "moduleId": 3,
    "module": "Financial Rules & Procedures",
    "active": true
  }
]
```

### `PUT /api/training-modules/{moduleId}/prerequisites`

Replaces that list (at most 10).

- **Role:** Officer
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed, 404 missing, or someone else's, 409 conflicts with current data
- **Notes:** 409 means a loop; show `detail`. Advice only: never block enrollment.
- **Parameters:** `moduleId` (path, integer, required)
- **Request body:** `PrerequisitesRequest`
- **Response:** `PrerequisiteResponse[]`

Example: `PUT /api/training-modules/7/prerequisites  (as DEMO-ADMIN)` → 200

Request:

```json
{
  "moduleIds": [
    3
  ]
}
```

Response (long lists shortened):

```json
[
  {
    "moduleId": 3,
    "module": "Financial Rules & Procedures",
    "active": true
  }
]
```

## Skill-gap analysis


### `GET /api/employees/{employeeId}/skill-gaps`

One person's score, coverage and each gap explained.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Notes:** `score` and `coverage` are null when nothing is required.
- **Parameters:** `employeeId` (path, string, required)
- **Response:** `SkillGapResponse`

Example: `GET /api/employees/DEMO-101/skill-gaps  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "employeeId": "DEMO-101",
  "name": "Asha Verma",
  "department": "Agriculture (Horticulture)",
  "jobRole": "Accounts Officer",
  "summary": {
    "score": 72.7,
    "coverage": 33.3,
    "requiredSkills": 3,
    "skillsBelow": 3,
    "assessedSkills": 1,
    "gapPoints": 16,
    "maximumPoints": 22,
    "explanation": "16 of 22 weighted points are missing (72.7%). 1 of 3 required skills have been assessed."
  },
  "skills": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "category": "Finance",
      "requiredLevel": 4,
      "currentLevel": 2,
      "gap": 2,
      "importance": 3,
      "gapPoints": 6,
      "maximumPoints": 12,
      "evidence": "VERIFIED",
      "selfLevel": 4,
      "verifiedLevel": 2,
      "trainingLevel": null,
      "trainingModule": null,
      "explanation": "Needs level 4, current is verified level 2. Gap 2 x importance 3 = 6 of 12 points."
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "category": "Finance",
      "requiredLevel": 3,
      "currentLevel": 0,
      "gap": 3,
      "importance": 2,
      "gapPoints": 6,
      "maximumPoints": 6,
      "evidence": "UNASSESSED",
      "selfLevel": null,
      "verifiedLevel": null,
      "trainingLevel": null,
      "trainingModule": null,
      "explanation": "Needs level 3, current is level 0, because nothing has been assessed. Gap 3 x importance 2 = 6 of 6 points."
    }
  ]
}
```

### `GET /api/skill-gaps`

Departments, skills and people ranked. Optional `departmentId`, `jobRoleId`.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Parameters:** `departmentId` (query, integer), `jobRoleId` (query, integer)
- **Response:** `OrganisationGapResponse`

Example: `GET /api/skill-gaps  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "totals": {
    "employees": 5,
    "employeesScored": 4,
    "employeesWithoutRequirements": 1,
    "averageScore": 70.2,
    "coverage": 30.0
  },
  "departments": [
    {
      "departmentId": 7,
      "department": "Agriculture",
      "employees": 2,
      "employeesScored": 1,
      "employeesWithoutRequirements": 1,
      "averageScore": 100.0,
      "coverage": 0.0
    },
    {
      "departmentId": 2,
      "department": "Agriculture (Horticulture)",
      "employees": 1,
      "employeesScored": 1,
      "employeesWithoutRequirements": 0,
      "averageScore": 72.7,
      "coverage": 33.3
    }
  ],
  "skills": [
    {
      "skillId": 2,
      "skill": "Data Privacy",
      "category": "Digital",
      "employeesRequired": 2,
      "employeesBelow": 2,
      "employeesUnassessed": 2,
      "gapPoints": 15,
      "coverage": 0.0
    },
    {
      "skillId": 3,
      "skill": "Office Automation",
      "category": "Digital",
      "employeesRequired": 2,
      "employeesBelow": 2,
      "employeesUnassessed": 2,
      "gapPoints": 8,
      "coverage": 0.0
    }
  ],
  "employees": [
    {
      "employeeId": "DEMO-104",
      "name": "Imran Hussain",
      "department": "Agriculture",
      "jobRole": "Records Officer",
      "score": 100.0,
      "gapPoints": 13,
      "skillsBelow": 2,
      "coverage": 0.0
    },
    {
      "employeeId": "DEMO-101",
      "name": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "jobRole": "Accounts Officer",
      "score": 72.7,
      "gapPoints": 16,
      "skillsBelow": 3,
      "coverage": 33.3
    }
  ]
}
```

### `GET /api/skills/{skillId}/gaps`

Who needs one skill, furthest below first. `includeMet`, `page`, `size` (max 100).

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed, 404 missing, or someone else's
- **Parameters:** `skillId` (path, integer, required), `includeMet` (query, boolean, default False), `page` (query, integer, default 0), `size` (query, integer, default 20)
- **Response:** `PageResponseSkillCandidateResponse`

Example: `GET /api/skills/5/gaps  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "employeeId": "DEMO-101",
      "name": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "jobRole": "Accounts Officer",
      "requiredLevel": 4,
      "currentLevel": 2,
      "gap": 2,
      "importance": 3,
      "gapPoints": 6,
      "evidence": "VERIFIED"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## Training recommendations


### `POST /api/employees/{employeeId}/recommendation-runs`

Creates a new current run; earlier runs become history. `explain=false` skips model text.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's, 409 conflicts with current data, 429 too many requests
- **Notes:** 201. 409 when the account is not active or another request ran at the same moment. At most 10 a minute.
- **Parameters:** `employeeId` (path, string, required), `explain` (query, boolean, default True)
- **Response:** `RecommendationRunResponse`

Example: `POST /api/employees/DEMO-101/recommendation-runs  (as DEMO-101)` → 201

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:37:58.907274",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "outdated": false,
  "formulaVersion": "recommendation-v1",
  "gapScore": 72.7,
  "coverage": 33.3,
  "gapPoints": 16,
  "maximumPoints": 22,
  "summary": "16 of 22 weighted points are missing (72.7%). 1 of 3 required skills have been assessed. 4 course(s) can close part of the gap.",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": null,
    "promptVersion": null,
    "note": null,
    "text": null
  },
  "gaps": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "requiredLevel": 4,
      "currentLevel": 2,
      "importance": 3,
      "evidence": "VERIFIED",
      "bestCourseLevel": 4
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "requiredLevel": 3,
      "currentLevel": 0,
      "importance": 2,
      "evidence": "UNASSESSED",
      "bestCourseLevel": 3
    }
  ],
  "recommendations": [
    {
      "id": 1,
      "rank": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "IN_PROGRESS",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Financial Rules from level 2 to 4 (essential), closing 6 of 16 gap points (37.5%). You have already started it.",
      "aiExplanation": null,
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 0,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ]
    },
    {
      "id": 2,
      "rank": 2,
      "moduleId": 4,
      "module": "e-Procurement & GeM",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "CORRECTION_NEEDED",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Public Procurement from level 0 to 3 (important), closing 6 of 16 gap points (37.5%). Your certificate needs correction. Part of this gap has not been assessed, so confirm the current level first.",
      "aiExplanation": null,
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 0,
      "skills": [
        {
          "skillId": 4,
          "skill": "Public Procurement",
          "fromLevel": 0,
          "toLevel": 3,
          "importance": 2,
          "points": 6
        }
      ]
    }
  ]
}
```

### `GET /api/employees/{employeeId}/recommendation-runs/latest`

The current run.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Notes:** 404 with `No recommendations have been generated yet` is the normal empty state.
- **Parameters:** `employeeId` (path, string, required)
- **Response:** `RecommendationRunResponse`

Example: `GET /api/employees/DEMO-101/recommendation-runs/latest  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:37:58.907274",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "outdated": false,
  "formulaVersion": "recommendation-v1",
  "gapScore": 72.7,
  "coverage": 33.3,
  "gapPoints": 16,
  "maximumPoints": 22,
  "summary": "16 of 22 weighted points are missing (72.7%). 1 of 3 required skills have been assessed. 4 course(s) can close part of the gap.",
  "ai": {
    "status": "READY",
    "source": "MOCK",
    "model": "mock-1",
    "promptVersion": "explain-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "gaps": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "requiredLevel": 4,
      "currentLevel": 2,
      "importance": 3,
      "evidence": "VERIFIED",
      "bestCourseLevel": 4
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "requiredLevel": 3,
      "currentLevel": 0,
      "importance": 2,
      "evidence": "UNASSESSED",
      "bestCourseLevel": 3
    }
  ],
  "recommendations": [
    {
      "id": 1,
      "rank": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "IN_PROGRESS",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Financial Rules from level 2 to 4 (essential), closing 6 of 16 gap points (37.5%). You have already started it.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 1,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ]
    },
    {
      "id": 2,
      "rank": 2,
      "moduleId": 4,
      "module": "e-Procurement & GeM",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "CORRECTION_NEEDED",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Public Procurement from level 0 to 3 (important), closing 6 of 16 gap points (37.5%). Your certificate needs correction. Part of this gap has not been assessed, so confirm the current level first.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course e-Procurement & GeM.",
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 1,
      "skills": [
        {
          "skillId": 4,
          "skill": "Public Procurement",
          "fromLevel": 0,
          "toLevel": 3,
          "importance": 2,
          "points": 6
        }
      ]
    }
  ]
}
```

### `GET /api/employees/{employeeId}/recommendation-runs`

History, newest first. `page`, `size`.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `employeeId` (path, string, required), `page` (query, integer, default 0), `size` (query, integer, default 10)
- **Response:** `PageResponseRecommendationRunSummary`

Example: `GET /api/employees/DEMO-101/recommendation-runs  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 1,
      "createdAt": "2026-11-29T21:37:58.907274",
      "generatedByName": "Asha Verma",
      "current": true,
      "gapScore": 72.7,
      "recommendations": 4,
      "approved": 0,
      "rejected": 0,
      "aiStatus": "READY"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

### `GET /api/recommendation-runs/{runId}`

One run, current or old. Poll this while `ai.status` is `PENDING`.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `runId` (path, integer, required)
- **Response:** `RecommendationRunResponse`

### `POST /api/recommendation-runs/{runId}/explanations`

Asks for model text again.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's, 409 conflicts with current data, 429 too many requests
- **Notes:** 409 for an old run, an empty run, or while already pending.
- **Parameters:** `runId` (path, integer, required)
- **Response:** `RecommendationRunResponse`

Example: `POST /api/recommendation-runs/1/explanations  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:37:58.907274",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "outdated": false,
  "formulaVersion": "recommendation-v1",
  "gapScore": 72.7,
  "coverage": 33.3,
  "gapPoints": 16,
  "maximumPoints": 22,
  "summary": "16 of 22 weighted points are missing (72.7%). 1 of 3 required skills have been assessed. 4 course(s) can close part of the gap.",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": "mock-1",
    "promptVersion": "explain-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "gaps": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "requiredLevel": 4,
      "currentLevel": 2,
      "importance": 3,
      "evidence": "VERIFIED",
      "bestCourseLevel": 4
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "requiredLevel": 3,
      "currentLevel": 0,
      "importance": 2,
      "evidence": "UNASSESSED",
      "bestCourseLevel": 3
    }
  ],
  "recommendations": [
    {
      "id": 1,
      "rank": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "IN_PROGRESS",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Financial Rules from level 2 to 4 (essential), closing 6 of 16 gap points (37.5%). You have already started it.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "status": "APPROVED",
      "reviewedByName": "Demo Reporting Officer",
      "reviewedAt": "2026-11-29T21:37:59.601429",
      "reviewNote": "Take this first",
      "version": 2,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ]
    },
    {
      "id": 2,
      "rank": 2,
      "moduleId": 4,
      "module": "e-Procurement & GeM",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "CORRECTION_NEEDED",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Public Procurement from level 0 to 3 (important), closing 6 of 16 gap points (37.5%). Your certificate needs correction. Part of this gap has not been assessed, so confirm the current level first.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course e-Procurement & GeM.",
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 1,
      "skills": [
        {
          "skillId": 4,
          "skill": "Public Procurement",
          "fromLevel": 0,
          "toLevel": 3,
          "importance": 2,
          "points": 6
        }
      ]
    }
  ]
}
```

### `GET /api/recommendations`

Review list: current recommendations with `status` (default `PROPOSED`).

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Parameters:** `status` (query, PROPOSED \| APPROVED \| REJECTED, default PROPOSED), `page` (query, integer, default 0), `size` (query, integer, default 20)
- **Response:** `PageResponsePendingRecommendationResponse`

Example: `GET /api/recommendations?status=PROPOSED  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 1,
      "runId": 1,
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "rank": 1,
      "score": 37.5,
      "readiness": "IN_PROGRESS",
      "status": "PROPOSED",
      "explanation": "Raises Financial Rules from level 2 to 4 (essential), closing 6 of 16 gap points (37.5%). You have already started it.",
      "createdAt": "2026-11-29T21:37:58.907274",
      "version": 1
    },
    {
      "id": 2,
      "runId": 1,
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "moduleId": 4,
      "module": "e-Procurement & GeM",
      "rank": 2,
      "score": 37.5,
      "readiness": "CORRECTION_NEEDED",
      "status": "PROPOSED",
      "explanation": "Raises Public Procurement from level 0 to 3 (important), closing 6 of 16 gap points (37.5%). Your certificate needs correction. Part of this gap has not been assessed, so confirm the current level first.",
      "createdAt": "2026-11-29T21:37:58.907274",
      "version": 1
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 4,
  "totalPages": 1
}
```

### `POST /api/recommendations/{id}/review`

Approve or reject. `assign: true` also enrolls the employee (optional `dueDate`).

- **Role:** Officer, not for themself
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed, 404 missing, or someone else's, 409 conflicts with current data
- **Notes:** Send the `version` shown. `note` is required to reject (max 500). 409: changed, or a newer run exists.
- **Parameters:** `id` (path, integer, required)
- **Request body:** `ReviewDecisionRequest`
- **Response:** `RecommendationRunResponse`

Example: `POST /api/recommendations/1/review  (as DEMO-ADMIN)` → 200

Request:

```json
{
  "decision": "APPROVED",
  "note": "Take this first",
  "version": 1,
  "assign": true
}
```

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:37:58.907274",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "outdated": false,
  "formulaVersion": "recommendation-v1",
  "gapScore": 72.7,
  "coverage": 33.3,
  "gapPoints": 16,
  "maximumPoints": 22,
  "summary": "16 of 22 weighted points are missing (72.7%). 1 of 3 required skills have been assessed. 4 course(s) can close part of the gap.",
  "ai": {
    "status": "READY",
    "source": "MOCK",
    "model": "mock-1",
    "promptVersion": "explain-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "gaps": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "requiredLevel": 4,
      "currentLevel": 2,
      "importance": 3,
      "evidence": "VERIFIED",
      "bestCourseLevel": 4
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "requiredLevel": 3,
      "currentLevel": 0,
      "importance": 2,
      "evidence": "UNASSESSED",
      "bestCourseLevel": 3
    }
  ],
  "recommendations": [
    {
      "id": 1,
      "rank": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "IN_PROGRESS",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Financial Rules from level 2 to 4 (essential), closing 6 of 16 gap points (37.5%). You have already started it.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "status": "APPROVED",
      "reviewedByName": "Demo Reporting Officer",
      "reviewedAt": "2026-11-29T21:37:59.601429",
      "reviewNote": "Take this first",
      "version": 2,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ]
    },
    {
      "id": 2,
      "rank": 2,
      "moduleId": 4,
      "module": "e-Procurement & GeM",
      "score": 37.5,
      "pointsClosed": 6,
      "readiness": "CORRECTION_NEEDED",
      "assigned": false,
      "requiresFirst": [],
      "explanation": "Raises Public Procurement from level 0 to 3 (important), closing 6 of 16 gap points (37.5%). Your certificate needs correction. Part of this gap has not been assessed, so confirm the current level first.",
      "aiExplanation": "Test text from the mock provider, not AI. About the course e-Procurement & GeM.",
      "status": "PROPOSED",
      "reviewedByName": null,
      "reviewedAt": null,
      "reviewNote": null,
      "version": 1,
      "skills": [
        {
          "skillId": 4,
          "skill": "Public Procurement",
          "fromLevel": 0,
          "toLevel": 3,
          "importance": 2,
          "points": 6
        }
      ]
    }
  ]
}
```

## Learning roadmaps


### `POST /api/employees/{employeeId}/roadmaps`

Creates a new current roadmap. `guidance=false` skips model text.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's, 409 conflicts with current data, 429 too many requests
- **Notes:** 201.
- **Parameters:** `employeeId` (path, string, required), `guidance` (query, boolean, default True)
- **Response:** `RoadmapResponse`

Example: `POST /api/employees/DEMO-101/roadmaps  (as DEMO-101)` → 201

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:38:00.237121",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "formulaVersion": "roadmap-v1",
  "startScore": 72.7,
  "projectedScore": 0.0,
  "currentScore": 72.7,
  "completedSteps": 0,
  "overview": "3 course(s). Completing them all, with approved certificates, would move the gap score from 72.7% to 0%.",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": null,
    "promptVersion": null,
    "note": null,
    "text": null
  },
  "status": "PROPOSED",
  "reviewedByName": null,
  "reviewedAt": null,
  "reviewNote": null,
  "version": 0,
  "targets": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "startLevel": 2,
      "currentLevel": 2,
      "requiredLevel": 4,
      "projectedLevel": 4,
      "importance": 3
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "startLevel": 0,
      "currentLevel": 0,
      "requiredLevel": 3,
      "projectedLevel": 3,
      "importance": 2
    }
  ],
  "steps": [
    {
      "step": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ],
      "scoreAfter": 45.5,
      "milestone": "After step 1: Financial Rules at level 4; gap score 45.5%.",
      "outcome": "An approved certificate raises Financial Rules at level 4.",
      "guidance": null,
      "progress": "IN_PROGRESS"
    },
    {
      "step": 2,
      "moduleId": 6,
      "module": "Cyber Security Awareness",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 1,
          "skill": "Cyber Security",
          "fromLevel": 0,
          "toLevel": 2,
          "importance": 2,
          "points": 4
        }
      ],
      "scoreAfter": 27.3,
      "milestone": "After step 2: Cyber Security at level 2; gap score 27.3%.",
      "outcome": "An approved certificate raises Cyber Security at level 2.",
      "guidance": null,
      "progress": "IN_PROGRESS"
    }
  ]
}
```

### `GET /api/employees/{employeeId}/roadmaps/latest`

The current roadmap with today's progress.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Notes:** Employees get 404 when the current one was rejected.
- **Parameters:** `employeeId` (path, string, required)
- **Response:** `RoadmapResponse`

Example: `GET /api/employees/DEMO-101/roadmaps/latest  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:38:00.237121",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "formulaVersion": "roadmap-v1",
  "startScore": 72.7,
  "projectedScore": 0.0,
  "currentScore": 72.7,
  "completedSteps": 0,
  "overview": "3 course(s). Completing them all, with approved certificates, would move the gap score from 72.7% to 0%.",
  "ai": {
    "status": "READY",
    "source": "MOCK",
    "model": "mock-1",
    "promptVersion": "roadmap-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "status": "PROPOSED",
  "reviewedByName": null,
  "reviewedAt": null,
  "reviewNote": null,
  "version": 1,
  "targets": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "startLevel": 2,
      "currentLevel": 2,
      "requiredLevel": 4,
      "projectedLevel": 4,
      "importance": 3
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "startLevel": 0,
      "currentLevel": 0,
      "requiredLevel": 3,
      "projectedLevel": 3,
      "importance": 2
    }
  ],
  "steps": [
    {
      "step": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ],
      "scoreAfter": 45.5,
      "milestone": "After step 1: Financial Rules at level 4; gap score 45.5%.",
      "outcome": "An approved certificate raises Financial Rules at level 4.",
      "guidance": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "progress": "IN_PROGRESS"
    },
    {
      "step": 2,
      "moduleId": 6,
      "module": "Cyber Security Awareness",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 1,
          "skill": "Cyber Security",
          "fromLevel": 0,
          "toLevel": 2,
          "importance": 2,
          "points": 4
        }
      ],
      "scoreAfter": 27.3,
      "milestone": "After step 2: Cyber Security at level 2; gap score 27.3%.",
      "outcome": "An approved certificate raises Cyber Security at level 2.",
      "guidance": "Test text from the mock provider, not AI. About the course Cyber Security Awareness.",
      "progress": "IN_PROGRESS"
    }
  ]
}
```

### `GET /api/employees/{employeeId}/roadmaps`

History. Employees do not receive rejected ones.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `employeeId` (path, string, required), `page` (query, integer, default 0), `size` (query, integer, default 10)
- **Response:** `PageResponseRoadmapSummary`

Example: `GET /api/employees/DEMO-101/roadmaps  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 1,
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "createdAt": "2026-11-29T21:38:00.237121",
      "current": true,
      "status": "PROPOSED",
      "steps": 3,
      "startScore": 72.7,
      "projectedScore": 0.0,
      "version": 1
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

### `GET /api/roadmaps/{id}`

One roadmap. Poll while `ai.status` is `PENDING`.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `id` (path, integer, required)
- **Response:** `RoadmapResponse`

### `POST /api/roadmaps/{id}/guidance`

Asks for model text again.

- **Role:** Employee themself, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's, 409 conflicts with current data, 429 too many requests
- **Parameters:** `id` (path, integer, required)
- **Response:** `RoadmapResponse`

Example: `POST /api/roadmaps/1/guidance  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:38:00.237121",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "formulaVersion": "roadmap-v1",
  "startScore": 72.7,
  "projectedScore": 0.0,
  "currentScore": 72.7,
  "completedSteps": 0,
  "overview": "3 course(s). Completing them all, with approved certificates, would move the gap score from 72.7% to 0%.",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": "mock-1",
    "promptVersion": "roadmap-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "status": "APPROVED",
  "reviewedByName": "Demo Reporting Officer",
  "reviewedAt": "2026-11-29T21:38:00.331007",
  "reviewNote": null,
  "version": 3,
  "targets": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "startLevel": 2,
      "currentLevel": 2,
      "requiredLevel": 4,
      "projectedLevel": 4,
      "importance": 3
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "startLevel": 0,
      "currentLevel": 0,
      "requiredLevel": 3,
      "projectedLevel": 3,
      "importance": 2
    }
  ],
  "steps": [
    {
      "step": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ],
      "scoreAfter": 45.5,
      "milestone": "After step 1: Financial Rules at level 4; gap score 45.5%.",
      "outcome": "An approved certificate raises Financial Rules at level 4.",
      "guidance": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "progress": "IN_PROGRESS"
    },
    {
      "step": 2,
      "moduleId": 6,
      "module": "Cyber Security Awareness",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 1,
          "skill": "Cyber Security",
          "fromLevel": 0,
          "toLevel": 2,
          "importance": 2,
          "points": 4
        }
      ],
      "scoreAfter": 27.3,
      "milestone": "After step 2: Cyber Security at level 2; gap score 27.3%.",
      "outcome": "An approved certificate raises Cyber Security at level 2.",
      "guidance": "Test text from the mock provider, not AI. About the course Cyber Security Awareness.",
      "progress": "IN_PROGRESS"
    }
  ]
}
```

### `GET /api/roadmaps`

Review list by `status`.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Parameters:** `status` (query, PROPOSED \| APPROVED \| REJECTED, default PROPOSED), `page` (query, integer, default 0), `size` (query, integer, default 20)
- **Response:** `PageResponseRoadmapSummary`

Example: `GET /api/roadmaps?status=PROPOSED  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 1,
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "department": "Agriculture (Horticulture)",
      "createdAt": "2026-11-29T21:38:00.237121",
      "current": true,
      "status": "PROPOSED",
      "steps": 3,
      "startScore": 72.7,
      "projectedScore": 0.0,
      "version": 1
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### `POST /api/roadmaps/{id}/review`

Approve or reject the whole plan.

- **Role:** Officer, not for themself
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed, 404 missing, or someone else's, 409 conflicts with current data
- **Notes:** `assign` is refused here.
- **Parameters:** `id` (path, integer, required)
- **Request body:** `ReviewDecisionRequest`
- **Response:** `RoadmapResponse`

Example: `POST /api/roadmaps/1/review  (as DEMO-ADMIN)` → 200

Request:

```json
{
  "decision": "APPROVED",
  "version": 1
}
```

Response (long lists shortened):

```json
{
  "id": 1,
  "employeeId": "DEMO-101",
  "employeeName": "Asha Verma",
  "jobRole": "Accounts Officer",
  "createdAt": "2026-11-29T21:38:00.237121",
  "generatedById": "DEMO-101",
  "generatedByName": "Asha Verma",
  "current": true,
  "formulaVersion": "roadmap-v1",
  "startScore": 72.7,
  "projectedScore": 0.0,
  "currentScore": 72.7,
  "completedSteps": 0,
  "overview": "3 course(s). Completing them all, with approved certificates, would move the gap score from 72.7% to 0%.",
  "ai": {
    "status": "READY",
    "source": "MOCK",
    "model": "mock-1",
    "promptVersion": "roadmap-v1",
    "note": null,
    "text": "Test text from the mock provider, not AI."
  },
  "status": "APPROVED",
  "reviewedByName": "Demo Reporting Officer",
  "reviewedAt": "2026-11-29T21:38:00.331007",
  "reviewNote": null,
  "version": 2,
  "targets": [
    {
      "skillId": 5,
      "skill": "Financial Rules",
      "startLevel": 2,
      "currentLevel": 2,
      "requiredLevel": 4,
      "projectedLevel": 4,
      "importance": 3
    },
    {
      "skillId": 4,
      "skill": "Public Procurement",
      "startLevel": 0,
      "currentLevel": 0,
      "requiredLevel": 3,
      "projectedLevel": 3,
      "importance": 2
    }
  ],
  "steps": [
    {
      "step": 1,
      "moduleId": 7,
      "module": "Treasury Integration Systems",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 5,
          "skill": "Financial Rules",
          "fromLevel": 2,
          "toLevel": 4,
          "importance": 3,
          "points": 6
        }
      ],
      "scoreAfter": 45.5,
      "milestone": "After step 1: Financial Rules at level 4; gap score 45.5%.",
      "outcome": "An approved certificate raises Financial Rules at level 4.",
      "guidance": "Test text from the mock provider, not AI. About the course Treasury Integration Systems.",
      "progress": "IN_PROGRESS"
    },
    {
      "step": 2,
      "moduleId": 6,
      "module": "Cyber Security Awareness",
      "requiresFirst": [],
      "prerequisiteOnly": false,
      "skills": [
        {
          "skillId": 1,
          "skill": "Cyber Security",
          "fromLevel": 0,
          "toLevel": 2,
          "importance": 2,
          "points": 4
        }
      ],
      "scoreAfter": 27.3,
      "milestone": "After step 2: Cyber Security at level 2; gap score 27.3%.",
      "outcome": "An approved certificate raises Cyber Security at level 2.",
      "guidance": "Test text from the mock provider, not AI. About the course Cyber Security Awareness.",
      "progress": "IN_PROGRESS"
    }
  ]
}
```

## Workforce intelligence and insights


### `GET /api/workforce/metrics`

All calculated organisation figures. No model involved.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Response:** `WorkforceMetricsResponse`

Example: `GET /api/workforce/metrics  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "employeesByStatus": {
    "NO_ACCOUNT": 0,
    "PENDING": 1,
    "ACTIVE": 5,
    "REJECTED": 0,
    "DISABLED": 0
  },
  "skillTotals": {
    "employees": 5,
    "employeesScored": 4,
    "employeesWithoutRequirements": 1,
    "averageScore": 70.2,
    "coverage": 30.0
  },
  "departmentsByGap": [
    {
      "departmentId": 7,
      "department": "Agriculture",
      "employees": 2,
      "employeesScored": 1,
      "employeesWithoutRequirements": 1,
      "averageScore": 100.0,
      "coverage": 0.0
    },
    {
      "departmentId": 2,
      "department": "Agriculture (Horticulture)",
      "employees": 1,
      "employeesScored": 1,
      "employeesWithoutRequirements": 0,
      "averageScore": 72.7,
      "coverage": 33.3
    }
  ],
  "departmentsByLowestCoverage": [
    {
      "departmentId": 7,
      "department": "Agriculture",
      "employees": 2,
      "employeesScored": 1,
      "employeesWithoutRequirements": 1,
      "averageScore": 100.0,
      "coverage": 0.0
    },
    {
      "departmentId": 2,
      "department": "Agriculture (Horticulture)",
      "employees": 1,
      "employeesScored": 1,
      "employeesWithoutRequirements": 0,
      "averageScore": 72.7,
      "coverage": 33.3
    }
  ],
  "prioritySkills": [
    {
      "skillId": 2,
      "skill": "Data Privacy",
      "category": "Digital",
      "employeesRequired": 2,
      "employeesBelow": 2,
      "employeesUnassessed": 2,
      "gapPoints": 15,
      "coverage": 0.0
    },
    {
      "skillId": 3,
      "skill": "Office Automation",
      "category": "Digital",
      "employeesRequired": 2,
      "employeesBelow": 2,
      "employeesUnassessed": 2,
      "gapPoints": 8,
      "coverage": 0.0
    }
  ],
  "skillDistribution": [
    {
      "skillId": 1,
      "skill": "Cyber Security",
      "employeesRequired": 2,
      "atLevel": [
        1
      ]
    },
    {
      "skillId": 2,
      "skill": "Data Privacy",
      "employeesRequired": 2,
      "atLevel": [
        2
      ]
    }
  ],
  "courseImpact": [
    {
      "moduleId": 1,
      "module": "Data Privacy Compliance",
      "gapPoints": 15,
      "employeesHelped": 2
    },
    {
      "moduleId": 5,
      "module": "Office Automation & e-Office",
      "gapPoints": 8,
      "employeesHelped": 2
    }
  ],
  "skillsCoursesCannotClose": [
    {
      "skillId": 1,
      "skill": "Cyber Security",
      "employeesAffected": 1,
      "bestCourseLevel": 3
    }
  ],
  "training": {
    "employeesWithMandatory": 5,
    "employeesCompliant": 0,
    "percentEmployeesCompliant": 0.0,
    "mandatoryAssignments": 7,
    "mandatoryCompleted": 0,
    "percentMandatoryCompleted": 0.0,
    "overdue": 1,
    "modulesLowestFirst": [
      {
        "name": "Cyber Security Awareness",
        "assigned": 5,
        "completed": 0,
        "percentCompleted": 0.0,
        "overdue": 0
      },
      {
        "name": "Data Privacy Compliance",
        "assigned": 1,
        "completed": 0,
        "percentCompleted": 0.0,
        "overdue": 0
      }
    ],
    "departments": [
      {
        "name": "Agriculture",
        "assigned": 3,
        "completed": 0,
        "percentCompleted": 0.0,
        "overdue": 0
      },
      {
        "name": "Agriculture (Horticulture)",
        "assigned": 4,
        "completed": 1,
        "percentCompleted": 25.0,
        "overdue": 0
      }
    ]
  },
  "trainingFollowUp": [
    {
      "moduleId": 3,
      "module": "Financial Rules & Procedures",
      "approvedCompletions": 2,
      "verifiedAfterwards": 0,
      "confirmedAtTaughtLevel": 0
    },
    {
      "moduleId": 5,
      "module": "Office Automation & e-Office",
      "approvedCompletions": 3,
      "verifiedAfterwards": 0,
      "confirmedAtTaughtLevel": 0
    }
  ],
  "notes": [
    "Skills with no verified level or approved training count as level 0. Check coverage before reading a gap score.",
    "Training follow-up shows what officers verified after a certificate. It does not prove that the course caused the level."
  ]
}
```

### `POST /api/workforce/insights`

Saves facts and rule findings; adds model findings afterwards. `interpret=false` skips them.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed, 429 too many requests
- **Notes:** 201.
- **Parameters:** `interpret` (query, boolean, default True)
- **Response:** `WorkforceInsightResponse`

Example: `POST /api/workforce/insights  (as DEMO-ADMIN)` → 201

Response (long lists shortened):

```json
{
  "id": 1,
  "createdAt": "2026-11-29T21:38:00.453682",
  "generatedByName": "Demo Reporting Officer",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": null,
    "promptVersion": null,
    "note": null,
    "text": null
  },
  "facts": [
    {
      "id": "org.skills",
      "statement": "Organisation: average skill gap score 70.2% across 4 scored employees; 30% of required skills are assessed."
    },
    {
      "id": "department.gap.1",
      "statement": "Agriculture: average skill gap score 100% across 1 scored employee(s); 0% assessed."
    }
  ],
  "findings": [
    {
      "title": "Assess skills before drawing conclusions",
      "interpretation": "Only part of the required skills has been assessed, and the rest count as level 0.",
      "suggestedAction": "Ask reporting officers to verify skill levels, starting with essential skills.",
      "factIds": [
        "org.skills"
      ],
      "source": "RULES"
    },
    {
      "title": "Largest department gap: Agriculture",
      "interpretation": "This department has the highest gap score, but much of it has not been assessed.",
      "suggestedAction": "Verify skill levels in this department, then plan training.",
      "factIds": [
        "department.gap.1"
      ],
      "source": "RULES"
    }
  ]
}
```

### `GET /api/workforce/insights`

History, newest first.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed
- **Parameters:** `page` (query, integer, default 0), `size` (query, integer, default 10)
- **Response:** `PageResponseWorkforceInsightSummary`

Example: `GET /api/workforce/insights  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 1,
      "createdAt": "2026-11-29T21:38:00.453682",
      "generatedByName": "Demo Reporting Officer",
      "aiStatus": "READY"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

### `GET /api/workforce/insights/{id}`

One insight. Poll while `ai.status` is `PENDING`.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed, 404 missing, or someone else's
- **Parameters:** `id` (path, integer, required)
- **Response:** `WorkforceInsightResponse`

Example: `GET /api/workforce/insights/1  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "createdAt": "2026-11-29T21:38:00.453682",
  "generatedByName": "Demo Reporting Officer",
  "ai": {
    "status": "READY",
    "source": "MOCK",
    "model": "mock-1",
    "promptVersion": "insights-v1",
    "note": null,
    "text": null
  },
  "facts": [
    {
      "id": "org.skills",
      "statement": "Organisation: average skill gap score 70.2% across 4 scored employees; 30% of required skills are assessed."
    },
    {
      "id": "department.gap.1",
      "statement": "Agriculture: average skill gap score 100% across 1 scored employee(s); 0% assessed."
    }
  ],
  "findings": [
    {
      "title": "Assess skills before drawing conclusions",
      "interpretation": "Only part of the required skills has been assessed, and the rest count as level 0.",
      "suggestedAction": "Ask reporting officers to verify skill levels, starting with essential skills.",
      "factIds": [
        "org.skills"
      ],
      "source": "RULES"
    },
    {
      "title": "Largest department gap: Agriculture",
      "interpretation": "This department has the highest gap score, but much of it has not been assessed.",
      "suggestedAction": "Verify skill levels in this department, then plan training.",
      "factIds": [
        "department.gap.1"
      ],
      "source": "RULES"
    }
  ]
}
```

### `POST /api/workforce/insights/{id}/interpretation`

Asks for model findings again.

- **Role:** Officer
- **Errors:** 401 not signed in, 403 role not allowed, 404 missing, or someone else's, 409 conflicts with current data, 429 too many requests
- **Parameters:** `id` (path, integer, required)
- **Response:** `WorkforceInsightResponse`

Example: `POST /api/workforce/insights/1/interpretation  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "id": 1,
  "createdAt": "2026-11-29T21:38:00.453682",
  "generatedByName": "Demo Reporting Officer",
  "ai": {
    "status": "PENDING",
    "source": "RULES",
    "model": "mock-1",
    "promptVersion": "insights-v1",
    "note": null,
    "text": null
  },
  "facts": [
    {
      "id": "org.skills",
      "statement": "Organisation: average skill gap score 70.2% across 4 scored employees; 30% of required skills are assessed."
    },
    {
      "id": "department.gap.1",
      "statement": "Agriculture: average skill gap score 100% across 1 scored employee(s); 0% assessed."
    }
  ],
  "findings": [
    {
      "title": "Assess skills before drawing conclusions",
      "interpretation": "Only part of the required skills has been assessed, and the rest count as level 0.",
      "suggestedAction": "Ask reporting officers to verify skill levels, starting with essential skills.",
      "factIds": [
        "org.skills"
      ],
      "source": "RULES"
    },
    {
      "title": "Largest department gap: Agriculture",
      "interpretation": "This department has the highest gap score, but much of it has not been assessed.",
      "suggestedAction": "Verify skill levels in this department, then plan training.",
      "factIds": [
        "department.gap.1"
      ],
      "source": "RULES"
    }
  ]
}
```

## Assistant


### `GET /api/assistant/status`

`mode`: `ai`, `mock` or `offline`.

- **Role:** Any signed-in user
- **Errors:** 401 not signed in
- **Response:** `AssistantStatus`

Example: `GET /api/assistant/status  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "mode": "mock",
  "model": "mock-1"
}
```

### `POST /api/assistant/chat`

One question. History is kept by the browser.

- **Role:** Any signed-in user
- **Errors:** 400 invalid input, 401 not signed in, 429 too many requests
- **Notes:** `message` max 2000 characters; `history` max 20 turns of 4000. Limits: 20 a minute, 100 in 24 hours. `notice` is set when the model could not answer and basic mode did.
- **Request body:** `ChatRequest`
- **Response:** `ChatResponse`

Example: `POST /api/assistant/chat  (as DEMO-101)` → 200

Request:

```json
{
  "message": "What are my biggest skill gaps?",
  "history": []
}
```

Response (long lists shortened):

```json
{
  "reply": "Test text from the mock provider, not AI. Tool results received: 1.",
  "mode": "mock",
  "notice": null,
  "toolsUsed": [
    "get_skill_gaps"
  ]
}
```

## History


### `GET /api/training-records/{id}/history`

Every decision about one record, newest first.

- **Role:** Record owner, or officer
- **Errors:** 401 not signed in, 404 missing, or someone else's
- **Parameters:** `id` (path, integer, required), `page` (query, integer, default 0), `size` (query, integer, default 50)
- **Response:** `PageResponseAuditEventResponse`

Example: `GET /api/training-records/1/history  (as DEMO-101)` → 200

Response (long lists shortened):

```json
{
  "items": [],
  "page": 0,
  "size": 50,
  "totalElements": 0,
  "totalPages": 0
}
```

### `GET /api/audit-events`

All changes. Filters: `employeeId`, `entityType`, `entityId`, `action`, `page`, `size`.

- **Role:** Officer
- **Errors:** 400 invalid input, 401 not signed in, 403 role not allowed
- **Parameters:** `employeeId` (query, string), `entityType` (query, EMPLOYEE \| TRAINING_RECORD \| ENROLLMENT \| TRAINING_RULE \| TRAINING_MODULE \| RECOMMENDATION_RUN \| RECOMMENDATION \| ROADMAP \| INSIGHT), `entityId` (query, string), `action` (query, ACCOUNT_REGISTERED \| ACCOUNT_APPROVED \| ACCOUNT_REJECTED \| ACCOUNT_PROVISIONED \| ACCOUNT_DISABLED \| PASSWORD_CHANGED \| EMPLOYEE_CREATED \| EMPLOYEE_UPDATED \| RECORD_CREATED \| CERTIFICATE_SUBMITTED \| RECORD_APPROVED \| RECORD_REJECTED \| RECORD_DELETED \| SKILL_VERIFIED \| ENROLLMENT_CREATED \| ENROLLMENT_CANCELLED \| TRAINING_RULE_CREATED \| TRAINING_RULE_UPDATED \| TRAINING_RULE_DELETED \| PREREQUISITES_CHANGED \| RECOMMENDATIONS_GENERATED \| RECOMMENDATION_REVIEWED \| ROADMAP_GENERATED \| ROADMAP_REVIEWED \| INSIGHT_GENERATED), `page` (query, integer, default 0), `size` (query, integer, default 20)
- **Response:** `PageResponseAuditEventResponse`

Example: `GET /api/audit-events?employeeId=DEMO-101&size=3  (as DEMO-ADMIN)` → 200

Response (long lists shortened):

```json
{
  "items": [
    {
      "id": 6,
      "occurredAt": "2026-11-29T21:38:00.332555",
      "actorId": "DEMO-ADMIN",
      "actorName": "Demo Reporting Officer",
      "action": "ROADMAP_REVIEWED",
      "entityType": "ROADMAP",
      "entityId": "1",
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "details": "decision=APPROVED"
    },
    {
      "id": 5,
      "occurredAt": "2026-11-29T21:38:00.250157",
      "actorId": "DEMO-101",
      "actorName": "Asha Verma",
      "action": "ROADMAP_GENERATED",
      "entityType": "ROADMAP",
      "entityId": "1",
      "employeeId": "DEMO-101",
      "employeeName": "Asha Verma",
      "details": "3 step(s); formula roadmap-v1"
    }
  ],
  "page": 0,
  "size": 3,
  "totalElements": 5,
  "totalPages": 2
}
```

## Types

Generated from the running API. `required` and limits are what the server validates.


### AiStatusResponse

| Field | Type | Validation |
|---|---|---|
| `assistant` | AssistantStatus |  |
| `generation` | Generation |  |

### AiUsageResponse

| Field | Type | Validation |
|---|---|---|
| `days` | integer |  |
| `calls` | integer |  |
| `inputTokens` | integer |  |
| `outputTokens` | integer |  |
| `estimatedCostUsd` | number |  |
| `unpricedCalls` | integer |  |
| `tokensLast24Hours` | integer |  |
| `dailyTokenBudget` | integer |  |
| `breakdown` | AiUsageRow[] |  |

### AiUsageRow

| Field | Type | Validation |
|---|---|---|
| `feature` | ASSISTANT \| RECOMMENDATION_EXPLANATION \| ROADMAP_NARRATIVE \| WORKFORCE_INSIGHT |  |
| `provider` | string |  |
| `model` | string |  |
| `outcome` | SUCCESS \| FAILED \| REJECTED \| FALLBACK |  |
| `calls` | integer |  |
| `inputTokens` | integer |  |
| `outputTokens` | integer |  |
| `estimatedCostUsd` | number |  |
| `pricedCalls` | integer |  |

### AssistantStatus

| Field | Type | Validation |
|---|---|---|
| `mode` | string |  |
| `model` | string |  |

### AuditEventResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `occurredAt` | date-time |  |
| `actorId` | string |  |
| `actorName` | string |  |
| `action` | ACCOUNT_REGISTERED \| ACCOUNT_APPROVED \| ACCOUNT_REJECTED \| ACCOUNT_PROVISIONED \| ACCOUNT_DISABLED \| PASSWORD_CHANGED \| EMPLOYEE_CREATED \| EMPLOYEE_UPDATED \| RECORD_CREATED \| CERTIFICATE_SUBMITTED \| RECORD_APPROVED \| RECORD_REJECTED \| RECORD_DELETED \| SKILL_VERIFIED \| ENROLLMENT_CREATED \| ENROLLMENT_CANCELLED \| TRAINING_RULE_CREATED \| TRAINING_RULE_UPDATED \| TRAINING_RULE_DELETED \| PREREQUISITES_CHANGED \| RECOMMENDATIONS_GENERATED \| RECOMMENDATION_REVIEWED \| ROADMAP_GENERATED \| ROADMAP_REVIEWED \| INSIGHT_GENERATED |  |
| `entityType` | EMPLOYEE \| TRAINING_RECORD \| ENROLLMENT \| TRAINING_RULE \| TRAINING_MODULE \| RECOMMENDATION_RUN \| RECOMMENDATION \| ROADMAP \| INSIGHT |  |
| `entityId` | string |  |
| `employeeId` | string |  |
| `employeeName` | string |  |
| `details` | string |  |

### ChatRequest

| Field | Type | Validation |
|---|---|---|
| `message` | string | required, max length 2000 |
| `history` | ChatTurn[] | max items 20 |

### ChatResponse

| Field | Type | Validation |
|---|---|---|
| `reply` | string |  |
| `mode` | string |  |
| `notice` | string |  |
| `toolsUsed` | string[] |  |

### ChatTurn

| Field | Type | Validation |
|---|---|---|
| `role` | user \| assistant | required |
| `content` | string | required, max length 4000 |

### Closes

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `fromLevel` | integer |  |
| `toLevel` | integer |  |
| `importance` | integer |  |
| `points` | integer |  |

### Completion

| Field | Type | Validation |
|---|---|---|
| `name` | string |  |
| `assigned` | integer |  |
| `completed` | integer |  |
| `percentCompleted` | number |  |
| `overdue` | integer |  |

### CourseImpact

| Field | Type | Validation |
|---|---|---|
| `moduleId` | integer |  |
| `module` | string |  |
| `gapPoints` | integer |  |
| `employeesHelped` | integer |  |

### CourseShortfall

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `employeesAffected` | integer |  |
| `bestCourseLevel` | integer |  |

### DepartmentGap

| Field | Type | Validation |
|---|---|---|
| `departmentId` | integer |  |
| `department` | string |  |
| `employees` | integer |  |
| `employeesScored` | integer |  |
| `employeesWithoutRequirements` | integer |  |
| `averageScore` | number |  |
| `coverage` | number |  |

### Fact

| Field | Type | Validation |
|---|---|---|
| `id` | string |  |
| `statement` | string |  |

### Finding

| Field | Type | Validation |
|---|---|---|
| `title` | string |  |
| `interpretation` | string |  |
| `suggestedAction` | string |  |
| `factIds` | string[] |  |
| `source` | RULES \| AI \| MOCK |  |

### FollowUp

| Field | Type | Validation |
|---|---|---|
| `moduleId` | integer |  |
| `module` | string |  |
| `approvedCompletions` | integer |  |
| `verifiedAfterwards` | integer |  |
| `confirmedAtTaughtLevel` | integer |  |

### Gap

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `requiredLevel` | integer |  |
| `currentLevel` | integer |  |
| `importance` | integer |  |
| `evidence` | VERIFIED \| TRAINING \| SELF_ONLY \| UNASSESSED |  |
| `bestCourseLevel` | integer |  |

### Generation

| Field | Type | Validation |
|---|---|---|
| `available` | boolean |  |
| `provider` | string |  |
| `model` | string |  |
| `reason` | string |  |

### Item

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer | required |
| `level` | integer | required, min 1, max 5 |

### Line

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `category` | string |  |
| `requiredLevel` | integer |  |
| `importance` | integer |  |
| `selfLevel` | integer |  |
| `verifiedLevel` | integer |  |
| `verifiedBy` | string |  |
| `trainingLevel` | integer |  |
| `trainingModule` | string |  |
| `currentLevel` | integer |  |

### ModuleSkillResponse

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `level` | integer |  |

### NarrativeResponse

| Field | Type | Validation |
|---|---|---|
| `status` | NOT_REQUESTED \| PENDING \| READY \| FAILED \| UNAVAILABLE |  |
| `source` | RULES \| AI \| MOCK |  |
| `model` | string |  |
| `promptVersion` | string |  |
| `note` | string |  |
| `text` | string |  |

### OrganisationGapResponse

| Field | Type | Validation |
|---|---|---|
| `totals` | Totals |  |
| `departments` | DepartmentGap[] |  |
| `skills` | SkillTotal[] |  |
| `employees` | Person[] |  |

### PageResponseAuditEventResponse

| Field | Type | Validation |
|---|---|---|
| `items` | AuditEventResponse[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PageResponsePendingRecommendationResponse

| Field | Type | Validation |
|---|---|---|
| `items` | PendingRecommendationResponse[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PageResponseRecommendationRunSummary

| Field | Type | Validation |
|---|---|---|
| `items` | RecommendationRunSummary[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PageResponseRoadmapSummary

| Field | Type | Validation |
|---|---|---|
| `items` | RoadmapSummary[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PageResponseSkillCandidateResponse

| Field | Type | Validation |
|---|---|---|
| `items` | SkillCandidateResponse[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PageResponseWorkforceInsightSummary

| Field | Type | Validation |
|---|---|---|
| `items` | WorkforceInsightSummary[] |  |
| `page` | integer |  |
| `size` | integer |  |
| `totalElements` | integer |  |
| `totalPages` | integer |  |

### PendingRecommendationResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `runId` | integer |  |
| `employeeId` | string |  |
| `employeeName` | string |  |
| `department` | string |  |
| `moduleId` | integer |  |
| `module` | string |  |
| `rank` | integer |  |
| `score` | number |  |
| `readiness` | READY \| IN_PROGRESS \| CORRECTION_NEEDED \| NEEDS_PREREQUISITES \| UNDER_REVIEW \| PREREQUISITE_UNAVAILABLE |  |
| `status` | PROPOSED \| APPROVED \| REJECTED |  |
| `explanation` | string |  |
| `createdAt` | date-time |  |
| `version` | integer |  |

### Person

| Field | Type | Validation |
|---|---|---|
| `employeeId` | string |  |
| `name` | string |  |
| `department` | string |  |
| `jobRole` | string |  |
| `score` | number |  |
| `gapPoints` | integer |  |
| `skillsBelow` | integer |  |
| `coverage` | number |  |

### PrerequisiteResponse

| Field | Type | Validation |
|---|---|---|
| `moduleId` | integer |  |
| `module` | string |  |
| `active` | boolean |  |

### PrerequisitesRequest

| Field | Type | Validation |
|---|---|---|
| `moduleIds` | integer[] | required, max items 10 |

### RecommendationRunResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `employeeId` | string |  |
| `employeeName` | string |  |
| `jobRole` | string |  |
| `createdAt` | date-time |  |
| `generatedById` | string |  |
| `generatedByName` | string |  |
| `current` | boolean |  |
| `outdated` | boolean |  |
| `formulaVersion` | string |  |
| `gapScore` | number |  |
| `coverage` | number |  |
| `gapPoints` | integer |  |
| `maximumPoints` | integer |  |
| `summary` | string |  |
| `ai` | NarrativeResponse |  |
| `gaps` | Gap[] |  |
| `recommendations` | Item[] |  |

### RecommendationRunSummary

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `createdAt` | date-time |  |
| `generatedByName` | string |  |
| `current` | boolean |  |
| `gapScore` | number |  |
| `recommendations` | integer |  |
| `approved` | integer |  |
| `rejected` | integer |  |
| `aiStatus` | NOT_REQUESTED \| PENDING \| READY \| FAILED \| UNAVAILABLE |  |

### ReviewDecisionRequest

| Field | Type | Validation |
|---|---|---|
| `decision` | PROPOSED \| APPROVED \| REJECTED | required |
| `note` | string | max length 500 |
| `version` | integer | required |
| `assign` | boolean |  |
| `dueDate` | date |  |

### RoadmapResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `employeeId` | string |  |
| `employeeName` | string |  |
| `jobRole` | string |  |
| `createdAt` | date-time |  |
| `generatedById` | string |  |
| `generatedByName` | string |  |
| `current` | boolean |  |
| `formulaVersion` | string |  |
| `startScore` | number |  |
| `projectedScore` | number |  |
| `currentScore` | number |  |
| `completedSteps` | integer |  |
| `overview` | string |  |
| `ai` | NarrativeResponse |  |
| `status` | PROPOSED \| APPROVED \| REJECTED |  |
| `reviewedByName` | string |  |
| `reviewedAt` | date-time |  |
| `reviewNote` | string |  |
| `version` | integer |  |
| `targets` | Target[] |  |
| `steps` | Step[] |  |

### RoadmapSummary

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `employeeId` | string |  |
| `employeeName` | string |  |
| `department` | string |  |
| `createdAt` | date-time |  |
| `current` | boolean |  |
| `status` | PROPOSED \| APPROVED \| REJECTED |  |
| `steps` | integer |  |
| `startScore` | number |  |
| `projectedScore` | number |  |
| `version` | integer |  |

### SkillCandidateResponse

| Field | Type | Validation |
|---|---|---|
| `employeeId` | string |  |
| `name` | string |  |
| `department` | string |  |
| `jobRole` | string |  |
| `requiredLevel` | integer |  |
| `currentLevel` | integer |  |
| `gap` | integer |  |
| `importance` | integer |  |
| `gapPoints` | integer |  |
| `evidence` | VERIFIED \| TRAINING \| SELF_ONLY \| UNASSESSED |  |

### SkillDistribution

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `employeesRequired` | integer |  |
| `atLevel` | integer[] |  |

### SkillGapResponse

| Field | Type | Validation |
|---|---|---|
| `employeeId` | string |  |
| `name` | string |  |
| `department` | string |  |
| `jobRole` | string |  |
| `summary` | Summary |  |
| `skills` | Gap[] |  |

### SkillLevelRequest

| Field | Type | Validation |
|---|---|---|
| `level` | integer | min 1, max 5 |

### SkillProfileResponse

| Field | Type | Validation |
|---|---|---|
| `employeeId` | string |  |
| `name` | string |  |
| `department` | string |  |
| `jobRole` | string |  |
| `skills` | Line[] |  |

### SkillRequirementResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `skillId` | integer |  |
| `skill` | string |  |
| `departmentId` | integer |  |
| `department` | string |  |
| `jobRoleId` | integer |  |
| `jobRole` | string |  |
| `requiredLevel` | integer |  |
| `importance` | integer |  |

### SkillTotal

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `category` | string |  |
| `employeesRequired` | integer |  |
| `employeesBelow` | integer |  |
| `employeesUnassessed` | integer |  |
| `gapPoints` | integer |  |
| `coverage` | number |  |

### Step

| Field | Type | Validation |
|---|---|---|
| `step` | integer |  |
| `moduleId` | integer |  |
| `module` | string |  |
| `requiresFirst` | string[] |  |
| `prerequisiteOnly` | boolean |  |
| `skills` | Closes[] |  |
| `scoreAfter` | number |  |
| `milestone` | string |  |
| `outcome` | string |  |
| `guidance` | string |  |
| `progress` | COMPLETED \| UNDER_REVIEW \| IN_PROGRESS \| CORRECTION_NEEDED \| NONE |  |

### Summary

| Field | Type | Validation |
|---|---|---|
| `score` | number |  |
| `coverage` | number |  |
| `requiredSkills` | integer |  |
| `skillsBelow` | integer |  |
| `assessedSkills` | integer |  |
| `gapPoints` | integer |  |
| `maximumPoints` | integer |  |
| `explanation` | string |  |

### Target

| Field | Type | Validation |
|---|---|---|
| `skillId` | integer |  |
| `skill` | string |  |
| `startLevel` | integer |  |
| `currentLevel` | integer |  |
| `requiredLevel` | integer |  |
| `projectedLevel` | integer |  |
| `importance` | integer |  |

### Totals

| Field | Type | Validation |
|---|---|---|
| `employees` | integer |  |
| `employeesScored` | integer |  |
| `employeesWithoutRequirements` | integer |  |
| `averageScore` | number |  |
| `coverage` | number |  |

### Training

| Field | Type | Validation |
|---|---|---|
| `employeesWithMandatory` | integer |  |
| `employeesCompliant` | integer |  |
| `percentEmployeesCompliant` | number |  |
| `mandatoryAssignments` | integer |  |
| `mandatoryCompleted` | integer |  |
| `percentMandatoryCompleted` | number |  |
| `overdue` | integer |  |
| `modulesLowestFirst` | Completion[] |  |
| `departments` | Completion[] |  |

### WorkforceInsightResponse

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `createdAt` | date-time |  |
| `generatedByName` | string |  |
| `ai` | NarrativeResponse |  |
| `facts` | Fact[] |  |
| `findings` | Finding[] |  |

### WorkforceInsightSummary

| Field | Type | Validation |
|---|---|---|
| `id` | integer |  |
| `createdAt` | date-time |  |
| `generatedByName` | string |  |
| `aiStatus` | NOT_REQUESTED \| PENDING \| READY \| FAILED \| UNAVAILABLE |  |

### WorkforceMetricsResponse

| Field | Type | Validation |
|---|---|---|
| `employeesByStatus` | map of integer |  |
| `skillTotals` | Totals |  |
| `departmentsByGap` | DepartmentGap[] |  |
| `departmentsByLowestCoverage` | DepartmentGap[] |  |
| `prioritySkills` | SkillTotal[] |  |
| `skillDistribution` | SkillDistribution[] |  |
| `courseImpact` | CourseImpact[] |  |
| `skillsCoursesCannotClose` | CourseShortfall[] |  |
| `training` | Training |  |
| `trainingFollowUp` | FollowUp[] |  |
| `notes` | string[] |  |

## Other existing endpoints

Unchanged in shape; full schemas are in [openapi.json](openapi.json).

| Request |
|---|
| `POST /api/auth/change-password` |
| `POST /api/auth/login` |
| `GET /api/auth/me` |
| `POST /api/auth/register` |
| `GET /api/dashboard` |
| `GET /api/departments` |
| `POST /api/departments` |
| `PUT /api/departments/{id}` |
| `DELETE /api/departments/{id}` |
| `GET /api/employees` |
| `POST /api/employees` |
| `GET /api/employees/{employeeId}` |
| `PUT /api/employees/{employeeId}` |
| `PUT /api/employees/{employeeId}/account` |
| `POST /api/employees/{employeeId}/approve` |
| `POST /api/employees/{employeeId}/disable` |
| `POST /api/employees/{employeeId}/reject` |
| `GET /api/employees/{employeeId}/training-plan` |
| `POST /api/enrollments` |
| `DELETE /api/enrollments/{id}` |
| `GET /api/instructors` |
| `POST /api/instructors` |
| `PUT /api/instructors/{id}` |
| `DELETE /api/instructors/{id}` |
| `GET /api/job-roles` |
| `POST /api/job-roles` |
| `PUT /api/job-roles/{id}` |
| `DELETE /api/job-roles/{id}` |
| `GET /api/mandatory-training` |
| `POST /api/mandatory-training` |
| `PUT /api/mandatory-training/{id}` |
| `DELETE /api/mandatory-training/{id}` |
| `GET /api/public/departments` |
| `POST /api/skill-requirements` |
| `PUT /api/skill-requirements/{id}` |
| `DELETE /api/skill-requirements/{id}` |
| `GET /api/skills` |
| `POST /api/skills` |
| `PUT /api/skills/{id}` |
| `DELETE /api/skills/{id}` |
| `GET /api/training-compliance` |
| `GET /api/training-modules` |
| `POST /api/training-modules` |
| `PUT /api/training-modules/{id}` |
| `DELETE /api/training-modules/{id}` |
| `PUT /api/training-modules/{moduleId}/skills` |
| `GET /api/training-records` |
| `POST /api/training-records` |
| `GET /api/training-records/{id}` |
| `PUT /api/training-records/{id}` |
| `DELETE /api/training-records/{id}` |
| `GET /api/training-records/{id}/certificate` |
| `POST /api/training-records/{id}/certificate` |
| `POST /api/training-records/{id}/review` |
| `GET /api/training-types` |
| `POST /api/training-types` |
| `PUT /api/training-types/{id}` |
| `DELETE /api/training-types/{id}` |
