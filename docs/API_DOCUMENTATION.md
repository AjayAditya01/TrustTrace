# TrustTrace REST API Documentation

> Source reviewed: `main` at repository revision `b9e72fd91578400503d342bb6cda3c1e684d5a5d`. This document describes controller mappings and DTO/entity shapes found in the backend source. Examples are illustrative values, not live responses.

## 1. Overview

The backend is a Java 21 / Spring Boot REST application. JSON APIs are rooted at `/api`; local default port is `8090` and the Render container uses `PORT` (normally 8080). Controllers delegate business rules to services and persistence to Spring Data repositories.

| Area | Base path | Authentication |
|---|---|---|
| Authentication | `/api/auth` | Public |
| Course search | `/api/search` | Public |
| AI assistant | `/api/ai` | JWT required |
| Recommendations | `/api/recommendations` | JWT required |
| Playlists | `/api/playlists` | JWT required |
| Watch history | `/api/history` | JWT required |
| Profile, preferences and notes | `/api/profile` | JWT required |
| Study planner | `/api/study-plans` | JWT required |
| Health | `/`, `/api/health` | Public |

### Authentication header

After registration or login, the response contains a signed JWT in `token`. Send it on protected requests:

```http
Authorization: Bearer <JWT>
Content-Type: application/json
```

The JWT subject is the normalized user email. The JWT filter validates the signature and expiry, loads the current user through `CustomUserDetailsService`, and places the principal in Spring Security's context. No server-side HTTP session is used. Authentication failures normally produce HTTP 401; authenticated requests denied by authorization rules produce HTTP 403.

## 2. Endpoint summary

| Method | Endpoint | Purpose | Auth |
|---|---|---|---|
| POST | `/api/auth/register` | Create account and issue token | No |
| POST | `/api/auth/login` | Authenticate and issue token | No |
| GET | `/api/search?q=&level=&lang=` | Search YouTube learning content | No |
| POST | `/api/ai/study` | Ask study assistant | Yes |
| POST | `/api/ai/explain` | Explain a course | Yes |
| GET | `/api/recommendations?refresh=false` | Get personalized recommendations | Yes |
| POST | `/api/recommendations/refresh` | Force recommendation refresh | Yes |
| GET | `/api/playlists` | List user's playlists | Yes |
| GET | `/api/playlists/{id}` | Read one playlist | Yes |
| POST | `/api/playlists` | Create playlist | Yes |
| PUT | `/api/playlists/{id}` | Rename/update playlist | Yes |
| DELETE | `/api/playlists/{id}` | Delete playlist | Yes |
| POST | `/api/playlists/{id}/items` | Add video | Yes |
| DELETE | `/api/playlists/{id}/items/{itemId}` | Remove video | Yes |
| GET | `/api/history` | List watch history | Yes |
| POST | `/api/history` | Record watched video | Yes |
| PUT | `/api/history/{videoId}/complete` | Set completion state | Yes |
| DELETE | `/api/history/{id}` | Delete history entry | Yes |
| DELETE | `/api/history` | Clear user's history | Yes |
| GET | `/api/profile` | Read profile | Yes |
| PUT | `/api/profile` | Update profile | Yes |
| GET | `/api/profile/preferences` | Read learning preferences | Yes |
| PUT | `/api/profile/preferences` | Update learning preferences | Yes |
| GET | `/api/profile/notes` | List video notes | Yes |
| GET | `/api/profile/notes/{videoId}` | Read one note | Yes |
| POST | `/api/profile/notes/{videoId}` | Save/upsert note | Yes |
| DELETE | `/api/profile/notes/{videoId}` | Delete note | Yes |
| GET | `/api/study-plans` | List study plans | Yes |
| GET | `/api/study-plans/timeline` | Get timeline | Yes |
| GET | `/api/study-plans/{id}` | Get one plan | Yes |
| POST | `/api/study-plans` | Create plan | Yes |
| PUT | `/api/study-plans/{id}/rebalance` | Rebalance plan | Yes |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/complete` | Complete session | Yes |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/reschedule` | Reschedule session | Yes |
| PUT | `/api/study-plans/{planId}/sessions/{sessionId}/skip` | Skip session | Yes |
| DELETE | `/api/study-plans/{id}` | Delete plan | Yes |
| GET | `/` | Root status | No |
| GET | `/api/health` | Health and database check | No |

## 3. Authentication

### POST /api/auth/register

Creates a user, hashes the password using the configured BCrypt encoder, and returns an authentication response. The email is trimmed and lower-cased before lookup/storage. The controller applies a per-client/email in-memory rate limit (20 attempts per 60-second window).

**Authentication:** Not required.

**Request body — RegisterRequest**

| Field | Type | Required / validation |
|---|---|---|
| `name` | string | Required, non-blank |
| `education` | string | Optional |
| `college` | string | Optional |
| `email` | string | Required, valid email |
| `password` | string | Required, minimum 6 characters |

```json
{
  "name": "Sam Student",
  "education": "B.E. Computer Science",
  "college": "Example Institute",
  "email": "sam@example.edu",
  "password": "<password>"
}
```

**Success:** `201 Created`

**Response — AuthResponse**

```json
{
  "token": "<signed-jwt>",
  "id": 42,
  "name": "Sam Student",
  "email": "sam@example.edu",
  "education": "B.E. Computer Science",
  "college": "Example Institute"
}
```

**Errors:** `400` when the email already exists or request validation fails; `429` when the in-memory authentication rate limit is exceeded. Validation errors use the common error structure below.

### POST /api/auth/login

Authenticates the normalized email/password pair and returns a newly issued JWT.

**Authentication:** Not required.

**Request body — LoginRequest**

```json
{
  "email": "sam@example.edu",
  "password": "<password>"
}
```

Both fields are required; email must be syntactically valid.

**Success:** `200 OK`, same `AuthResponse` structure as registration.

**Errors:** `400` for DTO validation; `401` for either an unknown email or incorrect password (same public message); `429` for rate limiting.

## 4. Course search

### GET /api/search

Queries the YouTube Data API through the backend, applies ranking/explanation logic, and caches non-empty results. The search service rejects an empty query and queries longer than 200 characters. Cache entries are considered fresh for 24 hours; stale cached data may be served if YouTube reports quota exhaustion (429).

**Authentication:** Not required.

**Query parameters**

| Parameter | Type | Default | Meaning |
|---|---|---|---|
| `q` | string | empty | Search text; must be non-empty |
| `level` | string | `All` | Requested learning level |
| `lang` | string | `en` | Language filter |

**Example**

```http
GET /api/search?q=data%20structures&level=Beginner&lang=en
```

**Success:** `200 OK`, JSON array of `CourseResult`.

```json
[
  {
    "videoId": "abc123",
    "title": "Data Structures Full Course",
    "channelTitle": "Example Learning",
    "views": 125000,
    "durationSeconds": 7200,
    "thumbnailUrl": "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
    "level": "Beginner",
    "language": "en",
    "aiReason": "Suitable introductory coverage for the requested topic.",
    "aiGenerated": true,
    "publishedAt": "2025-01-10T00:00:00Z"
  }
]
```

Fields correspond to `CourseResult`; values such as `views`, `durationSeconds`, `aiReason` and `aiGenerated` may be null depending on upstream data/ranking. Errors include `400` for invalid query and upstream/service errors such as `429`, `502`, `503` or `504` as mapped by the client/services.

## 5. AI assistant

Both endpoints require a JWT and use the authenticated email to retrieve user context. The AI service enforces an in-memory per-user limit of 20 calls per minute. Groq credentials remain server-side.

### POST /api/ai/study

**Request body — StudyRequest**

| Field | Type | Required / constraints |
|---|---|---|
| `videoId` | string | Optional; used to load saved notes |
| `courseTitle` | string | Optional |
| `channelTitle` | string | Optional |
| `level` | string | Optional |
| `question` | string | Required, non-blank, maximum 1,000 characters |

```json
{
  "videoId": "abc123",
  "courseTitle": "Data Structures",
  "channelTitle": "Example Learning",
  "level": "Beginner",
  "question": "Explain the difference between a stack and a queue."
}
```

**Success:** `200 OK`, `StudyResponse`.

```json
{
  "ref": "Stack vs Queue",
  "body": "A stack follows last-in, first-out order, while a queue follows first-in, first-out order.",
  "code": null,
  "followUps": ["What is a stack operation?", "Where are queues used?"],
  "model": "openai/gpt-oss-20b"
}
```

`code` may be null; `followUps` is a list of strings. The implementation includes saved video notes in the prompt when a video ID is supplied (notes are truncated to 1,500 characters).

### POST /api/ai/explain

**Request body — CourseExplainRequest**

```json
{
  "videoId": "abc123",
  "title": "Data Structures Full Course",
  "channelTitle": "Example Learning",
  "level": "Beginner"
}
```

`title` is required and non-blank; other fields are optional.

**Success:** `200 OK`.

```json
{
  "videoId": "abc123",
  "explanation": "Covers core data structures useful for coursework and technical interviews.",
  "aiGenerated": true
}
```

**AI errors:** `429` for application or upstream rate limits; `503` if the Groq key is absent; `502` for upstream/authentication/invalid-response failures; `504` for network timeout. DTO validation failures return `400`.

## 6. Recommendations

### GET /api/recommendations

Returns recommendations for the authenticated user, using the user's profile/preferences and learning activity. The `refresh` query parameter defaults to false.

**Authentication:** Required.

**Query parameters:** `refresh` (boolean, optional, default `false`).

**Success:** `200 OK`, `RecommendationsResponseDto`. The exact nested response fields are defined by the DTO and are intentionally not reduced to a guessed schema here; it contains recommendation data and the AI/fallback state produced by the service.

### POST /api/recommendations/refresh

Forces recommendation generation by invoking the same service with `refresh=true`.

**Authentication:** Required. **Body:** None. **Success:** `200 OK`, same response type as GET.

## 7. Playlists

All playlist operations are scoped to the authenticated user. The service resolves the current user and checks playlist ownership before reading or mutating a playlist.

### GET /api/playlists

Returns the user's playlists as a JSON array of `Playlist` objects. A playlist contains `id`, `userId`, `name`, `createdAt`, and `items`.

**Success:** `200 OK`.

### GET /api/playlists/{id}

Returns one playlist owned by the current user, including its playlist items.

**Path:** `id` is the numeric playlist ID. **Success:** `200 OK`. A missing or non-owned playlist is reported through the service's API exception.

### POST /api/playlists

Creates a playlist.

**Request — PlaylistRequest**

```json
{ "name": "Java Fundamentals" }
```

`name` is required and non-blank. **Success:** `201 Created`, a `Playlist` object.

### PUT /api/playlists/{id}

Updates the playlist name using the same `PlaylistRequest` body. **Success:** `200 OK`, updated `Playlist`.

### DELETE /api/playlists/{id}

Deletes a playlist owned by the current user. **Success:** `204 No Content`.

### POST /api/playlists/{id}/items

Adds a video to an owned playlist.

**Request — PlaylistItemRequest**

```json
{
  "videoId": "abc123",
  "title": "Java Fundamentals",
  "thumbnailUrl": "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
  "channelTitle": "Example Learning"
}
```

`videoId` and `title` are required and non-blank; thumbnail and channel are optional. **Success:** `201 Created`, a `PlaylistItem` object (`id`, `videoId`, `title`, `thumbnailUrl`, `channelTitle`, `addedAt`).

### DELETE /api/playlists/{id}/items/{itemId}

Removes the specified item from a playlist owned by the user. **Success:** `204 No Content`.

## 8. Watch history

All operations act on the authenticated user's records.

### GET /api/history

Returns an array of `WatchHistory` entries: `id`, `userId`, `videoId`, `title`, `thumbnailUrl`, `channelTitle`, `completed`, and `watchedAt`. **Success:** `200 OK`.

### POST /api/history

Records a video view.

**Request — WatchHistoryRequest**

```json
{
  "videoId": "abc123",
  "title": "Java Fundamentals",
  "thumbnailUrl": "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
  "channelTitle": "Example Learning"
}
```

`videoId` and `title` are required. **Success:** `201 Created`, a `WatchHistory` entity.

### PUT /api/history/{videoId}/complete

Sets the completion flag. **Request body:**

```json
{ "completed": true }
```

Missing or non-true values are interpreted as false by the controller. **Success:** `200 OK`, updated `WatchHistory`.

### DELETE /api/history/{id}

Deletes one history record belonging to the current user. **Success:** `204 No Content`.

### DELETE /api/history

Clears the current user's watch history. **Success:** `204 No Content`.

## 9. User profile

### GET /api/profile

Returns `ProfileDto`: `id`, `name`, `email`, `education`, `college`, `playlistCount`, `historyCount`, and nested `preferences` (which may be null).

**Success:** `200 OK`.

### PUT /api/profile

Updates profile fields for the current user.

```json
{
  "name": "Sam Student",
  "email": "sam@example.edu",
  "education": "B.E. Computer Science",
  "college": "Example Institute"
}
```

`name` is required and non-blank. **Success:** `200 OK`, updated `ProfileDto`. The server derives the account from the authenticated principal; clients should not supply a user ID to select another account.

### GET /api/profile/preferences

Returns the current user's `LearningPreferencesDto`.

### PUT /api/profile/preferences

Updates preferences. Fields: `interests`, `skills`, `skillLevel`, `learningGoal`, `preferredDuration`, `dailyStudyMinutes`, and `preferredStudyDays`. Daily minutes are constrained to 15–480.

```json
{
  "interests": "Java, Data Structures",
  "skills": "C, Python",
  "skillLevel": "Beginner",
  "learningGoal": "Placements & Interviews",
  "preferredDuration": "any",
  "dailyStudyMinutes": 60,
  "preferredStudyDays": "MON,TUE,WED,THU,FRI"
}
```

Both preference endpoints return `200 OK` and a `LearningPreferencesDto`.

### GET /api/profile/notes

Returns the user's video notes as an array of `VideoNotes` objects (`id`, `userId`, `videoId`, `noteContent`, `updatedAt`).

### GET /api/profile/notes/{videoId}

Returns a map containing `noteContent`.

```json
{ "noteContent": "Remember the LIFO property." }
```

### POST /api/profile/notes/{videoId}

Creates or updates a note for the video. Request body:

```json
{ "noteContent": "Remember the LIFO property." }
```

The controller defaults a missing `noteContent` to an empty string. Success is `200 OK`:

```json
{ "status": "saved" }
```

### DELETE /api/profile/notes/{videoId}

Deletes the user's note for the video. **Success:** `204 No Content`.

## 10. Study planner

### GET /api/study-plans

Returns the authenticated user's plans as an array of `StudyPlan` entities. The plan response includes its sessions and milestones.

### GET /api/study-plans/timeline

Returns a `StudyTimelineDto` for the current user. The DTO defines the exact timeline grouping and fields.

### GET /api/study-plans/{id}

Returns one plan owned by the current user. **Success:** `200 OK`.

### POST /api/study-plans

Creates a plan and generates its scheduled sessions/milestones.

**Request — StudyPlanCreateRequest**

```json
{
  "title": "Java and DSA",
  "learningGoal": "Prepare for technical interviews",
  "skillLevel": "Beginner",
  "dailyMinutes": 60,
  "preferredDays": "MON,TUE,WED,THU,FRI",
  "startDate": "2026-12-28",
  "targetDate": "2027-02-28",
  "courses": [
    {
      "videoId": "abc123",
      "title": "Java Fundamentals",
      "channelTitle": "Example Learning",
      "thumbnailUrl": "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
      "durationSeconds": 7200
    }
  ]
}
```

`learningGoal` is required; `courses` must contain at least one entry; each course title is required. `dailyMinutes` must be 15–480. Dates are ISO `yyyy-MM-dd` values. `title`, skill level, daily minutes and preferred days have server-side defaults/derivation where applicable.

**Success:** `201 Created`, a `StudyPlan` with generated child sessions and milestones.

### PUT /api/study-plans/{id}/rebalance

Rebalances a plan's schedule.

```json
{
  "dailyMinutes": 45,
  "preferredDays": "MON,WED,FRI,SAT",
  "targetDate": "2027-03-15",
  "lighterPace": true
}
```

All fields are optional; if `dailyMinutes` is supplied it must be 15–480. **Success:** `200 OK`, updated `StudyPlan`.

### PUT /api/study-plans/{planId}/sessions/{sessionId}/complete

Marks the session complete; request body is optional.

```json
{ "actualMinutes": 35 }
```

When supplied, actual minutes must be 1–720. **Success:** `200 OK`, updated `StudyPlan`.

### PUT /api/study-plans/{planId}/sessions/{sessionId}/reschedule

Moves a session to a new date.

```json
{ "scheduledDate": "2027-01-05" }
```

`scheduledDate` is required and uses ISO date format. **Success:** `200 OK`, updated `StudyPlan`.

### PUT /api/study-plans/{planId}/sessions/{sessionId}/skip

Marks a session skipped. No request body. **Success:** `200 OK`, updated `StudyPlan`.

### DELETE /api/study-plans/{id}

Deletes a plan. Child sessions and milestones are configured for cascade deletion. **Success:** `204 No Content`.

## 11. Health endpoints

### GET /

Returns a lightweight application status:

```json
{ "status": "UP", "app": "TrustTrace API", "version": "1.0" }
```

**Success:** `200 OK`. This is not a database readiness test.

### GET /api/health

Attempts to obtain a datasource connection and calls `Connection.isValid(2)`. If the datasource is unavailable or validation fails, it returns `503 Service Unavailable`.

**Success / failure response:**

```json
{
  "status": "UP",
  "database": "UP",
  "timestamp": "1798459200000"
}
```

The timestamp is the current Unix epoch in milliseconds represented as a string. When the database check fails, both status fields are `DOWN`.

## 12. Error handling and status codes

The `GlobalExceptionHandler` maps application exceptions and common binding failures to JSON. Most error bodies contain `status`, `message`, and `timestamp`.

```json
{
  "status": 400,
  "message": "question: Question is required",
  "timestamp": "2026-12-25T10:30:00"
}
```

| HTTP status | Meaning in this API |
|---|---|
| 200 | Successful read/update/action |
| 201 | Resource created |
| 204 | Successful delete with no body |
| 400 | Invalid DTO, malformed JSON, missing request parameter, duplicate registration or invalid business input |
| 401 | Missing/invalid/expired JWT on protected endpoint, or invalid login credentials |
| 403 | Access denied |
| 404 | Resource not found where service maps absence to not-found |
| 429 | Authentication or AI rate limit; may also represent upstream quota |
| 502 | Upstream Groq/YouTube or invalid external response |
| 503 | External service key unavailable or dependency unavailable |
| 504 | External request timeout |
| 500 | Unexpected unhandled server error |
| 503 | Health endpoint reports database down |

The global handler explicitly handles `ApiException`, `MethodArgumentNotValidException`, malformed JSON/missing query parameter, and generic exceptions. Generic errors return a non-specific public message while the exception is logged server-side. Security's authentication entry point and access-denied handler independently return compact JSON bodies for 401 and 403.

## 13. Operational notes

- The search endpoint is intentionally public; it calls YouTube from the backend and persists shared search-cache entries.
- Protected resources derive the user identity from the JWT principal. Services should continue enforcing ownership at the data-access/business layer.
- Groq and YouTube API keys are backend configuration only; they must not be sent to the browser.
- The API returns entity-shaped JSON for several resources (playlist, history and study-plan operations). Clients should tolerate nullable timestamp/optional metadata fields as reflected in the entity schema.
- This is a source-derived API reference, not an OpenAPI/Swagger contract. No generated OpenAPI specification was identified in the reviewed files.
