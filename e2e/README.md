# Browser checks

They drive a running installation in Google Chrome.

| Script | What it does |
|---|---|
| `journey.mjs` | 23 steps through the main workflows, from registration to sign-out, checking the API (and optionally the database) after changes |
| `pages.mjs` | Opens every page as visitor, employee and officer at 390, 768 and 1440 px; checks overflow, broken images, headings, control names and keyboard use |

Both fail on any console error or unexpected failed request.

> **Use a throw-away demo installation only.** The journey creates and changes accounts, courses and records.

## Run without Docker

1. Create an empty database and start the backend with:

   ```bash
   SPRING_PROFILES_ACTIVE=demo
   DEMO_PASSWORD=pick-a-password
   LOGIN_LIMIT_PER_MINUTE=500
   ```

2. Start the web app. For the AI steps, also start the AI service with `AI_SERVICE_PROVIDER=mock`, or set `AI_PROVIDER=offline` on the backend to check basic mode.
3. Run:

   ```bash
   cd e2e && npm ci
   E2E_BASE_URL=http://localhost:5173 E2E_PASSWORD=pick-a-password npm test
   ```

| Variable | Default | Meaning |
|---|---|---|
| `E2E_PASSWORD` | required | The `DEMO_PASSWORD` |
| `E2E_BASE_URL` | `http://localhost:8081` | Address of the web app |
| `E2E_DATABASE` | none | Database name `psql` can reach, to check stored rows |
| `E2E_SCREENSHOTS` | none | Folder where `pages.mjs` saves pictures of main pages |
| `E2E_OUTPUT` | `e2e/output` | Folder for other output |

## Run against Docker Compose

Set `SPRING_PROFILES_ACTIVE=demo`, `DEMO_PASSWORD`, `LOGIN_LIMIT_PER_MINUTE=500` and, for the AI steps, `AI_SERVICE_PROVIDER=mock` with an `AI_SERVICE_SECRET`, together with the settings Compose requires. After `docker compose up --build`, run step 3 above without `E2E_BASE_URL`. Use a separate project name (`docker compose -p hrms-e2e …`) if you already have data in this installation.
