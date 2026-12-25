# TrustTrace API Documentation

Source reviewed: backend controllers, request/response DTOs, security configuration, exception advice and services on the repository default branch. Base path is `/api`. JSON field names follow Java DTO/entity properties.

## Authentication

Registration and login return a JWT. Send it on protected requests:

```http
Authorization: Bearer <JWT>
Content-Type: application/json
```

JWT subject is the normalized email. The filter verifies signature/expiry, reloads the user and populates Spring Security's context. Sessions are stateless.

## Endpoint index

| Method | Path | Access |
|---|---|---|
| POST | `/api/auth/register` | Public |
| POST | `/api/auth/login` | Public |
| GET | `/api/search?q=&level=All&lang=en` | Public |
| POST | `/api/ai/study` | JWT |
| POST | `/api/ai/explain` | JWT |
| GET | `/api/recommendations?refresh=false` | JWT |
| POST | `/api/recommendations/refresh` | JWT |
| GET | `/api/playlists` | JWT |
| GET | `/api/playlists/{id}` | JWT |
| POST | `/api/playlists` | JWT |
| PUT | `/api/playlists/{id}` | JWT |
| DELETE | `/api/playlists/{id}` | JWT |
| POST | `/api/playlists/{id}/items` | JWT |
| DELETE | `/api/playlists/{id}/items/{itemId}` | JWT |
| GET | `/api/history` | JWT |
| POST | `/api/history` | JWT |
| PUT | `/api/history/{videoId}/complete` | JWT |
| DELETE | `/api/history/{id}` | JWT |
| DELETE | `/api/history` | JWT |
| GET | `/api/profile` | JWT |
| PUT | `/api/profile` | JWT |
| GET | `/api/profile/preferences` | JWT |
| PUT | `/api/profile/preferences` | JWT |
| GET | `/api/profile/notes` | JWT |
| GET | `/api/profile/notes/{videoId}` | JWT |
| POST | `/api/profile/notes/{videoId}` | JWT |
| DELETE | `/api/profile/notes/{videoId}` | JWT |
| GET | `/api/study-plans` | JWT |
| GET | `/api/study-plans/timeline` | JWT |
| GET | `/api/study-plans/{id}` | JWT |
| POST | `/api/study-plans` | JWT |
| PUT | `/api/study-plans/{id}/rebalance` | JWT |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/complete` | JWT |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/reschedule` | JWT |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/skip` | JWT |
| DELETE | `/api/study-plans/{id}` | JWT |
| GET | `/` | Public |
| GET | `/api/health` | Public |

## Authentication endpoints

### POST /api/auth/register

Body (`RegisterRequest`): `name` (required, nonblank), `email` (required, valid email), `password` (required, minimum 6 chars), optional `education`, `college`.

```json
{"name":"Taylor Student","education":"Undergraduate","college":"Example College","email":"taylor@example.edu","password":"at-least-six-characters"}
```

Returns **201** `AuthResponse`: `token`, `id`, `name`, `email`, `education`, `college`. Duplicate email returns 400.

### POST /api/auth/login

Body: `{"email":"taylor@example.edu","password":"your-password"}`. Both fields required; email must be valid. Returns **200** with the same `AuthResponse`. Invalid credentials return **401** with a generic message.

Auth controller applies an in-memory limit of 20 attempts per minute per derived IP/email key; excess requests return **429**. This is per-process, not distributed.

## Course search

### GET /api/search

Query parameters: `q` (default empty), `level` (default `All`), `lang` (default `en`). Example: `/api/search?q=Java%20collections&level=Beginner&lang=en`.

Returns **200** array of `CourseResult`: `videoId`, `title`, `channelTitle`, `views`, `durationSeconds`, `thumbnailUrl`, `level`, `language`, `aiReason`, nullable `aiGenerated`, `publishedAt`. Search is public. Service code uses persisted search cache and YouTube/AI ranking logic.

## AI endpoints

Both require JWT and use the authenticated principal email.

### POST /api/ai/study

Body (`StudyRequest`): optional `videoId`, `courseTitle`, `channelTitle`, `level`; required `question` (max 1,000 chars).

```json
{"videoId":"abc123","courseTitle":"Java Collections","channelTitle":"Example Channel","level":"Beginner","question":"Explain ArrayList and LinkedList."}
```

Returns **200** `StudyResponse`: `ref`, `body`, `code`, `followUps`, `model`.

### POST /api/ai/explain

Body (`CourseExplainRequest`): optional `videoId`, `channelTitle`, `level`; required nonblank `title`.

```json
{"videoId":"abc123","title":"Introduction to Data Structures","channelTitle":"Example Channel","level":"Beginner"}
```

Returns **200** `CourseExplainResponse`: `videoId`, `explanation`, `aiGenerated`. AI service applies an in-memory rate limit of 20 requests/minute. Provider/service errors may map to 502/503 application errors.

## Recommendations

- **GET /api/recommendations?refresh=false** — JWT; optional boolean `refresh`, default false. Returns **200** `RecommendationsResponseDto`.
- **POST /api/recommendations/refresh** — JWT; no body; forces refresh and returns **200** `RecommendationsResponseDto`.

The authenticated email determines the learner; clients do not provide a target user ID.

## Playlists

All routes require JWT; services scope operations to the principal email.

- **GET /api/playlists** — **200**, array of Playlist objects.
- **GET /api/playlists/{id}** — **200**, one owned Playlist; numeric ID.
- **POST /api/playlists** — body `{"name":"Java Learning"}`, name nonblank; **201** Playlist.
- **PUT /api/playlists/{id}** — same body; **200** updated Playlist.
- **DELETE /api/playlists/{id}** — **204**, no body.
- **POST /api/playlists/{id}/items** — body below; videoId/title required; **201** PlaylistItem.
- **DELETE /api/playlists/{id}/items/{itemId}** — **204**, no body.

```json
{"videoId":"abc123","title":"Java Collections Tutorial","thumbnailUrl":"https://example.invalid/image.jpg","channelTitle":"Example Channel"}
```

## Watch history

All routes require JWT.

- **GET /api/history** — **200**, array of WatchHistory.
- **POST /api/history** — body requires `videoId` and `title`; optional `thumbnailUrl`, `channelTitle`; **201** created record.
- **PUT /api/history/{videoId}/complete** — body `{"completed":true}`; **200** updated record. Only Boolean true marks complete; absent/false is false.
- **DELETE /api/history/{id}** — **204**, deletes one owned row.
- **DELETE /api/history** — **204**, clears caller's history.

## Profile and preferences

All routes require JWT.

- **GET /api/profile** — **200** `ProfileDto` (id, name, email, education, college, playlistCount, historyCount, preferences).
- **PUT /api/profile** — body is ProfileDto; `name` required. **200** updated profile.
- **GET /api/profile/preferences** — **200** `LearningPreferencesDto`.
- **PUT /api/profile/preferences** — body fields: interests, skills, skillLevel, learningGoal, preferredDuration, dailyStudyMinutes (15–480), preferredStudyDays. **200** updated DTO.
- **GET /api/profile/notes** — **200** array of VideoNotes.
- **GET /api/profile/notes/{videoId}** — **200** `{"noteContent":"..."}`.
- **POST /api/profile/notes/{videoId}** — body `{"noteContent":"..."}`; missing field defaults to empty string; **200** `{"status":"saved"}`.
- **DELETE /api/profile/notes/{videoId}** — **204**.

Note save is implemented with a raw Map body rather than a validated DTO.

## Study planner

All routes require JWT.

- **GET /api/study-plans** — **200**, array of StudyPlan.
- **GET /api/study-plans/timeline** — **200**, StudyTimelineDto.
- **GET /api/study-plans/{id}** — **200**, one owned plan.
- **POST /api/study-plans** — **201**, creates plan. Body `StudyPlanCreateRequest`: required nonblank `learningGoal`, at least one `courses` item; `dailyMinutes` 15–480; optional title, skillLevel, preferredDays, startDate, targetDate.
- **PUT /api/study-plans/{id}/rebalance** — **200** updated plan. Optional body fields dailyMinutes (15–480), preferredDays, targetDate, lighterPace.
- **PUT /api/study-plans/{planId}/sessions/{sessionId}/complete** — optional body `{"actualMinutes":35}`; if supplied 1–720; **200** updated plan.
- **PUT /api/study-plans/{planId}/sessions/{sessionId}/reschedule** — required body `{"scheduledDate":"2027-01-04"}` using ISO date; **200** updated plan.
- **PUT /api/study-plans/{planId}/sessions/{sessionId}/skip** — no body; **200** updated plan.
- **DELETE /api/study-plans/{id}** — **204**.

Example create body:

```json
{
  "title":"Java Fundamentals",
  "learningGoal":"Prepare for Java interviews",
  "skillLevel":"Beginner",
  "dailyMinutes":60,
  "preferredDays":"MON,TUE,WED,THU,FRI",
  "startDate":"2026-12-28",
  "targetDate":"2027-02-28",
  "courses":[{"videoId":"abc123","title":"Java Basics","channelTitle":"Example Channel","thumbnailUrl":"https://example.invalid/image.jpg"}]
}
```

## Health endpoints

- **GET /** — public; **200** `{"status":"UP","app":"TrustTrace API","version":"1.0"}`.
- **GET /api/health** — public; tests DataSource connection. **200** when valid, **503** when unavailable; response has status, database and epoch-millisecond timestamp string. Does not probe Groq or YouTube.

## Error responses

| Status | Meaning |
|---|---|
| 400 | DTO validation, malformed JSON/missing parameter, duplicate registration |
| 401 | Invalid credentials or missing/invalid/expired JWT |
| 403 | Access denied |
| 429 | Auth or AI in-memory rate limit |
| 500 | Unexpected server error |
| 502/503 | Upstream/provider errors where service code maps them |
| 503 | Database health check failed |
| 204 | Successful delete; empty body |

Global exception response generally contains `status`, `message`, `timestamp`. Security entry point/access-denied handler return JSON `status` and `message`. Unexpected errors are logged server-side and returned with a generic message.

## Implementation notes

Public security matchers are `/`, `/api/health`, `/api/auth/**`, `/api/search/**`, `/error`; other application routes require authentication. Authenticated controllers use `@AuthenticationPrincipal UserDetails`. Entity-returning APIs expose persistence model properties; DTO response contracts are preferable for future compatibility. Request validation is strongest on DTO-backed endpoints; raw Map payloads and query parameters have fewer explicit constraints.
