# Interview Preparation

Design questions and answers about NextGen HRMS – Training and Learning Management Module. The project has no real users, no production use, no trained model and no live-model results. What dates from the internship and what was added later is listed in [requirement traceability](REQUIREMENT_TRACEABILITY.md).

## 1. The project in 30 seconds

> NextGen HRMS is a training and learning management module that began in an HRMS internship. Employees record training, or officers enter it for them, and officers verify certificates. The system calculates each person's skill gaps, ranks real courses against them, builds an ordered learning plan and shows organisation-wide priorities. It is React, Spring Boot and PostgreSQL, with a small FastAPI service that adds model-written explanations. All numbers and rankings are calculated by code; the model only explains them, and its output is checked.

## 2. The project in 2 minutes

> The problem is knowing who needs which training and whether it happened. The first version was a one-page form with no sign-in.
>
> The core is a Spring Boot API with JWT sign-in, two roles, ownership checks and Flyway migrations over PostgreSQL. On top of the training records are job roles, skill requirements and verified skill levels.
>
> The intelligence layer is deliberately deterministic. A weighted formula gives gap scores with a coverage figure, so a high score caused by missing assessment is visible. A ranking formula orders real courses by how many gap points they close, taking prerequisites into account, and a greedy planner turns them into a roadmap whose progress comes from approved certificates.
>
> The model sits behind a stateless FastAPI service with no database access. Spring Boot sends it only what is needed, receives structured JSON, and rejects unknown course IDs, new numbers and links. If it is down, everything calculated still works.
>
> It has 184 Java, 53 Python and 120 frontend tests, and browser checks. It has not been run against a live model or real users.

## 3. Architecture

```text
React → Spring Boot ──→ PostgreSQL
              └──→ FastAPI ──→ model API
```

| Part | Owns | Never does |
|---|---|---|
| React | Screens | Enforce security |
| Spring Boot | Data, permissions, calculations, history, tool execution | Trust model output |
| FastAPI | Prompts, model calls, output schema, grounding | Read the database, decide anything |
| PostgreSQL | State and integrity constraints | – |

**A recommendation request:** security filter → controller → `RecommendationService` (access check, `LearningContextService`, `RecommendationRanker`, save, audit) → response → background job calls the AI service → checks → save text → the screen re-reads.

## 4. Important decisions

| Decision | Reason | Cost |
|---|---|---|
| Scores and ranking in Java | Reproducible, explainable, testable | Less nuanced than judgement |
| Separate AI service | Isolates prompts, validation and model dependencies | Second language and deployment |
| Tool loop stays in Java | Permissions are enforced where the data is | The service needs conversation state passed back |
| Save first, add model text later | A slow model never blocks the page | Client must re-read |
| Compute gaps on request | Never stale | No history or trends; in-memory work |
| Snapshot recommendations | History stays true after edits | Duplicated names |
| No RAG, no frameworks | Nothing to retrieve; calls are simple | Would need adding later |
| Prerequisites advise, not block | Existing enrollment behaviour preserved | People can ignore the advice |

## 5. Database questions

**How are skills modelled?** `skill`, `skill_requirement` (department and/or job role, level, importance), `module_skill` (level a course teaches), `employee_skill` (self and verified levels). Gaps are derived, never stored.

**Why copy course names into recommendations?** History must show what was recommended at the time. The foreign key stays, so the course cannot be deleted underneath it.

**How do you guarantee one current recommendation set?** A partial unique index on `employee_id where superseded_at is null`. The old row is updated before the new one is inserted; if two requests race, one gets 409.

**How do you stop two officers creating a prerequisite loop?** Each could pass the check at the same moment, so the transaction takes a table lock that blocks other writers but not readers. A test fails without it.

**What is optimistic locking and where is it used?** A version column; an update fails if the row changed. Reviews also send the version the officer saw, so a replaced certificate cannot be approved unseen.

**How do you change the schema safely?** Numbered Flyway scripts, never edited after running; Hibernate only validates. New work only adds structures, and upgrade tests start from old schemas.

**What is N+1 and how did you avoid it?** One query per row for related data. Fixed with `join fetch`, entity graphs and loading all evidence for many people in one query.

## 6. Spring Boot questions

**Controller, service, repository?** HTTP and role checks; rules and transactions; queries.

**Where are transactions, and why not around the model call?** On services. A model call can take many seconds and would hold a database connection, so the data is read in one transaction, the call is made with none, and the result is written in another (`TransactionTemplate`).

**Why check the role in a service when the controller already does?** The assistant calls services directly, bypassing controller annotations.

**How are errors returned?** One `@RestControllerAdvice` producing problem details; internal messages are logged, not returned.

**Why is `open-in-view` off?** So database work happens inside services, not while the response is being written.

**How do you test?** Integration tests on a real embedded PostgreSQL with MockMvc; plain unit tests for calculation rules; Mockito where only collaborators matter.

## 7. REST questions

**Who may change a training record?** Its owner. A reporting officer may also change one that an officer entered, never one the employee entered, and nobody can delete an approved one. A test calls every API operation as the wrong person.

**Why 404 and not 403 for someone else's record?** So IDs cannot be probed.

**Which codes do you use?** 201 created; 400 invalid; 401 no or bad token; 403 role; 404 missing or hidden; 409 conflict; 429 limit.

**Why is generating recommendations a POST on a collection?** Each call creates a new saved run; reading is a GET.

**How is paging done?** `page`, `size` with an upper limit, and a common response shape.

## 8. JWT and RBAC questions

**What is in the token?** Subject, issuer, expiry and a token version. The role is read from the database on each request.

**How do you revoke a JWT?** Increase the person's `token_version`; older tokens no longer match.

**Why BCrypt?** It is deliberately slow and salted.

**Where is the token kept, and what is the risk?** `sessionStorage`; injected script could read it. React escaping, a content security policy and a short life reduce the risk. HttpOnly cookies would need CSRF protection.

**How do the two services trust each other?** A separate secret signs a token for each request that lives 60 seconds and names its audience. The AI service port is not published, and it refuses everything if the secret is missing. Within 60 seconds a stolen token could be replayed, which is a known limit.

## 9. SQL questions

**Write the idea of the department gap query.** Join employees to applicable requirements, take the highest level per person and skill, compare with the greater of verified level and best approved unexpired training, then sum `gap × importance`. The test `SkillGapTest` contains this query and checks it matches the application.

**What is a partial index?** An index over rows matching a condition, used here for "at most one current row".

**Why parameterised queries?** User input never becomes SQL. The model also never writes SQL; it can only call fixed tools.

## 10. Python and FastAPI questions

**Why FastAPI and Pydantic?** Requests and model output are declared as types and validated automatically. Unknown request fields are refused, so an accidental name field is caught.

**Why plain `def` endpoints?** The SDK call blocks; FastAPI runs such functions in a thread pool so other requests continue.

**How do you test without a key?** A fake provider returns chosen (including wrong) output, and the real SDK is pointed at a local stand-in server to check requests, refusals, errors and timeouts.

**What is a contract test?** Both Java and Python read the same JSON files in `ai-service/contracts`, so the two sides cannot drift unnoticed.

## 11. AI and LLM questions

**Where is AI actually used?** Explanations, roadmap guidance, insight interpretation and the assistant. Not scores or ranking.

**What is structured output?** The request includes a JSON schema; the answer is parsed and validated against it.

**How do you control hallucination?** The model receives only chosen candidates; IDs must be among them; numbers must appear in the data; links are refused; both services check; results are labelled and reviewable. This does not prove meaning is right.

**What is prompt injection and your defence?** Hostile instructions hidden in input. Tools are read-only and permission-checked in Java, data is separated from instructions, and checks do not depend on the model obeying.

**What is tool use?** The model asks for a named function with arguments; the application decides whether to run it and returns the result.

**Why return the model's reply blocks unchanged?** The API requires the model's own content, including reasoning blocks, to be sent back as received when continuing a tool conversation.

**How do you manage cost?** Per-user daily limits, a shared token budget, trimmed history, capped rows, usage records with estimated cost from configured prices.

**What happens when the provider is down?** Rule text stays, status becomes failed and can be retried, and the assistant answers in basic mode with a notice.

**What would you evaluate next?** About 30 questions and several profiles with a live model, scored for accuracy, faithfulness, usefulness and refusals; then compare models for cost.

## 12. Recommendation-engine questions

**Explain the algorithm.** `closes = max(0, min(taught, required) − current)`; score is closed weighted points over all gap points. Courses that can be worked on now rank first; ties go to essential skills, then assigned courses, then name.

**Why not machine learning?** No outcomes to learn from or validate against.

**How did you measure quality?** 15 invented cases with expected courses written first: first choice correct 13 times, top-three precision 0.98; plus 3,000 random cases checking safety rules. The labels are mine, so it shows agreement with stated expectations, not real benefit.

**Where does it fail?** It prefers more points over finishing a started course, or over a small essential gap. Both are shown as misses in the evaluation.

**How is the roadmap built?** Greedy: started courses first, then the best points per course including unmet prerequisites. Not guaranteed shortest.

**What if no course fits?** It says "No suitable course available" and lists the skill; it never invents one.

## 13. The skill-gap formula

```text
gap score = Σ(max(0, required − current) × importance) ÷ Σ(required × importance) × 100
```

Say the worked example aloud: three skills (4/2/3, 3/3/2, 2/0/2 as required/current/importance) give `10 ÷ 22 = 45.5%`.

| Follow-up | Answer |
|---|---|
| Why weight by importance? | An essential gap should count more |
| Why ignore self-ratings? | They are not evidence |
| What about unassessed skills? | Counted as 0, with coverage shown so this is visible |
| Can a surplus compensate? | No |
| Department score? | Average of people's scores, so each person counts equally |

## 14. RAG questions

RAG is **not** implemented. **Why?** No approved documents; certificates are private; no vector extension in the development database. **How would you add it?** Approve and upload documents, extract and split, search with PostgreSQL full-text first, require citations and verify them, add embeddings only if they measurably do better.

## 15. Testing and security questions

**What gave you most confidence?** Comparing application totals with separate SQL; tests that fail when a safeguard is removed; a full chain with stand-ins; running in Docker with the AI service stopped.

**Name a bug or weakness you found.** A certificate could be replaced between review and approval; strangers could lock an account; the basic assistant answered the wrong question; instructor emails reached all users. Each now has a fix and a test.

**What is not tested?** A live model, containers of the current version, load, penetration, other browsers, screen readers, CI on GitHub.

## 16. Trade-off questions

| Question | Answer |
|---|---|
| Was a second service necessary? | Not strictly. It buys separation and testability at the cost of deployment work |
| What breaks at 100,000 employees? | In-memory organisation calculations and rate limits; move to SQL aggregation or precomputation and a shared store |
| What breaks with two backend instances? | Rate limits, background jobs and startup recovery; use a shared limiter and a job queue |
| What would you do differently? | Collect assessment outcomes early, so effectiveness and ranking could be validated |
