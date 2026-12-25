# TrustTrace Deployment Guide

## 1. Architecture

- Frontend: React 19 / Vite hosted on Vercel.
- Backend: Java 21 / Spring Boot Docker web service on Render.
- Database: PostgreSQL on Supabase.
- External services: Groq Chat Completions API and YouTube Data API v3.

```mermaid
flowchart TD
 Browser -->|HTTPS| Vercel[ Vercel React SPA ]
 Vercel -->|API calls / rewrite| Render[Render Docker Spring Boot]
 Render -->|JDBC + SSL| Supabase[(Supabase PostgreSQL)]
 Render --> Groq[Groq API]
 Render --> YouTube[YouTube Data API v3]
 Render --> Health[/api/health]
```

Repository deployment files: `backend/Dockerfile`, `render.yaml`, `frontend/vercel.json`, backend/frontend `.env.example`, and backend `application.properties` / `application-prod.properties`.

## 2. Prerequisites

Git, Java 21, Node.js 20+ and npm. Docker is useful for reproducing the backend image build. Cloud deployment additionally requires Supabase, Render and Vercel access plus provider credentials for Groq and YouTube integrations.

## 3. Local backend

```bash
git clone https://github.com/AjayAditya01/TrustTrace.git
cd TrustTrace/backend
```

Create a local `.env` using `.env.example`; never commit it. Base properties default to H2 in-memory when DB_URL is absent:

```properties
spring.datasource.url=jdbc:h2:mem:skillsiftdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
spring.datasource.username=sa
spring.datasource.password=
spring.datasource.driver-class-name=org.h2.Driver
```

Local port defaults to 8090 (or PORT if supplied). Keep `SPRING_PROFILES_ACTIVE` unset for the local H2 path. Set Groq/YouTube keys only if exercising those integrations.

Spring Boot does not automatically load arbitrary `.env` files. Export variables in the shell. Windows PowerShell example:

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
export GROQ_API_KEY=...
export YOUTUBE_API_KEY=...
./mvnw spring-boot:run
```

Backend: `http://localhost:8090`; health: `http://localhost:8090/api/health`.

## 4. Local frontend

```bash
cd TrustTrace/frontend
npm install
```

Set local environment (for example `.env.local`):

```env
VITE_API_URL=http://localhost:8090/api
```

Then:

```bash
npm run dev
npm run build
npm test
npm run lint
```

Vite defaults to `http://localhost:5173`. Any `VITE_` variable is bundled for browser access; never put secrets there.

## 5. Environment variables

### Backend

| Variable | Purpose |
|---|---|
| SPRING_PROFILES_ACTIVE | Set to `prod` on Render |
| PORT | Hosting port; local default 8090, production default 8080 |
| DB_URL | Supabase PostgreSQL JDBC URL |
| DB_USERNAME / DB_PASSWORD | Database credentials |
| DB_DRIVER | `org.postgresql.Driver` in production |
| HIBERNATE_DDL_AUTO | Keep `validate` |
| JWT_SECRET | Unique random signing key, at least 32 bytes |
| JWT_EXPIRATION_MS | Token lifetime; default 86400000 ms |
| FRONTEND_URL | Exact Vercel origin |
| YOUTUBE_API_KEY | YouTube Data API credential |
| GROQ_API_KEY | Groq API credential |
| H2_CONSOLE_ENABLED | Keep false in production |

Production profile requires DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET and FRONTEND_URL. render.yaml marks those and provider keys as unsynchronized values to be supplied privately in Render.

### Frontend

`VITE_API_URL` should be:
- Local: `http://localhost:8090/api`
- Direct backend: `https://<render-host>/api`
- Same-origin Vercel proxy: `/api`

Never add DB credentials, JWT signing secret, Groq key or YouTube key to Vite variables.

## 6. Supabase database

1. Create a Supabase project and obtain connection details.
2. Choose a supported direct or pooler connection for the Render runtime.
3. Configure JDBC URL using the host/port supplied for that connection:

```text
jdbc:postgresql://<SUPABASE_HOST>:<PORT>/postgres?sslmode=require
```

4. Set DB_URL, DB_USERNAME, DB_PASSWORD and DB_DRIVER in Render.
5. Flyway runs `V1__baseline_schema.sql`; Hibernate then validates the schema.
6. Confirm health endpoint reports database UP.

Do not assume one pooler port fits every Supabase connection mode; follow the current connection details for the selected endpoint. Configure least-privilege credentials, SSL, backups and recovery in Supabase. Do not expose credentials to the frontend.

## 7. Render backend

The checked-in `render.yaml` specifies:
- Service `trusttrace-backend`, Docker runtime.
- Root directory `backend`, Dockerfile `./Dockerfile`.
- Health check `/api/health`.
- Production profile, PostgreSQL driver, Hibernate validate and H2 console false.
- Private environment values for database, JWT, frontend origin, YouTube and Groq.

Steps:
1. Connect the GitHub repository to Render and create the Blueprint/web service from `render.yaml`.
2. Verify root directory and Dockerfile paths.
3. Add DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, FRONTEND_URL, YOUTUBE_API_KEY and GROQ_API_KEY in Render's environment settings.
4. Set FRONTEND_URL to the exact Vercel origin (scheme + hostname).
5. Confirm `SPRING_PROFILES_ACTIVE=prod`, `HIBERNATE_DDL_AUTO=validate`, `H2_CONSOLE_ENABLED=false`.
6. Deploy and inspect logs for startup, Flyway and Hibernate validation errors.
7. Verify `https://<render-host>/api/health`.

The Dockerfile uses a Maven Java 21 build stage and a Java 21 JRE Alpine runtime. It runs as a non-root user and exposes port 8080. The production Spring profile binds to PORT (default 8080). Docker build uses `-DskipTests`; execute tests separately in CI before release.

## 8. Vercel frontend

1. Import the repository in Vercel.
2. Set project root to `frontend`.
3. Build command: `npm run build`; output: Vite `dist`.
4. Set `VITE_API_URL` to the selected API strategy.
5. Deploy and test direct refresh of nested React routes.

The existing `frontend/vercel.json` rewrites `/api/:path*` to `https://trusttrace-uw4n.onrender.com/api/:path*`, then routes all other paths to `/index.html`.

## 9. API proxy choice

**Direct Render call:** Set VITE_API_URL to Render host + `/api`. Browser calls Render cross-origin; set backend FRONTEND_URL to the exact Vercel origin.

**Same-origin Vercel proxy:** Set VITE_API_URL to `/api`. The Vercel rewrite forwards calls to Render. The current rewrite destination is hard-coded to `https://trusttrace-uw4n.onrender.com`; changing VITE_API_URL alone does not change that destination. If the backend hostname changes, update the rewrite through the normal repository change process.

## 10. Health and verification

- `GET /` returns application status.
- `GET /api/health` opens a DataSource connection and validates it; 200 when healthy, 503 when DB is unavailable.
- The health endpoint does not check Groq or YouTube provider availability.

After release:
1. Confirm Render build/startup logs show no migration/schema errors.
2. Check /api/health and database status.
3. Open Vercel and verify assets load.
4. Register/login a test account and retain returned token securely.
5. Call a protected endpoint with Authorization: Bearer token.
6. Test course search and AI separately if API credentials are configured.
7. Create playlist and plan; verify PostgreSQL persistence after backend restart.
8. Refresh a nested SPA route.
9. Verify CORS policy and Vercel rewrite target.
10. Review logs without copying secrets into tickets.

## 11. Troubleshooting

| Symptom | What to check |
|---|---|
| Render startup fails | Prod profile and required env values; Flyway/Hibernate logs |
| Database connection error | JDBC host/port, pooler mode, credentials, SSL and network access |
| Flyway fails | DB permissions and migration history; never edit an applied migration in production |
| Schema validation error | Compare entity mappings to V1 DDL; add a new versioned migration |
| Health returns 503 | Supabase availability/connectivity and Render logs |
| CORS error | Exact FRONTEND_URL, prod profile, direct vs proxy configuration |
| Requests go to wrong host | VITE_API_URL and vercel.json rewrite destination |
| 401 | Bearer header, expiry and JWT secret consistency |
| 403 | Endpoint access rules and record ownership |
| Search fails | YouTube key, API enablement, quota and provider response |
| AI fails | Groq key, account quota, model/provider status |
| Local data disappears | H2 is in-memory; use PostgreSQL for durable data |
| Nested route 404 | Vercel SPA fallback rewrite |

## 12. Redeploy and schema updates

1. Work on a feature branch and run backend and frontend tests.
2. Push and review changes through the normal pull-request workflow.
3. Render and Vercel redeploy from their configured branch when auto-deploy is enabled; otherwise trigger manual deployment.
4. Add a new Flyway migration before deploying code that depends on a schema change.
5. Verify health, authentication, API behavior, data persistence and SPA routing.
6. If release fails, roll back application revision using hosting controls. Do not destructively roll back database schema without a tested recovery plan.

## 13. Production security

- Production must activate `prod`; base properties contain development defaults.
- Generate a unique random JWT secret and rotate it if exposed.
- Keep all backend secrets in Render environment settings.
- Keep H2 console disabled.
- Use SSL database connectivity and restrict database privileges.
- Keep VITE_ variables non-secret.
- The Dockerfile uses a non-root runtime user; run tests and dependency scans in CI because image build skips tests.
