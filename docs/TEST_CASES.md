# TrustTrace Functional Test Cases

**Execution state:** All cases below are **Not Run** in this document. The expected results are testable expectations based on the current API documentation and repository implementation; actual results must be entered only after execution.

## Test execution conventions

- Execute against a non-production build and disposable test database.
- Use synthetic accounts and provider stubs/test credentials.
- For authenticated cases, obtain a valid JWT through the documented registration/login flow.
- Record the build/commit, environment, browser/API client, timestamp and evidence for every execution.
- \`Actual result\` remains \`Pending execution\` until a tester records observed behavior.
- \`Status\` values: \`Not Run\`, \`Pass\`, \`Fail\`. Use a separate execution log for Blocked cases if the project adopts that status.

## A. Authentication

### TC-AUTH-001 — Register with valid user details
- **Feature/module:** Authentication / Registration
- **Test scenario:** Create a new account using valid name, email and password with optional education/college.
- **Preconditions:** Email is not registered; API and test database are available.
- **Test steps:**
  1. Submit \`POST /api/auth/register\` with a valid name, valid email, password of at least six characters and optional profile fields.
  2. Inspect HTTP status and JSON response.
  3. Query the account through the supported login/profile flow.
- **Expected result:** HTTP 201; response contains token and public user fields; password is not returned; account can authenticate.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-002 — Reject duplicate registration email
- **Feature/module:** Authentication / Registration
- **Test scenario:** Register an email address that already exists.
- **Preconditions:** An account with the target email exists.
- **Test steps:**
  1. Submit a second registration request using the same email.
  2. Inspect status and response body.
- **Expected result:** Request is rejected with HTTP 400 as documented; no duplicate user is created.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-003 — Validate required registration fields
- **Feature/module:** Authentication / Registration
- **Test scenario:** Submit missing/blank name, missing email or missing password.
- **Preconditions:** Registration endpoint is available.
- **Test steps:**
  1. Send requests with each required field omitted or blank.
  2. Send a malformed email and a password shorter than six characters.
  3. Inspect validation responses.
- **Expected result:** Invalid payloads are rejected with HTTP 400; no account is persisted.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-004 — Login with valid credentials
- **Feature/module:** Authentication / Login
- **Test scenario:** Authenticate an existing user with correct email and password.
- **Preconditions:** User account exists and password is known to tester.
- **Test steps:**
  1. Submit \`POST /api/auth/login\` with valid credentials.
  2. Inspect status and response fields.
  3. Use returned token on a protected endpoint.
- **Expected result:** HTTP 200; response contains JWT and public profile fields; protected request is accepted.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-005 — Reject incorrect password
- **Feature/module:** Authentication / Login
- **Test scenario:** Login with an existing email and incorrect password.
- **Preconditions:** Existing test account.
- **Test steps:**
  1. Submit login with correct email and incorrect password.
  2. Inspect status and error message.
- **Expected result:** HTTP 401 with generic invalid-credentials message; no token issued and no sensitive account detail disclosed.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-006 — Reject unknown email
- **Feature/module:** Authentication / Login
- **Test scenario:** Login with an email not present in the database.
- **Preconditions:** Use a unique unregistered email.
- **Test steps:**
  1. Submit login with the unknown email and any password.
  2. Inspect status and response.
- **Expected result:** HTTP 401 with a generic authentication failure; no token issued.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-007 — Reject malformed, tampered or expired JWT
- **Feature/module:** Authentication / JWT filter
- **Test scenario:** Access a protected endpoint with invalid bearer tokens.
- **Preconditions:** Protected endpoint and valid control token are available.
- **Test steps:**
  1. Send request with malformed token.
  2. Send request with a token whose signature has been modified.
  3. Send request with an expired token.
  4. Compare with a valid-token request.
- **Expected result:** Invalid/expired tokens do not authenticate; protected resource returns HTTP 401. Valid token authenticates normally.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-008 — Deny anonymous access to protected resources
- **Feature/module:** Authentication / Authorization
- **Test scenario:** Request protected endpoints without Authorization header.
- **Preconditions:** Backend is running.
- **Test steps:**
  1. Call \`GET /api/playlists\`, \`GET /api/history\` and \`GET /api/profile\` without a token.
  2. Inspect each response.
- **Expected result:** Protected requests return HTTP 401; public endpoints such as health and search remain accessible according to the API contract.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-009 — Logout clears client authentication state
- **Feature/module:** Authentication / Frontend logout
- **Test scenario:** Sign out from an authenticated browser session.
- **Preconditions:** User is logged in and frontend stores the session token/user state.
- **Test steps:**
  1. Trigger the application's logout control.
  2. Inspect application storage and auth context.
  3. Navigate directly to a protected frontend route and refresh.
- **Expected result:** Client-side token/user state is cleared and protected UI requires authentication. Note: API documentation describes stateless JWT and no server-side revocation/logout endpoint; this test does not expect an already-issued token to be revoked server-side.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-010 — Prevent cross-user access to owned data
- **Feature/module:** Authentication / Resource ownership
- **Test scenario:** User B attempts to access a resource created by User A.
- **Preconditions:** Two accounts exist; User A owns a playlist and study plan.
- **Test steps:**
  1. Authenticate as User A and create a playlist/plan.
  2. Authenticate as User B.
  3. Request User A's resource IDs and attempt update/delete operations.
- **Expected result:** User B cannot read or mutate User A's private resources; API returns the implementation's not-found/forbidden response without leaking private data.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AUTH-011 — Enforce login attempt rate limit
- **Feature/module:** Authentication / Abuse protection
- **Test scenario:** Exceed the documented login attempt threshold.
- **Preconditions:** Isolated backend process; test IP/email key is not already rate-limited.
- **Test steps:**
  1. Submit repeated login requests for the same derived IP/email key.
  2. Continue beyond 20 attempts within one minute.
  3. Inspect the response after the threshold.
- **Expected result:** Excess attempts are rejected with HTTP 429 as documented. The limiter is per process; do not infer cluster-wide behavior.
- **Actual result:** Pending execution.
- **Status:** Not Run

## B. Course discovery and recommendations

### TC-DISC-001 — Search for a valid course topic
- **Feature/module:** Course Discovery / Search
- **Test scenario:** Search a non-empty topic such as Java collections.
- **Preconditions:** YouTube API test stub/credentials configured; backend available.
- **Test steps:**
  1. Call \`GET /api/search?q=Java%20collections&level=All&lang=en\`.
  2. Inspect returned course array and metadata.
- **Expected result:** HTTP 200 with course result objects containing real provider video identifiers and available metadata; response follows documented schema.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-002 — Handle empty search query
- **Feature/module:** Course Discovery / Search validation
- **Test scenario:** Search with omitted or empty \`q\`.
- **Preconditions:** Backend available.
- **Test steps:**
  1. Call \`GET /api/search\` and \`GET /api/search?q=\`.
  2. Inspect response and provider calls.
- **Expected result:** Application follows the documented default-empty-query behavior safely; it must not crash or fabricate course results. Record the precise observed contract.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-003 — Handle invalid or unsupported filter values
- **Feature/module:** Course Discovery / Filters
- **Test scenario:** Supply unexpected level/language values.
- **Preconditions:** Search endpoint available.
- **Test steps:**
  1. Call search with an unsupported \`level\` value.
  2. Call search with an unexpected \`lang\` value.
  3. Inspect response and filtering behavior.
- **Expected result:** Request is handled safely and consistently; no server error or malformed result. Exact normalization/rejection behavior must match implementation.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-004 — Apply level filter
- **Feature/module:** Course Discovery / Level filtering
- **Test scenario:** Filter course results for Beginner level.
- **Preconditions:** Controlled result fixture includes multiple levels.
- **Test steps:**
  1. Search with \`level=Beginner\`.
  2. Inspect each returned course's level and UI filter state.
- **Expected result:** Returned/displayed results respect the selected level according to search service behavior.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-005 — Apply language filter
- **Feature/module:** Course Discovery / Language filtering
- **Test scenario:** Search using a selected language.
- **Preconditions:** Controlled provider fixture contains distinguishable language metadata.
- **Test steps:**
  1. Search with a supported language code such as \`lang=en\`.
  2. Inspect results and selected filter.
- **Expected result:** Search service applies the requested language behavior and renders consistent results.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-006 — Handle YouTube API quota or upstream failure
- **Feature/module:** Course Discovery / YouTube integration
- **Test scenario:** YouTube returns quota/rate-limit or server error.
- **Preconditions:** MockRestServiceServer or controlled test double available.
- **Test steps:**
  1. Configure provider stub to return a quota-related 403/429 or 5xx response.
  2. Submit a search request.
  3. Inspect status, error body and logs.
- **Expected result:** Provider failure is mapped to a controlled API error; no fabricated YouTube links or raw stack trace is returned.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-007 — Handle missing YouTube API key
- **Feature/module:** Course Discovery / Configuration
- **Test scenario:** Search when YouTube API key is absent.
- **Preconditions:** Isolated test configuration with empty key.
- **Test steps:**
  1. Instantiate/call YouTube client with missing key.
  2. Trigger a search request.
  3. Inspect mapped API response.
- **Expected result:** Client reports service-unavailable behavior (HTTP 503 in the existing client test contract); no dummy data is returned.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-008 — Verify Shorts filtering and metadata decoding
- **Feature/module:** Course Discovery / YouTube response mapping
- **Test scenario:** Provider response contains a full course and a Shorts item with HTML-encoded title.
- **Preconditions:** YouTube client HTTP stub configured.
- **Test steps:**
  1. Return controlled search and video-details payloads.
  2. Invoke search.
  3. Inspect title decoding, duration and included items.
- **Expected result:** HTML entities are decoded; Shorts are filtered according to client logic; full-length video metadata is retained.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-009 — Verify AI ranking and explanation
- **Feature/module:** Course Discovery / Groq ranking
- **Test scenario:** Groq returns valid ranking/explanation JSON.
- **Preconditions:** Groq client HTTP stub returns a valid Chat Completions envelope and expected content.
- **Test steps:**
  1. Submit a course search with controlled candidate courses.
  2. Stub Groq response with explanations for candidate video IDs.
  3. Inspect ranking, explanation and AI-generated indicator.
- **Expected result:** Valid AI output is parsed and associated with the correct candidate video IDs; response indicates AI-generated ranking where supported.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-010 — Verify heuristic fallback ranking
- **Feature/module:** Course Discovery / Fallback ranking
- **Test scenario:** Groq key is missing or AI ranking unavailable.
- **Preconditions:** Groq client configured without key or stubbed to fail; candidate courses available.
- **Test steps:**
  1. Request ranking/search.
  2. Inspect result ordering, explanations and AI status.
- **Expected result:** Heuristic ranking path is used where implemented, explanations identify heuristic fallback and AI-generated indicator is false; no AI success is falsely reported.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-DISC-011 — Reuse cached search response
- **Feature/module:** Course Discovery / Search cache
- **Test scenario:** Repeat an identical search within cache validity.
- **Preconditions:** Search cache enabled; provider calls observable through stub.
- **Test steps:**
  1. Submit a search and record provider calls.
  2. Repeat identical query/filter parameters.
  3. Inspect response and provider call count.
- **Expected result:** A valid cache hit returns the cached response and avoids redundant upstream search work according to cache implementation.
- **Actual result:** Pending execution.
- **Status:** Not Run

## C. AI study assistant

### TC-AI-001 — Submit a valid study question
- **Feature/module:** AI Assistant / Study endpoint
- **Test scenario:** Ask a relevant question about a selected course.
- **Preconditions:** Authenticated user; Groq stub returns valid structured response.
- **Test steps:**
  1. Submit \`POST /api/ai/study\` with a non-empty question and optional course/video context.
  2. Inspect response fields.
- **Expected result:** HTTP 200 with documented study response fields (\`ref\`, \`body\`, \`code\`, \`followUps\`, \`model\`) populated according to the response.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-002 — Reject empty study prompt
- **Feature/module:** AI Assistant / Input validation
- **Test scenario:** Submit blank or whitespace-only question.
- **Preconditions:** Authenticated user.
- **Test steps:**
  1. Submit \`POST /api/ai/study\` with empty question.
  2. Repeat with whitespace-only question.
  3. Inspect validation response.
- **Expected result:** Request is rejected as invalid (HTTP 400 according to validation contract); Groq is not called.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-003 — Enforce maximum question length
- **Feature/module:** AI Assistant / Input validation
- **Test scenario:** Submit a question exceeding 1,000 characters.
- **Preconditions:** Authenticated user.
- **Test steps:**
  1. Submit a 1,001-character question.
  2. Inspect status and provider call count.
- **Expected result:** Request is rejected with HTTP 400; oversized prompt is not sent to Groq.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-004 — Handle missing Groq API key
- **Feature/module:** AI Assistant / Configuration
- **Test scenario:** Invoke study assistant without configured Groq key.
- **Preconditions:** Test configuration has empty Groq key; authenticated request.
- **Test steps:**
  1. Submit valid study question.
  2. Inspect status and error response.
- **Expected result:** Service-unavailable response (503 in existing Groq client test contract); no fabricated assistant answer.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-005 — Handle Groq rate limit or server failure
- **Feature/module:** AI Assistant / Provider resilience
- **Test scenario:** Groq returns 429 or 5xx.
- **Preconditions:** Groq HTTP stub.
- **Test steps:**
  1. Configure provider stub to return rate limit.
  2. Submit valid question.
  3. Repeat with provider 5xx response.
- **Expected result:** Failure is mapped to controlled error handling; application remains responsive and does not expose provider secrets or stack traces.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-006 — Handle malformed or incomplete Groq response
- **Feature/module:** AI Assistant / Response parsing
- **Test scenario:** Provider returns invalid JSON, empty choices or missing message content.
- **Preconditions:** Groq HTTP stub.
- **Test steps:**
  1. Return malformed JSON.
  2. Return valid envelope with missing/empty content.
  3. Invoke assistant and inspect behavior.
- **Expected result:** Parsing failure is handled safely with a controlled error; no malformed response is presented as a valid study answer.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-AI-007 — Explain a selected course
- **Feature/module:** AI Assistant / Course explanation
- **Test scenario:** Request explanation for a course with context.
- **Preconditions:** Authenticated user; Groq stub returns valid explanation response.
- **Test steps:**
  1. Submit \`POST /api/ai/explain\` with course/video details.
  2. Inspect response and frontend rendering.
- **Expected result:** Valid explanation is returned and displayed in the expected UI state; errors are surfaced if provider fails.
- **Actual result:** Pending execution.
- **Status:** Not Run

## D. Playlists

### TC-PLAY-001 — Create a playlist
- **Feature/module:** Playlists / Create
- **Test scenario:** Create a playlist with a valid name.
- **Preconditions:** Authenticated user.
- **Test steps:**
  1. Submit create request through UI or \`POST /api/playlists\`.
  2. Retrieve playlist collection.
- **Expected result:** Playlist is created for the authenticated user and appears in collection.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-002 — Reject invalid playlist name
- **Feature/module:** Playlists / Validation
- **Test scenario:** Create playlist with blank or invalid name.
- **Preconditions:** Authenticated user.
- **Test steps:**
  1. Submit blank name.
  2. Submit whitespace-only name.
  3. Inspect validation response.
- **Expected result:** Invalid request is rejected; no empty playlist is stored.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-003 — Rename an existing playlist
- **Feature/module:** Playlists / Update
- **Test scenario:** Change playlist name.
- **Preconditions:** Authenticated user owns an existing playlist.
- **Test steps:**
  1. Submit \`PUT /api/playlists/{id}\` with a valid new name.
  2. Retrieve playlist.
- **Expected result:** Playlist name is updated and persists after reload; playlist items remain associated.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-004 — Delete a playlist
- **Feature/module:** Playlists / Delete
- **Test scenario:** Delete an owned playlist.
- **Preconditions:** Authenticated user owns a playlist with at least one item.
- **Test steps:**
  1. Submit \`DELETE /api/playlists/{id}\`.
  2. Retrieve playlist collection and attempt to retrieve deleted playlist.
- **Expected result:** Playlist is no longer available to owner; playlist items are removed according to database cascade behavior.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-005 — Add a course to a playlist
- **Feature/module:** Playlists / Playlist items
- **Test scenario:** Add valid YouTube course metadata to owned playlist.
- **Preconditions:** Authenticated user owns playlist; course has video ID and required title fields.
- **Test steps:**
  1. Submit \`POST /api/playlists/{id}/items\` with course details.
  2. Retrieve playlist details.
- **Expected result:** Item is associated with the playlist and appears in returned items.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-006 — Remove a course from a playlist
- **Feature/module:** Playlists / Playlist items
- **Test scenario:** Remove an existing playlist item.
- **Preconditions:** Authenticated user owns playlist containing target item.
- **Test steps:**
  1. Submit \`DELETE /api/playlists/{id}/items/{itemId}\`.
  2. Retrieve playlist.
- **Expected result:** Target item is absent; other playlist items remain unchanged.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAY-007 — Prevent cross-user playlist modification
- **Feature/module:** Playlists / Authorization
- **Test scenario:** Attempt to add/remove/rename another user's playlist.
- **Preconditions:** User A owns playlist; User B has separate valid JWT.
- **Test steps:**
  1. Authenticate as User B.
  2. Submit update, add-item and delete-item requests using User A's playlist ID.
  3. Inspect response and confirm User A's data unchanged.
- **Expected result:** User B cannot modify User A's playlist; ownership enforcement is consistent across operations.
- **Actual result:** Pending execution.
- **Status:** Not Run

## E. Watch history, playback and notes

### TC-WATCH-001 — Open and play a course video
- **Feature/module:** Watch & Learning / Video player
- **Test scenario:** Start a course from a rendered result or playlist.
- **Preconditions:** Browser has network access; test video is embeddable and available.
- **Test steps:**
  1. Open course detail/player from the application.
  2. Start playback.
  3. Observe player load, controls and any provider error state.
- **Expected result:** The configured YouTube embed/navigation opens the selected video; player failures are visible and do not crash the page. Actual playback depends on provider/embed availability.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-WATCH-002 — Record watch history
- **Feature/module:** Watch & Learning / History
- **Test scenario:** Open a video and verify history record.
- **Preconditions:** Authenticated user; valid video metadata.
- **Test steps:**
  1. Open the video using the application flow.
  2. Inspect \`GET /api/history\`.
  3. Verify video ID/title/channel and watched timestamp.
- **Expected result:** History contains the watched video associated with current user and appropriate metadata/timestamp.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-WATCH-003 — Mark a video complete
- **Feature/module:** Watch & Learning / Completion
- **Test scenario:** Mark a history item as completed.
- **Preconditions:** Authenticated user has history entry for target video.
- **Test steps:**
  1. Submit \`PUT /api/history/{videoId}/complete\`.
  2. Retrieve history.
- **Expected result:** Target history entry reports completed state; unrelated entries are unchanged.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-WATCH-004 — Save notes for a video
- **Feature/module:** Watch & Learning / Video notes
- **Test scenario:** Create/update notes for a video.
- **Preconditions:** Authenticated user; valid video ID.
- **Test steps:**
  1. Submit \`POST /api/profile/notes/{videoId}\` with note content.
  2. Retrieve \`GET /api/profile/notes/{videoId}\`.
  3. Update the note and retrieve again.
- **Expected result:** Note is persisted per user/video; updated content is returned after reload.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-WATCH-005 — Delete video notes
- **Feature/module:** Watch & Learning / Video notes
- **Test scenario:** Delete saved notes for a video.
- **Preconditions:** Authenticated user has a note for target video.
- **Test steps:**
  1. Submit \`DELETE /api/profile/notes/{videoId}\`.
  2. Retrieve note and notes collection.
- **Expected result:** Deleted note is no longer returned; other video notes remain.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-WATCH-006 — Keep watch history and notes isolated by user
- **Feature/module:** Watch & Learning / Authorization
- **Test scenario:** User B attempts to view or delete User A's history/notes.
- **Preconditions:** Two accounts; User A has history and notes for same video.
- **Test steps:**
  1. Authenticate as User B and retrieve history/notes.
  2. Attempt deletion for the same video ID.
  3. Re-authenticate as User A and verify original data.
- **Expected result:** User B cannot see or delete User A's private records; User A's data remains intact.
- **Actual result:** Pending execution.
- **Status:** Not Run

## F. Study planner and milestones

### TC-PLAN-001 — Generate a study plan from selected courses
- **Feature/module:** Study Planner / Plan generation
- **Test scenario:** Create a plan using valid course selection, target date and study preferences.
- **Preconditions:** Authenticated user; profile/preferences available; course inputs valid.
- **Test steps:**
  1. Open planner and select courses.
  2. Set learning goal, skill level, daily minutes, preferred days and target date.
  3. Generate/save plan.
  4. Retrieve plan and timeline.
- **Expected result:** Plan is persisted with sessions and milestones; generated sessions respect supported schedule inputs and response schema.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-002 — Respect daily study-minute cap
- **Feature/module:** Study Planner / Scheduling rules
- **Test scenario:** Generate a plan with a configured daily minute limit.
- **Preconditions:** Planner test data includes course durations.
- **Test steps:**
  1. Set daily study minutes to a valid value.
  2. Generate a plan containing long and short courses.
  3. Sum estimated session minutes by scheduled date.
- **Expected result:** Planned daily workload respects the configured cap according to planner rules; long courses may be split into sessions.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-003 — Handle missing course duration
- **Feature/module:** Study Planner / Duration estimation
- **Test scenario:** Create plan with course whose duration is unknown.
- **Preconditions:** Course input has null duration.
- **Test steps:**
  1. Include course with missing duration in plan request.
  2. Retrieve generated sessions.
- **Expected result:** Planner handles unknown duration safely and marks estimated duration where supported; no null-related server failure.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-004 — Complete a study session
- **Feature/module:** Study Planner / Session completion
- **Test scenario:** Mark an upcoming session completed.
- **Preconditions:** Authenticated user owns plan and session.
- **Test steps:**
  1. Submit \`PUT /api/study-plans/{planId}/sessions/{sessionId}/complete\`.
  2. Retrieve plan/timeline.
- **Expected result:** Session status changes to completed and updated state is persisted; related milestone progress reflects implementation rules.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-005 — Skip a study session
- **Feature/module:** Study Planner / Session skip
- **Test scenario:** Skip an upcoming session.
- **Preconditions:** Authenticated user owns plan and session.
- **Test steps:**
  1. Submit \`PUT /api/study-plans/{planId}/sessions/{sessionId}/skip\`.
  2. Retrieve plan.
- **Expected result:** Session transitions to the implementation's skipped status and is not incorrectly reported as completed.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-006 — Reschedule a study session
- **Feature/module:** Study Planner / Reschedule
- **Test scenario:** Move a session to a valid new date.
- **Preconditions:** Authenticated user owns plan/session; target date is valid under planner rules.
- **Test steps:**
  1. Submit \`PUT /api/study-plans/{planId}/sessions/{sessionId}/reschedule\` with target date.
  2. Retrieve timeline.
- **Expected result:** Session scheduled date is updated and persisted; other sessions are not unintentionally changed.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-007 — Rebalance a study plan
- **Feature/module:** Study Planner / Rebalance
- **Test scenario:** Rebalance an existing plan after missed/changed sessions.
- **Preconditions:** Authenticated user owns plan with pending/missed sessions.
- **Test steps:**
  1. Submit \`PUT /api/study-plans/{id}/rebalance\`.
  2. Retrieve timeline and compare session dates/workload.
- **Expected result:** Planner recalculates eligible pending work according to its rules while preserving completed work and plan ownership.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-008 — Track learning milestones
- **Feature/module:** Study Planner / Milestones
- **Test scenario:** Verify milestone state and progress as sessions are completed.
- **Preconditions:** Plan has at least one milestone linked to scheduled sessions.
- **Test steps:**
  1. Retrieve plan and record milestone state.
  2. Complete sessions associated with milestone.
  3. Retrieve plan/timeline again.
- **Expected result:** Milestone progress/completed state reflects persisted session progress according to implementation rules; no unrelated milestone is changed.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-009 — Reject invalid study-plan inputs
- **Feature/module:** Study Planner / Validation
- **Test scenario:** Submit invalid target date, missing course list or out-of-range daily minutes.
- **Preconditions:** Authenticated user.
- **Test steps:**
  1. Submit plan without required course list/date.
  2. Submit daily minutes below 15 and above 480.
  3. Inspect validation response and persistence.
- **Expected result:** Invalid inputs are rejected with HTTP 400; no partial plan is persisted.
- **Actual result:** Pending execution.
- **Status:** Not Run

### TC-PLAN-010 — Prevent cross-user study-plan operations
- **Feature/module:** Study Planner / Authorization
- **Test scenario:** User B accesses User A's plan/session.
- **Preconditions:** User A owns plan with session; User B has valid token.
- **Test steps:**
  1. Authenticate as User B.
  2. Attempt plan retrieval, rebalance, session completion, skip and reschedule using User A IDs.
  3. Verify User A's plan after requests.
- **Expected result:** Cross-user operations are denied or concealed consistently; User A's plan remains unchanged.
- **Actual result:** Pending execution.
- **Status:** Not Run

## Execution summary

| Metric | Current value |
|---|---:|
| Total documented cases | 50 |
| Pass | 0 (not yet executed) |
| Fail | 0 (not yet executed) |
| Not Run | 50 |
| Blocked | 0 recorded |

**Important:** Zero Pass and zero Fail means no execution result has been recorded; it does not mean the application has passed testing. Update this table only from actual test-run evidence.
