# AI Architecture Audit

NextGen HRMS – Training and Learning Management Module. Last updated 30 November 2026. Detail is in the [implementation report](../PROJECT_IMPLEMENTATION_REPORT.md).

## 1. State at the first AI audit (commit `94ff38c`)

* The core HRMS was built; 77 backend and 32 frontend tests passed.
* AI was one read-only chat assistant (Claude directly from Java, or keyword matching).
* There were no gap scores, prerequisites, recommendations, roadmaps, insights, AI service or documents.
* In basic mode the assistant answered **none** of seven example questions; four got unrelated data presented as an answer.

## 2. Current state of each capability

| Capability | State | Evidence |
|---|---|---|
| Core HRMS (employees, departments, roles, records, certificates, assignments, sign-in) | Implemented and verified | Backend tests, browser scenarios |
| Skill profiles and requirements | Implemented and verified | `SkillTest` |
| Skill-gap analysis | Implemented and verified (API, assistant) | `SkillGapTest`, separate SQL comparison |
| Course prerequisites | Implemented and verified | `ModulePrerequisiteTest` |
| Recommendations, history, review | Implemented and verified (API) | `RecommendationTest`, evaluation |
| Learning roadmaps | Implemented and verified (API) | `RoadmapTest` |
| Workforce metrics and insights | Implemented and verified (API) | `WorkforceTest` |
| AI service and its integration | Implemented; verified with stand-ins | `ai-service/tests`, `AiServiceIntegrationTest`, Docker |
| Model-written text quality | **Not verified** | No live model used |
| Assistant tools | Implemented and verified | 16 tools; permission tests |
| AI usage, limits, cost estimates | Implemented and verified | `AiServiceIntegrationTest` |
| Audit history | Implemented and verified | `AuditAndPrivacyTest` |
| Training effectiveness | Partial | Only follow-up verifications; no assessments |
| Document retrieval (RAG) | Missing, by decision | No documents |
| Screens for skill gaps, prerequisites and the assistant | Implemented and verified | Frontend tests, browser checks in Chrome |
| Screens for recommendations, roadmaps, insights, history, AI usage | **Missing** | API contract provided |
| Docker Compose and CI | Implemented and verified with the mock provider | Local stack; CI workflow |
| Public deployment | Not done | – |

## 3. Previously reported defects, checked individually

| Defect | State | Where checked |
|---|---|---|
| Certificate replaced between review and approval | Fixed earlier | Review quotes the record version; workflow tests |
| Registration against an existing employee ID | Fixed earlier | `AuthenticationTest` |
| Dates judged in the wrong time zone | Fixed earlier | Configured zone; workflow tests |
| Lock-out affecting the real user | Improved now | Usual address exempt from the account-wide limit; `AuditAndPrivacyTest`. A first sign-in from a new address can still be delayed by an attack |
| Unlimited assistant history | Fixed earlier | 12,000 characters |
| Weak AI usage controls | Fixed now | Limits and budget stored in the database |
| No audit history | Fixed now | `audit_event` |
| Approved records deletable | Fixed earlier | Refused with 409 |
| Instructor email visible to employees | Fixed now | `AuditAndPrivacyTest` |
| Basic mode giving unrelated answers | Fixed | `AssistantInsightsTest` |
| Name and ID in the model instructions | Fixed now | `AnthropicProviderTest`. Officer record and directory tools still send names |
| Question time could exceed the proxy limit | Fixed now | 90-second budget |
| Vulnerable `opentelemetry-api` | Fixed now | Version raised |
| Web server upstream resolution and asset headers | Changed; **not verified in a container** | `frontend/nginx.conf` |
| Repository protection settings | Recommended | Owner action |

## 4. Architecture decision

| Criterion | A: Spring Boot only | B: Python owns AI and reads data | C: hybrid (chosen) |
|---|---|---|---|
| Maintainability | Good while small | Rules and permissions twice | One contract to keep in step |
| Complexity | Lowest | Highest | Medium |
| Scalability | With the HRMS | AI alone | AI alone |
| Latency | Lowest | Extra queries and hops | One internal hop |
| Security | One process | Two readers of employee data | Only Java reads data |
| Cost | Model use | Model use, most hosting | Model use, slightly more hosting |
| Testing | Java only | Database tests twice | Python tested without a database |
| Deployment | No change | Service with database access | One internal service |

**C was chosen.** A is rejected narrowly: it could deliver the features with less work, but model validation, prompts and evaluation are clearer as their own deployable. It remains an optional mode for the chat. B is rejected because two copies of permissions and rules would drift. No queue, service mesh or further services: the load does not justify them.

```mermaid
flowchart LR
    B[React] --> S[Spring Boot<br/>data, rules, permissions, history]
    S --> P[(PostgreSQL)]
    S -->|60 s signed token, minimal data| A[FastAPI<br/>prompts, schemas, grounding]
    A --> M[Claude API]
```

## 5. What is AI here, and what is not

| Calculated by rules | Written or chosen by a model |
|---|---|
| Current levels, gap scores, coverage | Recommendation explanations |
| Course ranking and readiness | Roadmap guidance |
| Roadmap order, milestones, projection | Insight interpretations and suggested actions |
| Workforce metrics and rule findings | Chat wording and which permitted tool to call |

No model is trained. There is no outcome data to train or validate a learned recommender.

## 6. Retrieval decision

Not built: no approved training documents exist, certificates must not be indexed, and the vector extension was unavailable in the development database. The extension plan is in report section 25.

## 7. Evidence and its limits

189 backend, 53 AI service and 123 frontend tests pass, and the browser journey passes with the mock provider and with no model. The full chain was exercised earlier with the Claude provider against a local stand-in and in Docker Compose; those two runs were not repeated for the current version. Recommendation relevance on 15 invented, developer-labelled cases: first choice 13 of 15, top-three precision 0.98. **None of this shows how good a live model's text is**, and nothing here shows production readiness.
