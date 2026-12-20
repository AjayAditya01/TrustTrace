<div align="center">

# ⚡ TrustTrace
### AI-Powered Course Discovery & Personalized Learning Workspace

[![Live Frontend](https://img.shields.io/badge/Frontend-Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)](https://trusttrace-alpha.vercel.app)
[![Live Backend](https://img.shields.io/badge/Backend-Render-46E3B7?style=for-the-badge&logo=render&logoColor=black)](https://trusttrace-uw4n.onrender.com)
[![Database](https://img.shields.io/badge/Database-Supabase_PostgreSQL-3ECF8E?style=for-the-badge&logo=supabase&logoColor=white)](https://supabase.com)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=for-the-badge&logo=vite&logoColor=white)](https://vitejs.dev)

*Discover curated technical courses, organize playlists, take timestamped notes, generate adaptive AI study plans, and learn faster with Groq AI.*

[🚀 Live App](https://trusttrace-alpha.vercel.app) · [🩺 Backend Health](https://trusttrace-uw4n.onrender.com/api/health) · [📐 Architecture](#-system-architecture) · [🧪 Testing](#-testing)

</div>

---

## 📌 Problem Statement

College engineering students increasingly rely on YouTube and open online resources for self-directed learning in programming, data structures, AI/ML, and core CS subjects. However, learning directly on open video platforms creates three major bottlenecks:

- **Information Overload & Noise:** Searching for structured, college-level courses often returns clickbait, outdated tutorials, or short uncontextualized clips.
- **No Personalization:** Generic search results ignore a student's current skill level, target learning goals, and available daily study time.
- **Fragmented Workflow:** Students constantly juggle video tabs, separate note-taking tools, manual study schedules, and external AI chatbots.

---

## 💡 Proposed Solution

**TrustTrace** brings course discovery, structured planning, and AI-assisted studying into a single distraction-free workspace:

| Feature | How It Solves the Problem |
| :--- | :--- |
| 🔍 **AI-Ranked Discovery** | Queries **YouTube Data API v3**, caches results, and ranks/explains courses using **Groq AI** (`openai/gpt-oss-20b`) with a transparent heuristic fallback. |
| 🎯 **Personalized Feed** | Tailors recommendations based on saved interests, skills, skill level, and learning goals. |
| 📅 **Adaptive Study Planner** | Builds week-by-week study plans with scheduled sessions, milestones, rescheduling, skipping, and automatic rebalancing. |
| 🎬 **Watch & Notes Workspace** | Distraction-free player with persistent per-video study notes, watch history, and completion tracking. |
| ✨ **AI Study Assistant** | Built-in Groq-powered tutor for explaining concepts, formulas, and course topics on demand. |
| 📂 **Smart Playlists** | Create, rename, and organize courses into custom learning tracks. |

---

## 🏗 System Architecture

```mermaid
flowchart LR
    User["🎓 Student Browser"] -->|HTTPS| Vercel["▲ Vercel CDN & SPA<br/>(React 19 + Vite 8 + Tailwind v4)"]
    Vercel -->|"/api/* Rewrite Proxy"| Render["☁️ Render Web Service<br/>(Docker: Java 21 + Spring Boot 4.1)"]
    Render -->|"JDBC (IPv4 Session Pooler + Flyway)"| Supabase[("🐘 Supabase PostgreSQL 17")]
    Render -->|"Course Search & Metadata"| YouTube["▶ YouTube Data API v3"]
    Render -->|"AI Ranking, Study Plans & Chat"| Groq["⚡ Groq AI API<br/>(openai/gpt-oss-20b)"]
```

### Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React 19, Vite 8, React Router 7, Tailwind CSS v4, Axios, Lucide React |
| **Backend** | Java 21, Spring Boot 4.1, Spring Security (JWT), Spring Data JPA / Hibernate, Flyway |
| **Database** | H2 (local in-memory dev fallback), Supabase PostgreSQL 17 (production) |
| **AI & External APIs** | Groq Chat Completions API (`openai/gpt-oss-20b`), YouTube Data API v3 |
| **Testing** | Vitest, React Testing Library, jsdom (Frontend) · JUnit 5, Spring Boot Test (Backend) |
| **CI/CD & Cloud** | GitHub, Docker, Render Blueprint (`render.yaml`), Vercel (`frontend/vercel.json`) |

---

## 📁 Project Structure

```text
TrustTrace/
├── backend/
│   ├── Dockerfile                          # Multi-stage Maven + Temurin 21 JRE image
│   ├── pom.xml                             # Spring Boot 4.1, JPA, Flyway, JWT, PostgreSQL, H2
│   ├── mvnw / mvnw.cmd                     # Maven Wrapper
│   ├── .env.example                        # Backend environment template
│   └── src/
│       ├── main/
│       │   ├── java/com/skillsift/
│       │   │   ├── client/                 # GroqClient, YouTubeClient
│       │   │   ├── config/                 # Security, CORS, ProductionConfigValidator
│       │   │   ├── controller/             # AiController, AuthController, HealthController,
│       │   │   │                           # HistoryController, PlaylistController, ProfileController,
│       │   │   │                           # RecommendationController, SearchController, StudyPlannerController
│       │   │   ├── dto/                    # Request/Response records & DTOs
│       │   │   ├── entity/                 # JPA entities
│       │   │   ├── exception/              # Global exception handling
│       │   │   ├── repository/             # Spring Data JPA repositories
│       │   │   ├── security/               # JwtAuthFilter, CustomUserDetailsService
│       │   │   └── service/                # Core business logic & heuristic fallbacks
│       │   └── resources/
│       │       ├── application.properties
│       │       └── db/migration/
│       │           └── V1__baseline_schema.sql
│       └── test/java/com/skillsift/        # 13 JUnit 5 unit & integration test classes
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   ├── vercel.json                         # SPA fallback & /api/* proxy to Render
│   ├── .env.example
│   ├── .env.production
│   └── src/
│       ├── components/                     # Reusable UI components & modals
│       ├── pages/                          # Dashboard, Discover, MyLearning, Playlists,
│       │                                   # StudyPlanner, AiAssistant, Profile, Watch
│       ├── test/                           # 6 Vitest test suites (17 tests)
│       └── utils/                          # Axios API client & curated fallback catalog
├── docs/                                   # Architecture.md, Design.md, PRD.md, Rules.md, Structure.md
└── render.yaml                             # Render Blueprint Infrastructure-as-Code
```

---

## 🗄 Database Schema

Managed automatically by **Flyway** via [V1__baseline_schema.sql](backend/src/main/resources/db/migration/V1__baseline_schema.sql):

- `users` — Student accounts and `BCrypt`-hashed credentials
- `learning_preferences` — Interests, skills, skill level, learning goal, and daily study minutes
- `playlists` & `playlist_items` — Saved course playlists and video entries
- `watch_history` — Watched courses and completion state
- `video_notes` — Per-user, per-video study notes
- `search_cache` — Cached YouTube + AI search results
- `study_plans`, `study_sessions`, & `learning_milestones` — AI-generated study schedules and progress

---

## 🚀 Local Development Setup

### Prerequisites
- **Java 21+**
- **Node.js 20+** & **npm**
- **YouTube Data API v3 Key** & **Groq API Key**

### 1. Configure `backend/.env`
Create `backend/.env` (ignored by Git):
```env
YOUTUBE_API_KEY=your_youtube_api_key
GROQ_API_KEY=your_groq_api_key

# Optional: omit DB_* to use local H2 in-memory DB, or connect to Supabase PostgreSQL:
# DB_URL=jdbc:postgresql://aws-0-ap-northeast-1.pooler.supabase.com:5432/postgres?sslmode=require
# DB_USERNAME=postgres.<project-ref>
# DB_PASSWORD=your_supabase_password
# DB_DRIVER=org.postgresql.Driver
# JWT_SECRET=your_min_32_byte_base64_secret
```

### 2. Start Backend (`http://localhost:8090`)
```powershell
cd backend
Get-Content .env | ForEach-Object { if ($_ -match '^([^#=]+)=(.*)$') { [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process') } }
.\mvnw.cmd spring-boot:run
```

### 3. Start Frontend (`http://localhost:5173`)
```powershell
cd frontend
npm install
npm run dev
```

---

## 🧪 Testing

### Frontend Suite (`Vitest` + `React Testing Library`)
```powershell
cd frontend
npm test
```
**6 test suites · 17 tests:**
- `AuthFlow.test.jsx` — Login modal, JWT persistence, and logout
- `Discover.test.jsx` — Search validation, duration filtering, and transparent AI fallback notice
- `PlaylistsAndLearning.test.jsx` — Playlist creation, renaming, and deletion
- `StudyPlanner.test.jsx` — Study plan generation, daily/weekly views, completion, rescheduling, skipping, and rebalancing
- `Profile.test.jsx` — User stats, profile updates, and learning preferences
- `WatchAndAi.test.jsx` — Watch history, notes CRUD, AI video explanation, and Groq error handling

### Backend Suite (`JUnit 5` + `Spring Boot Test`)
```powershell
cd backend
.\mvnw.cmd test
```
**13 test classes:**
`ApiIntegrationTest`, `BackendApplicationTests`, `GroqClientTest`, `YouTubeClientTest`, `ProductionConfigValidatorTest`, `AuthServiceTest`, `HistoryServiceTest`, `PlaylistServiceTest`, `ProfileServiceTest`, `RecommendationEvaluationTest`, `RecommendationServiceTest`, `SearchServiceTest`, `StudyPlannerServiceTest`

---

## ⚙ CI/CD & Production Deployment

TrustTrace uses automated Git-driven deployment across **GitHub**, **Render**, **Vercel**, and **Supabase**:

1. **Database — Supabase PostgreSQL:**
   - Schema versioned with Flyway (`V1__baseline_schema.sql`) and validated on boot (`HIBERNATE_DDL_AUTO=validate`).
   - Connected over IPv4 via Supabase's Session Pooler (`aws-0-ap-northeast-1.pooler.supabase.com:5432`).
2. **Backend — Render Blueprint (`render.yaml`):**
   - Pushes to `main` trigger a multi-stage Docker build (`backend/Dockerfile`) with Maven and Eclipse Temurin 21 JRE.
   - Health monitored at `/api/health`; `ProductionConfigValidator` enforces a strong `JWT_SECRET` (≥ 32 bytes) and strict `FRONTEND_URL` CORS origins.
3. **Frontend — Vercel (`frontend/vercel.json`):**
   - Built with `npm run build` (`dist/`).
   - Proxies `/api/:path*` to `https://trusttrace-uw4n.onrender.com/api/:path*` and rewrites SPA routes to `/index.html`.

---

## 👥 Project Team & Guide

### Project Guide
> **Harsha HN**

### Team Members

| Name | USN |
| :--- | :--- |
| **Aditya Kumar** | `1DT25CS014` |
| **Aishwarya M** | `1DT25CS017` |
| **Ajay Aditya Reddy B S** | `1DT25CS018` |
| **Akshay V** | `1DT25CS021` |
