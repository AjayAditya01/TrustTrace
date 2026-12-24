 <div align="center">

# ⚡ TrustTrace

### AI-Powered Course Discovery & Personalized Learning Workspace

**Discover smarter. Learn better. Track your progress.**

[![Frontend](https://img.shields.io/badge/Frontend-React%2019-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev)
[![Backend](https://img.shields.io/badge/Backend-Spring%20Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org)
[![AI](https://img.shields.io/badge/AI-Groq%20API-F55036?style=for-the-badge)](https://groq.com)
[![Database](https://img.shields.io/badge/Database-PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org)

[🚀 Live Application](https://trusttrace-alpha.vercel.app) · [⚙️ Backend API](https://trusttrace-uw4n.onrender.com/api/health) · [📚 Documentation](docs/)

</div>

---

## 🌟 Overview

**TrustTrace** is an AI-powered personalized learning platform designed to help college students discover technical courses, organize learning resources, and maintain structured study routines.

Finding educational content online is easy. Finding the right content, organizing it effectively, and consistently following a learning plan is much harder.

TrustTrace addresses this problem by bringing course discovery, AI-assisted recommendations, playlists, study notes, watch tracking, and adaptive study planning into a unified learning workspace.

Instead of switching between multiple applications, students can manage their learning journey from a single platform.

### The Learning Journey

**Discover → Understand → Organize → Learn → Track → Improve**

---

## 🎯 Problem Statement

Students increasingly depend on online platforms to learn programming, data structures, artificial intelligence, cloud computing, and other technical subjects.

However, conventional self-learning workflows have several limitations:

- **Information Overload:** Search results contain mixed content, tutorials, short videos, and courses of varying quality.
- **Lack of Personalization:** Generic recommendations may not consider a student's interests, existing skills, or learning goals.
- **Fragmented Learning:** Students use separate applications for video discovery, notes, playlists, and scheduling.
- **Poor Study Organization:** Turning a learning goal into a structured and realistic study routine requires manual effort.
- **Limited Progress Tracking:** Learning resources and progress information are often scattered across different platforms.

TrustTrace aims to make this process more organized, personalized, and manageable.

---

## ✨ Key Features

### 1. 🔍 Intelligent Course Discovery

- Search educational content using YouTube Data API v3.
- Retrieve real video resources and metadata.
- Explore courses through a dedicated discovery interface.
- Apply supported search filters.
- Receive AI-assisted ranking explanations.
- Use heuristic fallback behavior when the AI service is unavailable.
- Cache search results to reduce repeated API requests.

### 2. 🎯 Personalized Recommendations

Recommendations use available learner context, including:

- Learning interests.
- Existing skills.
- Skill level.
- Learning goals.
- Saved courses.
- Watch history.
- Study activity.

The backend combines learner preferences and activity with available course candidates to provide relevant recommendations.

### 3. 📅 Adaptive Study Planner

Convert learning goals into structured study schedules.

Features include:

- Study plan creation.
- Daily and weekly timelines.
- Scheduled learning sessions.
- Learning milestones.
- Session completion.
- Session skipping.
- Session rescheduling.
- Progress tracking.
- Schedule rebalancing after missed or overdue sessions.

The scheduling engine uses deterministic backend rules to respect learner constraints. AI can assist with labels and suggestions.

### 4. 🎬 Watch & Learning Workspace

A dedicated environment for continuing courses.

- Embedded YouTube video playback.
- Course information.
- Per-video study notes.
- Watch history.
- Completion tracking.
- Learning progress management.

### 5. ✨ AI Study Assistant

A Groq-powered learning assistant that helps students understand technical topics.

It supports:

- Concept explanations.
- Course-related questions.
- Technical learning assistance.
- Additional context for difficult topics.

### 6. 📂 Smart Playlists

Organize educational resources into custom learning collections.

- Create playlists.
- Rename playlists.
- Save courses.
- Organize learning resources.
- Remove saved items.

### 7. 👤 Profile & Learning Preferences

Maintain a personalized learning profile.

- Manage interests.
- Update skills.
- Set skill levels.
- Define learning goals.
- Configure preferred study days.
- Set daily available study time.

---

## 🏗️ System Architecture

TrustTrace follows a client-server architecture with a separate frontend, backend, database, and external API integrations.

```mermaid
flowchart TD
    U["Student / User"]

    subgraph FRONTEND["Frontend Layer"]
        R["React 19 + Vite"]
        UI["Dashboard, Discovery, Watch, Planner, Profile"]
        R --> UI
    end

    subgraph BACKEND["Backend Layer"]
        API["Spring Boot REST API"]
        AUTH["Spring Security + JWT"]
        SERVICES["Business Logic & Services"]
        CLIENTS["YouTube Client / Groq Client"]

        API --> AUTH
        API --> SERVICES
        SERVICES --> CLIENTS
    end

    subgraph DATABASE["Persistence Layer"]
        DB[("PostgreSQL / H2")]
        CACHE["Search Cache"]
    end

    subgraph EXTERNAL["External Services"]
        YT["YouTube Data API v3"]
        GQ["Groq AI API"]
    end

    U --> R
    R -->|"HTTP / JSON"| API
    SERVICES --> DB
    SERVICES --> CACHE
    CLIENTS --> YT
    CLIENTS --> GQ
```

### Architecture Explanation

| Component | Responsibility |
|---|---|
| React Frontend | User interface and interaction |
| Spring Boot Backend | REST APIs and application logic |
| Spring Security | Authentication and access control |
| JWT | Token-based authentication |
| Spring Data JPA | Database interaction |
| Flyway | Database schema migrations |
| H2 | Local development database |
| PostgreSQL | Production database |
| YouTube API | Educational video discovery |
| Groq API | AI-assisted explanations and learning assistance |

### Application Workflow

1. A student opens TrustTrace and searches for a technical topic.
2. The frontend sends a request to the Spring Boot backend.
3. The backend validates the request and checks the search cache.
4. If necessary, YouTube Data API retrieves real video candidates.
5. The ranking service processes candidate metadata using Groq or heuristic fallback logic.
6. The frontend displays the resulting course recommendations.
7. The student can save courses, watch videos, take notes, or create study plans.
8. Authenticated learning activity is stored in the database and can inform subsequent recommendations.

---

## 🤖 AI & Recommendation Architecture

TrustTrace follows a **hybrid AI approach**.

It combines an external large language model with deterministic backend logic.

### Groq AI Integration

The Groq Chat Completions API supports:

- Course ranking explanations.
- Personalized recommendation insights.
- Study-related suggestions.
- AI learning assistance.

### Deterministic Recommendation & Scheduling Logic

The backend manages important application rules independently of AI.

Examples include:

- Request validation.
- User ownership verification.
- Course and activity processing.
- Study-session scheduling.
- Session completion and rescheduling.
- Progress calculations.
- Fallback recommendation behavior.

### Why Hybrid AI?

Relying entirely on a generative model would make important application behavior difficult to control.

The hybrid approach provides:

- More predictable scheduling.
- Validated application operations.
- Better control over retrieved course candidates.
- Continued functionality when AI requests fail.
- Separation between AI-generated suggestions and essential business rules.

**Important:** TrustTrace currently integrates an existing AI model through Groq. It does not claim to train a proprietary machine learning model.

---

## 🛠️ Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React 19, React Router 7 |
| Build Tool | Vite 8 |
| Styling | Tailwind CSS v4 |
| HTTP Client | Axios |
| Backend | Java 21, Spring Boot 4.1 |
| Security | Spring Security, JWT, BCrypt |
| Persistence | Spring Data JPA, Hibernate |
| Database | H2, PostgreSQL |
| Migrations | Flyway |
| AI Integration | Groq Chat Completions API |
| Video Discovery | YouTube Data API v3 |
| Frontend Testing | Vitest, React Testing Library, jsdom |
| Backend Testing | JUnit 5, Spring Boot Test |
| Containerization | Docker |
| Deployment | Render, Vercel, Supabase |

---

## 📁 Project Structure

```text
TrustTrace/
│
├── backend/
│   ├── Dockerfile
│   ├── pom.xml
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── .env.example
│   │
│   └── src/
│       ├── main/
│       │   ├── java/com/skillsift/
│       │   │   ├── client/
│       │   │   │   ├── GroqClient.java
│       │   │   │   └── YouTubeClient.java
│       │   │   │
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── dto/
│       │   │   ├── exception/
│       │   │   ├── model/
│       │   │   ├── repository/
│       │   │   ├── security/
│       │   │   └── service/
│       │   │
│       │   └── resources/
│       │       ├── application.properties
│       │       ├── application-prod.properties
│       │       └── db/migration/
│       │           └── V1__baseline_schema.sql
│       │
│       └── test/
│           └── java/com/skillsift/
│
├── frontend/
│   ├── package.json
│   ├── package-lock.json
│   ├── vite.config.js
│   ├── vercel.json
│   ├── .env.example
│   ├── .env.production
│   │
│   └── src/
│       ├── api/
│       ├── assets/
│       ├── components/
│       ├── context/
│       ├── hooks/
│       ├── pages/
│       ├── test/
│       └── utils/
│
├── docs/
│   ├── Architecture.md
│   ├── Design.md
│   ├── PRD.md
│   ├── Rules.md
│   └── Structure.md
│
├── render.yaml
└── README.md
```

---

## 🗄️ Database Design

TrustTrace uses relational persistence through Spring Data JPA and Hibernate.

Flyway manages the initial database schema through:

`V1__baseline_schema.sql`

### Principal Database Entities

| Entity | Purpose |
|---|---|
| `users` | User accounts and password hashes |
| `learning_preferences` | Interests, skills, goals and study preferences |
| `playlists` | User-created learning collections |
| `playlist_items` | Saved course and video entries |
| `watch_history` | Viewing history and completion state |
| `video_notes` | Per-video study notes |
| `search_cache` | Cached course-search responses |
| `study_plans` | Learning plans and target dates |
| `study_sessions` | Scheduled study activities |
| `learning_milestones` | Progress milestones |

### Database Configuration

- **Local development:** H2 in-memory database.
- **Production configuration:** PostgreSQL through Supabase.

The local H2 database is in-memory, so its data does not persist after a backend restart.

---

## 🔐 Security

Security is an important part of the TrustTrace architecture.

Implemented security mechanisms include:

- JWT-based authentication.
- BCrypt password hashing.
- Protected backend endpoints.
- Server-side user ownership validation.
- Request validation.
- Environment-based API credentials.
- Restricted production CORS configuration.
- Production configuration validation.
- Authentication rate limiting.
- AI request rate limiting.

### Secret Management

Sensitive credentials must remain on the backend.

Examples:

- `GROQ_API_KEY`
- `YOUTUBE_API_KEY`
- `JWT_SECRET`
- `DB_PASSWORD`

Never commit actual API keys, passwords, or secret values to GitHub.

---

## 🚀 Local Development Setup

Follow these instructions to run TrustTrace locally.

### Prerequisites

Install:

- Java 21
- Node.js 20+
- npm
- Git
- YouTube Data API v3 key
- Groq API key

### 1. Clone the Repository

```bash
git clone https://github.com/AjayAditya01/TrustTrace.git
cd TrustTrace
```

### 2. Configure Backend Environment Variables

Navigate to the backend directory:

```bash
cd backend
```

Create a `.env` file using `.env.example` as the reference.

Configure:

```env
YOUTUBE_API_KEY=your_youtube_api_key
GROQ_API_KEY=your_groq_api_key
```

For local development, H2 can be used without PostgreSQL credentials.

For PostgreSQL, configure the appropriate database connection variables:

```env
DB_URL=your_jdbc_database_url
DB_USERNAME=your_database_username
DB_PASSWORD=your_database_password
DB_DRIVER=org.postgresql.Driver
JWT_SECRET=your_strong_jwt_secret
```

Do not commit this file.

### 3. Start the Backend

On Windows PowerShell:

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^([^#=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable(
            $matches[1].Trim(),
            $matches[2].Trim(),
            'Process'
        )
    }
}

.\mvnw.cmd spring-boot:run
```

Backend:

`http://localhost:8090`

Health endpoint:

`http://localhost:8090/api/health`

### 4. Start the Frontend

Open a separate terminal:

```bash
cd frontend
npm install
npm run dev
```

Frontend:

`http://localhost:5173`

The frontend uses the configured local backend API URL.

### 5. Verify the Application

Open the frontend in your browser and verify that:

- The application loads.
- Registration and login work.
- The backend health endpoint responds.
- Authenticated pages are accessible.
- Course discovery and learning features are available according to the configured external services.

---

## 🧪 Testing

TrustTrace includes frontend and backend automated test suites.

### Frontend Testing

**Tools:** Vitest, React Testing Library, jsdom.

Run:

```bash
cd frontend
npm test
```

Documented coverage:

| Test Suite | Coverage |
|---|---|
| AuthFlow | Registration, login, JWT persistence and logout |
| Discover | Search validation, filters and AI fallback |
| PlaylistsAndLearning | Playlist management |
| StudyPlanner | Scheduling, completion, skipping and rescheduling |
| Profile | Profile information and learning preferences |
| WatchAndAi | Watch history, notes and AI interactions |

**Documented test coverage: 6 suites and 17 tests.**

### Backend Testing

**Tools:** JUnit 5, Spring Boot Test.

Run:

```powershell
cd backend
.\mvnw.cmd test
```

Backend tests cover:

- API integration.
- Authentication.
- Groq client behavior.
- YouTube client behavior.
- Production configuration.
- Profile management.
- Playlist management.
- Recommendation logic.
- Search and caching.
- Study planner functionality.
- Watch history.

**Documented coverage: 13 backend test classes.**

Test counts describe the documented test suite and are not a guarantee of a fresh execution or live third-party service availability.

---

## ☁️ Deployment Architecture

TrustTrace includes deployment configuration for a cloud-based environment.

| Component | Platform | Responsibility |
|---|---|---|
| Frontend | Vercel | React application hosting |
| Backend | Render | Spring Boot application hosting |
| Database | Supabase | PostgreSQL persistence |
| Source Control | GitHub | Version control |

### Deployment Configuration

**Frontend: Vercel**

- Vite production build.
- Static application hosting.
- SPA routing support.
- API proxy configuration through `vercel.json`.

**Backend: Render**

- Docker-based Java deployment.
- Spring Boot application.
- Production configuration validation.
- Health endpoint monitoring.

**Database: Supabase**

- PostgreSQL database.
- Flyway schema migration.
- Persistent application records.

### Deployment Endpoints

- Frontend: https://trusttrace-alpha.vercel.app
- Backend health: https://trusttrace-uw4n.onrender.com/api/health

Live availability depends on the current hosting configuration and service status.

---

## 🔮 Future Enhancements

Potential improvements include:

1. **Advanced Recommendation Evaluation:** Measure recommendation relevance using real student feedback and repeatable evaluation methods.
2. **Skill Assessment:** Introduce quizzes and topic-level assessments to understand learner proficiency.
3. **Course Quality Analysis:** Incorporate course recency, prerequisites, transcript coverage and content continuity.
4. **Improved Study Adaptation:** Refine study schedules using observed completion patterns and time-on-task data.
5. **Accessibility:** Expand caption support, keyboard navigation and screen-reader compatibility.
6. **Learning Analytics:** Provide richer insights into study consistency and progress.
7. **Monitoring:** Introduce improved API quota tracking, cache observability and service monitoring.

---

## ⚖️ Limitations

- Course discovery depends on YouTube API availability and quota.
- AI-assisted features depend on the availability and behavior of Groq.
- Recommendation quality depends on available learner information and course metadata.
- The project does not currently establish measured improvements in student learning outcomes.
- TrustTrace does not provide formal educational accreditation or certify third-party courses.

---

## 📚 Documentation

Additional project documentation is available in the `docs/` directory.

| Document | Description |
|---|---|
| [Architecture](docs/Architecture.md) | System architecture |
| [Design](docs/Design.md) | Application design |
| [PRD](docs/PRD.md) | Product requirements |
| [Rules](docs/Rules.md) | Project rules |
| [Structure](docs/Structure.md) | Repository structure |

---

## 👥 Project Team

**Project:** TrustTrace  
**Institution:** Dayananda Sagar Academy of Technology & Management  
**Department:** Computer Science and Engineering  
**Academic Year:** 2026–2027

**Project Guide:** Harsha HN

| Team Member | USN |
|---|---|
| Aditya Kumar | 1DT25CS014 |
| Aishwarya M | 1DT25CS017 |
| Ajay Aditya Reddy B S | 1DT25CS018 |
| Akshay V | 1DT25CS021 |

---

<div align="center">

### ⚡ TrustTrace

**One workspace. A more structured learning journey.**

Built with React, Java, Spring Boot, and AI-assisted learning technology.

[GitHub Repository](https://github.com/AjayAditya01/TrustTrace)

</div>
