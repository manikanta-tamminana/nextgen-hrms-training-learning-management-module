# Changelog

Dates and entries follow the Git history.

## 30 November 2026 – Release audit

### Added
* Tests for successful catalog changes, deletions, rule changes and roadmap re-reading, and for the sign-in page.
* CI starts the Docker Compose stack, runs the browser checks, recreates the backend and stops the AI service.

### Fixed
* A browser in another time zone could refuse today's date. Date fields now allow one day of difference and the server still enforces the rule.
* A browser check passed without seeing the server's file error; it now waits for that message.
* Docker Compose now passes the sign-in limit and AI time and size limits from `.env` to the services.

### Changed
* Newer versions of the CI actions; `.claude/` is ignored by Git.

## 29 November 2026 – Finalisation

### Changed
* The project name is **NextGen HRMS – Training and Learning Management Module** in the page title, sidebar, API title, package descriptions and documentation.
* Frontend web server: finds a recreated backend container again, and sends its security headers for static files too.

### Added
* Reporting officers can create a training record for an employee and manage it until it is approved. Records show that an officer entered them.
* Database migration `V11`: the creator of a record, and checks for certificate numbers, dates, statuses and other fixed values. A rule is skipped when old data already breaks it.
* Tests for officer records, database rules, every API operation (access, other people's data, unexpected input) and agreement between the frontend and the API description.
* Browser checks in `e2e/`.
* Requirement traceability, this changelog and screenshots.

### Fixed
* Text containing characters the database cannot store returned "conflict"; it now returns a clear "bad request".

## 29 November 2026 – Interface and AI

* Sign-in page: emblem removed, footer with useful links.
* Interface redesigned around supplied reference designs.
* AI and workforce intelligence: recommendations, learning roadmaps, workforce metrics and insights, a Python AI service, usage limits and audit history (migrations `V7`–`V10`).
* Course prerequisites (`V6`).
* Skill-gap scores and more assistant questions.
* Mandatory training, enrollment and completion tracking (`V5`).
* Job roles, skills and skill profiles (`V4`).
* Fixed: certificate replaced during review, registration with an existing employee ID, dates in the wrong time zone, account lock-out, missing AI limits.
* Richer interface interactions.
* Rebuilt as a secured full-stack application with sign-in, roles, Flyway migrations (`V1`–`V3`) and an assistant.

## 8 October 2026

* Configuration and certificate upload hardened.

## June 2026 – First version

* React training form and record list (abSenpai).
* Spring Boot API, PostgreSQL and Docker setup (Sanjhuk Chakma).
* Frontend connected to the backend, project documentation (Manikanta Tamminana).
