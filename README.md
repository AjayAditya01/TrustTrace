# TrustTrace: Digital Identity Fraud Pattern Detection Platform

TrustTrace is a full-stack cybersecurity platform combining a minimalist React + TypeScript frontend, a Java Spring Boot enterprise backend with embedded file-based H2 persistence, and an existing Python FastAPI machine learning scoring engine.

## Architecture

```text
React + Vite Frontend (http://localhost:5173)
        │  REST API (/api/*) + JWT Bearer Auth
        ▼
Java Spring Boot Backend (http://localhost:8085) ◄──► Embedded H2 File DB (./backend/data/trusttrace)
        │  HTTP RestClient (ML_SERVICE_URL)
        ▼
Python FastAPI ML Engine (http://127.0.0.1:8000)
        ├── Identity Temporal Random Forest (v3.1.0, 19 features, threshold 0.60)
        └── CERT Isolation Forest
```

- The frontend communicates **only** with Java Spring Boot (`/api/*`).
- No PostgreSQL, MySQL, MongoDB, or Docker installation is required.
- All events, predictions, alerts, devices, users, and settings persist across backend restarts in `./backend/data/trusttrace.mv.db`.

---

## Prerequisites

- **Java**: JDK 21 or later (tested on JDK 26.0.2.1; Maven Wrapper `./backend/mvnw.cmd` is included)
- **Node.js**: v20+ (`npm`)
- **Python**: Virtual environment already configured at `ml-engine/.venv`

---

## Quick Startup

### Option A: One-command startup (Windows PowerShell)

```powershell
.\start-trusttrace.ps1
```

This launches:
1. Python ML Engine (`http://127.0.0.1:8000`)
2. Java Spring Boot Backend (`http://localhost:8080`)
3. React Vite Frontend (`http://localhost:5173`)

### Option B: Manual startup (3 terminals)

1. **Start Python ML Engine**:
   ```powershell
   cd ml-engine
   .\.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000
   ```

2. **Start Java Spring Boot Backend**:
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```

3. **Start React Frontend**:
   ```powershell
   cd frontend
   npm.cmd run dev
   ```

Open **http://localhost:5173** in your browser.

---

## Development Credentials & Roles

- **Bootstrap Administrator (`dev` profile only)**:
  - Email: `admin@trusttrace.local`
  - Password: `Admin@TrustTrace2026`
  - Role: `ADMIN`
- Standard registration (`POST /api/auth/register`) creates `USER` accounts with BCrypt password hashing (`$2a$...`).
- **H2 Console (`dev` profile only)**: `http://localhost:8085/h2-console` (JDBC URL: `jdbc:h2:file:./data/trusttrace`, user `sa`, blank password). Disabled in `prod` profile.

---

## Implemented Java REST API Endpoints

- **Auth**: `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout`, `POST /api/auth/logout-all`
- **Admin Users (`ADMIN`)**: `GET /api/users`, `PATCH /api/users/{publicId}`
- **System**: `GET /api/system/health`
- **Events & ML Pipeline**: `POST /api/events`, `POST /api/events/{eventId}/retry-prediction`, `GET /api/identity/events`, `GET /api/identity/events/{eventId}`
- **Predictions & Threat Detection**: `GET /api/threats/assessments`, `GET /api/threats/events/{eventId}`
- **Alerts & Incidents**: `GET /api/alerts`, `GET /api/alerts/{alertId}`, `POST /api/alerts/{alertId}/acknowledge`, `PATCH /api/alerts/{alertId}` (`ADMIN`), `GET /api/incidents`, `GET /api/incidents/{incidentId}`, `PATCH /api/incidents/{incidentId}/status` (`ADMIN`)
- **Dashboard & Analytics**: `GET /api/dashboard/summary`, `GET /api/activity/analytics?range=24h|7d|30d`
- **Simulation Lab**: `POST /api/simulations/run`, `GET /api/simulations/history`
- **Devices & Settings**: `GET /api/devices`, `PATCH /api/devices/{deviceId}/trust`, `DELETE /api/devices/{deviceId}`, `GET /api/settings`, `PUT /api/settings`

---

## ML Unavailable & Retry Behaviour

If the Python ML Engine is unreachable when an event is submitted (`POST /api/events`):
1. Java persists the `IdentityEvent` in H2 with `predictionStatus = ML_UNAVAILABLE`.
2. Java returns `503 Service Unavailable` with `{ code: "ML_SERVICE_UNAVAILABLE", eventId, retryable: true }`. No synthetic or fake score is ever created.
3. Once the ML Engine is back online, calling `POST /api/events/{eventId}/retry-prediction` (or clicking **Retry ML scoring** in Identity Monitoring) scores the preserved event idempotently without creating duplicate predictions.

---

## Resetting Local H2 Development Data

Stop the Java backend, delete the database files inside `backend/data/`, and restart the backend (Flyway recreates the schema automatically):

```powershell
Remove-Item -Force backend\data\trusttrace*
```

---

## Running Automated Tests

- **Python ML API tests**:
  ```powershell
  cd ml-engine
  .\.venv\Scripts\python.exe -m pytest tests\test_identity_api.py -q
  ```
- **Java Spring Boot tests**:
  ```powershell
  cd backend
  .\mvnw.cmd test
  ```
- **Frontend typecheck & production build**:
  ```powershell
  cd frontend
  npm.cmd run build
  ```

---

## Troubleshooting

- **Opening `index.html` directly shows a notice or blank screen**: Always open `http://localhost:5173` while Vite is running rather than opening `index.html` over `file://`.
- **Java reports `ML_SERVICE_UNAVAILABLE` (`503`)**: Confirm `ml-engine` is running on `http://127.0.0.1:8000` (`curl http://127.0.0.1:8000/health`).
- **Port already in use (`8000`, `8080`, `5173`)**: Set `SERVER_PORT` or stop the conflicting process before restarting.
