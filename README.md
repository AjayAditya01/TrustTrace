# TrustTrace — AI-Powered Course Discovery & Learning Workspace

**TrustTrace** is a full-stack Project-Based Learning (PBL) platform that helps college engineering students discover high-quality technical courses from YouTube, organize them into playlists, track watch history and notes, generate AI-powered study plans, and get real-time concept explanations via Groq AI.

---

## Live Deployment

- **Frontend (Vercel):** https://trusttrace-alpha.vercel.app
- **Backend API (Render):** https://trusttrace-uw4n.onrender.com
- **Database:** Supabase PostgreSQL (`Flyway` schema migrations)

---

## Team Members

| Name | USN |
| :--- | :--- |
| **Aditya Kumar** | `1DT25CS014` |
| **Aishwarya M** | `1DT25CS017` |
| **Ajay Aditya Reddy B S** | `1DT25CS018` |
| **Akshay V** | `1DT25CS021` |

---

## Problem Statement

Engineering students rely heavily on YouTube and scattered online resources to learn programming, data structures, AI/ML, and core CS subjects. However, self-directed learning on open video platforms suffers from:
1. **Information overload & noisy search results:** Finding structured, up-to-date, college-level courses among clickbait or short clips is time-consuming.
2. **Lack of personalization & context:** Generic search engines do not adapt to a student's skill level, learning goals, or daily study availability.
3. **Fragmented study workflow:** Students switch between video players, separate note-taking apps, spreadsheets for schedules, and external AI chatbots.

---

## Proposed Solution

TrustTrace unifies course discovery, structured planning, and AI-assisted studying into a single distraction-free workspace:
- **Curated & AI-Ranked Course Discovery:** Searches YouTube via **YouTube Data API v3**, caches results, and ranks/explains recommendations using **Groq AI** (`openai/gpt-oss-20b`) with a transparent heuristic fallback.
- **Personalized Recommendations:** Adapts course suggestions to user-configured interests, skills, skill level, and learning goals.
- **AI Study Planner:** Generates week-by-week study plans with scheduled sessions, milestones, rescheduling, skipping, and rebalancing.
- **Integrated Watch & Notes Workspace:** Distraction-free video player with timestamped/markdown notes, watch history, and completion tracking.
- **AI Study Assistant:** In-app Groq-powered assistant for explaining concepts, formulas, and course topics.
- **Playlist Management:** Create, rename, and organize courses into custom learning playlists.

---

## System Architecture

```mermaid
flowchart LR
    User["Student Browser"] -->|HTTPS| Vercel["Vercel CDN & SPA<br/>(React 19 + Vite + Tailwind)"]
    Vercel -->|"/api/* Rewrite Proxy"| Render["Render Web Service<br/>(Docker: Java 21 + Spring Boot 4.1)"]
    Render -->|"JDBC (Session Pooler + Flyway)"| Supabase[("Supabase PostgreSQL")]
    Render -->|"Course Search & Metadata"| YouTube["YouTube Data API v3"]
    Render -->|"AI Ranking, Study Plans & Chat"| Groq["Groq AI API<br/>(openai/gpt-oss-20b)"]
```

### Tech Stack
- **Frontend:** React 19, Vite 8, React Router 7, Tailwind CSS v4, Axios, Lucide Icons
- **Backend:** Java 21, Spring Boot 4.1, Spring Security (JWT authentication), Spring Data JPA / Hibernate, Flyway
- **Database:** H2 (local in-memory fallback) / PostgreSQL on Supabase (production)
- **External APIs:** YouTube Data API v3, Groq Chat Completions API
- **Testing:** Vitest + React Testing Library + jsdom (Frontend), JUnit 5 + Spring Boot Test (Backend)
- **DevOps / Hosting:** Docker, Render Blueprint (`render.yaml`), Vercel (`frontend/vercel.json`)

---

## Project Structure

```text
TrustTrace/
├── backend/
│   ├── Dockerfile
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── .env.example
│   └── src/
│       ├── main/
│       │   ├── java/com/skillsift/
│       │   │   ├── client/          # GroqClient, YouTubeClient
│       │   │   ├── config/          # Security, CORS, ProductionConfigValidator
│       │   │   ├── controller/      # AiController, AuthController, HealthController,
│       │   │   │                    # HistoryController, PlaylistController, ProfileController,
│       │   │   │                    # RecommendationController, SearchController, StudyPlannerController
│       │   │   ├── dto/             # Request/Response records & DTOs
│       │   │   ├── entity/          # JPA entities
│       │   │   ├── exception/       # Global exception handling
│       │   │   ├── repository/      # Spring Data JPA repositories
│       │   │   ├── security/        # JwtAuthFilter, CustomUserDetailsService
│       │   │   └── service/         # Business logic & heuristic fallbacks
│       │   └── resources/
│       │       ├── application.properties
│       │       └── db/migration/
│       │           └── V1__baseline_schema.sql
│       └── test/java/com/skillsift/ # Unit & integration tests
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   ├── vercel.json                  # SPA fallback & /api/* proxy to Render
│   ├── .env.example
│   ├── .env.production
│   └── src/
│       ├── components/              # Reusable UI & modals
│       ├── pages/                   # Dashboard, Discover, MyLearning, Playlists,
│       │                            # StudyPlanner, AiAssistant, Profile, Watch
│       ├── test/                    # Vitest component & flow tests
│       └── utils/                   # API client & curated fallback data
├── docs/
│   ├── Architecture.md
│   ├── Design.md
│   ├── PRD.md
│   ├── Rules.md
│   └── Structure.md
└── render.yaml                      # Render Blueprint IaC specification
```

---

## Database Schema

Managed by Flyway ([V1__baseline_schema.sql](backend/src/main/resources/db/migration/V1__baseline_schema.sql)):
- `users` — Student accounts and credentials (`BCrypt` password hashes)
- `learning_preferences` — Interests, skills, skill level, learning goal, and daily study availability
- `playlists` & `playlist_items` — Saved course playlists and video items
- `watch_history` — Tracked videos and completion status
- `video_notes` — Per-user, per-video study notes
- `search_cache` — Cached YouTube + AI search responses
- `study_plans`, `study_sessions`, & `learning_milestones` — AI-generated study schedules and progress

---

## Local Development Setup

### Prerequisites
- **Java 21+**
- **Node.js 20+** and **npm**
- **YouTube Data API v3 Key** and **Groq API Key**

### 1. Configure Backend Environment
Create `backend/.env` (never commit this file):
```env
YOUTUBE_API_KEY=your_youtube_api_key
GROQ_API_KEY=your_groq_api_key

# Optional: omit DB_* to use local H2 in-memory DB, or set Supabase PostgreSQL:
# DB_URL=jdbc:postgresql://aws-0-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require
# DB_USERNAME=postgres.<project-ref>
# DB_PASSWORD=your_supabase_password
# DB_DRIVER=org.postgresql.Driver
# JWT_SECRET=your_min_32_byte_base64_secret
```

### 2. Run Backend (Port `8090`)
```powershell
cd backend
Get-Content .env | ForEach-Object { if ($_ -match '^([^#=]+)=(.*)$') { [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process') } }
.\mvnw.cmd spring-boot:run
```

### 3. Run Frontend (Port `5173`)
```powershell
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173/** in your browser.

---

## Testing

### Frontend Tests (Vitest + React Testing Library)
```powershell
cd frontend
npm test
```
Covers **6 test suites (17 tests)**:
- `AuthFlow.test.jsx` — Login modal, token persistence, and logout
- `Discover.test.jsx` — Search validation, YouTube filtering, and AI fallback notice
- `PlaylistsAndLearning.test.jsx` — Saving to playlists, renaming, and deleting
- `StudyPlanner.test.jsx` — Study plan generation, daily/weekly views, completion, rescheduling, skipping, and rebalancing
- `Profile.test.jsx` — User stats, profile updates, and learning preferences
- `WatchAndAi.test.jsx` — Watch history, notes CRUD, AI video explanation, and Groq error handling

### Backend Tests (JUnit 5 + Spring Boot Test)
```powershell
cd backend
.\mvnw.cmd test
```
Includes **13 test classes** covering `GroqClientTest`, `YouTubeClientTest`, `ProductionConfigValidatorTest`, `ApiIntegrationTest`, `BackendApplicationTests`, and service-layer tests (`AuthServiceTest`, `HistoryServiceTest`, `PlaylistServiceTest`, `ProfileServiceTest`, `RecommendationEvaluationTest`, `RecommendationServiceTest`, `SearchServiceTest`, `StudyPlannerServiceTest`).

---

## CI/CD & Production Deployment

TrustTrace uses Git-based continuous deployment across **GitHub**, **Render**, **Vercel**, and **Supabase**:

1. **Database (Supabase):**
   - PostgreSQL 17 hosted on Supabase with Flyway baseline migration (`V1__baseline_schema.sql`) and `HIBERNATE_DDL_AUTO=validate`.
   - Connected via Supabase IPv4 Session Pooler (`aws-0-ap-northeast-1.pooler.supabase.com:5432`).
2. **Backend (Render via `render.yaml`):**
   - Every push to `main` triggers a Docker multi-stage build (`backend/Dockerfile`) using Maven and Eclipse Temurin 21 JRE.
   - Health checks run against `/api/health`; production startup is guarded by `ProductionConfigValidator` (requires explicit `JWT_SECRET` ≥ 32 bytes and strict `FRONTEND_URL` CORS origins).
3. **Frontend (Vercel via `frontend/vercel.json`):**
   - Built with `npm run build` (`dist/`).
   - Same-origin `/api/:path*` requests are rewritten to the Render backend (`https://trusttrace-uw4n.onrender.com/api/:path*`), and client-side routes fall back to `/index.html`.
