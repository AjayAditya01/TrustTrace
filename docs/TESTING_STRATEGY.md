# TrustTrace Testing Strategy

**Document type:** Software Test Strategy  
**Project:** TrustTrace (AI-assisted course discovery and study planning)  
**Branch:** \`docs/testing-quality\`  
**Review baseline:** Repository \`main\` source and documentation inspected for this contribution  
**Status:** Strategy; execution results are not asserted by this document

## 1. Project testing overview

TrustTrace is a full-stack learning application. Its React 19/Vite frontend communicates with a Java 21/Spring Boot REST API. The backend uses Spring Security with stateless JWT authentication, Spring Data JPA/Hibernate, Flyway-managed schema, and H2/PostgreSQL database support. Course discovery uses the YouTube Data API v3; ranking, explanations, study assistance and selected study-planning labels can use the Groq Chat Completions API. Recommendation and ranking paths include heuristic/rule-based fallback behavior.

The repository contains six frontend test files under \`frontend/src/test/\` using Vitest, React Testing Library, user-event and jsdom. It contains thirteen backend test classes under \`backend/src/test/java/com/skillsift/\`, using JUnit 5, Spring Boot test support, Mockito and MockRestServiceServer. These are existing test assets, not a claim that they were executed or that all tests pass during this documentation task.

The API contract is documented in \`docs/API_DOCUMENTATION.md\`; database structure in \`docs/DATABASE_SCHEMA.md\`; security controls and configuration-sensitive observations in \`docs/SECURITY_ANALYSIS.md\`. Those documents and the implementation are the primary references when expected behavior is refined.

## 2. Testing objectives

1. Verify that implemented user journeys behave according to the current API contract and UI.
2. Verify correct authentication, authorization and per-user data isolation.
3. Verify that external-service failures do not cause misleading or fabricated course data.
4. Verify AI response parsing, validation and transparent fallback behavior.
5. Verify persistence and lifecycle operations for playlists, history, notes, study plans, sessions and milestones.
6. Detect regressions in the existing React components, Spring services, controllers and database interactions.
7. Produce repeatable evidence: test inputs, expected/actual outcomes, logs and defect references.
8. Keep documentation and test expectations aligned with implemented behavior rather than aspirational product requirements.

## 3. Testing scope

### 3.1 In scope

- React page/component behavior and API-client interaction.
- Spring MVC endpoints, DTO validation, services and persistence.
- Registration, login, JWT parsing/expiry and protected-resource authorization.
- Public course search, level/language parameters, cache behavior and YouTube integration.
- Groq-backed ranking/explanations/study assistant behavior and deterministic fallback paths.
- Playlist CRUD and playlist-item operations.
- Watch history, completion state and per-video notes.
- Study-plan creation, timeline retrieval, session complete/skip/reschedule, rebalance and milestones.
- Database migration compatibility, constraints and H2/PostgreSQL behavior.
- Error handling, security configuration, browser responsiveness and release regression.

### 3.2 Out of scope

- Rewriting or changing application behavior as part of this documentation-only contribution.
- Testing YouTube or Groq internal infrastructure.
- Verifying provider account quotas, billing, uptime guarantees or dashboard-side settings.
- Formal penetration testing, third-party certification, accessibility conformance certification or load certification.
- Native mobile applications; the product is a browser application.
- Features described as future/non-goals in the PRD unless they have since been implemented in source.

## 4. Test levels and strategy

### 4.1 Unit testing

**Frontend:** Use Vitest for isolated component/page behavior and React Testing Library for user-observable outcomes. Use \`user-event\` for realistic interactions. Mock API modules and browser-dependent integrations at the boundary. Assert rendered states, accessible controls, navigation and request arguments rather than private implementation details.

**Backend:** Use JUnit 5 and Mockito for service rules, ownership checks, DTO-related behavior and fallback logic. Keep tests deterministic by controlling repository/client responses. Test both success and failure branches, including null/empty data, invalid values and boundary conditions.

**Entry/exit:** A unit test is complete when it has deterministic setup, a meaningful assertion and cleans up shared state. Unit suites should pass before integration or release checks are accepted.

### 4.2 Integration testing

- Use Spring Boot test support for controller/filter/service wiring and endpoint contracts.
- Use MockRestServiceServer for YouTube and Groq HTTP contract tests, including request URL, response parsing and provider error responses.
- Use an isolated H2 test database where configured; separately validate Flyway migration and repository behavior against the supported PostgreSQL version before production releases.
- Verify transaction boundaries, generated IDs, constraints, cascading playlist items and uniqueness of per-user video notes.
- Frontend integration tests should render complete pages with providers and mocked API modules, validating the UI-to-client boundary.

### 4.3 System / end-to-end testing

Run the built frontend against a running backend and a disposable database. Use a dedicated test account and controlled external API credentials or test doubles. Verify complete journeys across browser, API, security filter, service and persistence layers. Do not use production data or real user accounts.

The repository's current frontend test setup is Vitest/jsdom; this strategy does not claim a browser automation framework is installed. Cross-browser and real embedded-player checks therefore require documented manual execution unless a browser E2E tool is separately added through an approved engineering change.

### 4.4 Regression testing

Run the complete frontend and backend test suites after changes to shared API clients, authentication context, route guards, DTOs, security configuration, service logic, entities, repositories, migrations, provider clients or planner calculations. Re-run targeted suites during development, then the complete suite before merge. Add a regression test for every confirmed defect where practical.

### 4.5 API testing

Use the API contract in \`docs/API_DOCUMENTATION.md\` as the endpoint inventory. Verify HTTP method, path, authentication requirement, request validation, status code, response schema, ownership behavior and error body. Test missing/invalid bearer token, malformed JSON, invalid IDs, empty values, boundary lengths and repeated operations.

Important endpoint groups include:
- Public: \`POST /api/auth/register\`, \`POST /api/auth/login\`, \`GET /api/search\`, \`GET /api/health\`, \`GET /\`.
- AI: \`POST /api/ai/study\`, \`POST /api/ai/explain\`.
- Recommendations: \`GET /api/recommendations\`, \`POST /api/recommendations/refresh\`.
- Playlists: \`/api/playlists\` and \`/api/playlists/{id}/items\`.
- History: \`/api/history\` and \`/api/history/{videoId}/complete\`.
- Profile/preferences/notes: \`/api/profile\`, \`/api/profile/preferences\`, \`/api/profile/notes\`.
- Study planner: \`/api/study-plans\`, timeline, rebalance and session complete/reschedule/skip routes.

### 4.6 Authentication and authorization testing

- Register with valid and invalid fields; verify email normalization and duplicate handling.
- Verify BCrypt password storage behavior through service-level tests; never assert or log plaintext passwords.
- Verify login success and generic failure response for unknown email/wrong password.
- Verify JWT signature and expiry rejection, malformed token handling, deleted-user behavior and authenticated principal population.
- Verify protected routes reject anonymous requests and users cannot read or mutate another user's resources.
- Verify stateless behavior. The documented API does not expose a server-side logout/revocation endpoint: logout should be tested as client token/session removal, and an already-issued JWT remains valid until expiry unless implementation changes.
- Exercise the documented per-process authentication rate limit and check expected 429 response without assuming a distributed limiter.

### 4.7 AI integration testing

Test Groq client behavior with HTTP stubs rather than depending on live model output. Cover valid provider envelope/content, malformed JSON, missing choices/content, rate limit, server error, timeout/transport error and missing API key. Assert structured DTO fields, safe error handling and transparent indication of whether a result was AI-generated. Ranking should be tested for both AI-generated and heuristic fallback paths. Study-assistant requests should validate required question and maximum length; missing credentials are expected to fail with the service-unavailable behavior documented by the implementation, not silently invent an answer.

Do not assert exact natural-language wording from a live model. Assert schema, non-empty required content, safe failure behavior and deterministic properties.

### 4.8 YouTube integration testing

Use HTTP stubs to verify request construction, response decoding, video metadata enrichment and filtering (including Shorts filtering implemented by the client). Cover empty provider results, malformed response, missing API key, quota/rate-limit response, upstream 5xx and network failure. Verify that search cache hits avoid unnecessary provider calls where applicable. Never use invented video IDs or AI-generated URLs as proof of real YouTube content.

### 4.9 Database testing

- Apply Flyway migration V1 to a clean database and verify schema validation.
- Validate entity mappings, unique email/cache keys, unique user/video notes, playlist-item foreign key and cascade behavior.
- Verify all user-owned records are filtered by authenticated user identity, including playlists, history, notes, plans, sessions and milestones.
- Test nullability, duplicate writes, transaction rollback and empty datasets.
- Exercise H2 for fast automated tests and PostgreSQL for compatibility/release confidence. Do not assume H2 proves PostgreSQL-specific behavior.
- Use disposable test schemas and reset fixtures between test cases.

### 4.10 Manual testing

Manual checks complement automated tests for:
- Real browser rendering, keyboard navigation, focus visibility and responsive layouts.
- Login/register flows, refresh behavior and browser storage cleanup on logout.
- YouTube embedded playback and external navigation behavior.
- Loading, empty, error and retry states with realistic network conditions.
- Course cards, filters, playlists, history, notes and planner timeline usability.
- Cross-browser behavior and mobile viewport layouts.
- Provider credentials/quota behavior in a controlled non-production environment.

Record browser/version, viewport, account role, build/commit, test data, exact steps, screenshots or logs and observed result.

## 5. Frontend testing strategy

**Stack confirmed in \`frontend/package.json\`:** React 19, Vite 8, React Router 7, Axios, Tailwind CSS v4, lucide-react; Vitest 5, React Testing Library 16, user-event 14, jest-dom 8 and jsdom 31. Oxlint is the configured linter.

Existing frontend test files:
- \`AuthFlow.test.jsx\`
- \`Discover.test.jsx\`
- \`PlaylistsAndLearning.test.jsx\`
- \`Profile.test.jsx\`
- \`StudyPlanner.test.jsx\`
- \`WatchAndAi.test.jsx\`

Priorities:
1. Authentication context, token persistence, route access and API error display.
2. Discover page query/filter states, loading/empty/error handling and result rendering.
3. Playlist create/rename/delete and item add/remove behavior.
4. Watch player, history, completion and notes interaction.
5. AI assistant prompt validation and response/error states.
6. Planner generation, timeline, session actions and milestone rendering.
7. Profile/preferences update and state refresh.

Prefer role/label/text queries; avoid brittle selectors. Mock network modules at the API layer. Clear mocks, localStorage and timers between tests. Include accessibility assertions for labels and keyboard-operable controls.

## 6. Backend testing strategy

**Stack confirmed in \`backend/pom.xml\`:** Java 21, Spring Boot 4.1.0 parent, Spring MVC, Spring Security, Spring Data JPA, Jakarta validation, Flyway, PostgreSQL and H2 runtime drivers, JJWT 0.12.6, Jackson, and Spring Boot test support. Maven is the backend build tool.

Existing backend test classes:
- \`ApiIntegrationTest\`, \`BackendApplicationTests\`
- \`client/GroqClientTest\`, \`client/YouTubeClientTest\`
- \`config/ProductionConfigValidatorTest\`
- \`service/AuthServiceTest\`, \`HistoryServiceTest\`, \`PlaylistServiceTest\`, \`ProfileServiceTest\`
- \`service/RecommendationEvaluationTest\`, \`RecommendationServiceTest\`, \`SearchServiceTest\`, \`StudyPlannerServiceTest\`

Priorities:
- Controller/security contract and DTO validation.
- Service-level business rules and resource ownership.
- Provider client response parsing and failure mapping.
- Repository/entity persistence and migration compatibility.
- Planner date/session calculations and recommendation fallback determinism.
- Configuration validation, especially production-required secrets and CORS origins.

Use Mockito for isolated service tests and MockRestServiceServer for outbound HTTP. Use Spring application-context tests only where wiring/configuration is under test; avoid unnecessary live external calls.

## 7. Performance considerations

Performance targets must be measured rather than assumed. The PRD states an approximate goal of cached search results within three seconds; treat it as a product target requiring measurement, not an already-proven SLA.

Measure:
- Search latency for cold and cached queries, including provider round trips.
- Groq request latency and timeout behavior.
- API response time under representative concurrent authenticated users.
- Database query count/latency for history, playlist and planner timelines.
- Frontend initial load, route transitions, list rendering and player startup.
- Memory/thread behavior during repeated provider failures.

Use representative but synthetic datasets. Establish baselines, p50/p95 latency, error rate and throughput before setting release thresholds. Avoid load testing live third-party APIs at volumes that could consume quota or incur cost.

## 8. Security testing approach

- Validate authentication and authorization at controller and service boundaries.
- Attempt horizontal access to another user's playlist, history, notes and study plan using valid credentials for a different account.
- Verify expired, malformed, tampered and missing JWTs are rejected.
- Verify passwords are BCrypt-encoded and never returned in API responses/logs.
- Test validation against oversized strings, malformed JSON, invalid IDs and unexpected enum/date values.
- Verify CORS allows only configured origins in production and development-only patterns are disabled in production configuration.
- Verify secrets remain server-side and are not exposed through Vite-prefixed frontend variables, responses or logs.
- Verify H2 console is disabled in production and production profile requires DB/JWT/frontend configuration.
- Check generic 500 responses do not disclose stack traces or secrets.
- Verify rate limiting behavior and safe handling of provider errors.
- Review dependency vulnerabilities and container runtime settings during release review.

This is a test approach, not a claim that a penetration test or security certification has been completed.

## 9. Test environment and prerequisites

| Component | Requirement |
|---|---|
| Source | Clean checkout of the branch/commit under test |
| Frontend runtime | Node.js version compatible with Vite 8; use repository lockfile and package manager |
| Frontend dependencies | Install from lockfile; do not update dependencies during test execution |
| Backend runtime | JDK 21 |
| Backend build | Maven wrapper if present, otherwise compatible Maven installation |
| Database | H2 for automated tests; PostgreSQL instance/schema for compatibility testing |
| Configuration | Test profile/properties with non-production secrets |
| External services | Stubbed HTTP responses for automated tests; controlled YouTube/Groq credentials only for manual integration checks |
| Browser | Current Chrome/Chromium plus at least one Firefox or Edge and a mobile viewport for manual compatibility |
| Test data | Synthetic users, videos, playlists, history, notes and plans |

Never commit real API keys, JWT secrets, passwords or production database credentials. Keep test and production data isolated.

## 10. Test execution commands

Run from the corresponding project directory:

\`\`\`bash
# Frontend
cd frontend
npm ci
npm test
npm run lint
npm run build

# Backend (from repository root)
cd backend
./mvnw test
# If the wrapper is unavailable:
mvn test
\`\`\`

On Windows, use \`mvnw.cmd test\` if the Maven wrapper is present. Use the repository's checked-in lockfile; do not use \`npm install\` as a substitute for reproducible CI installation unless dependency changes are intended.

For focused Vitest runs, pass the target test filename to the configured test script. For Maven, use \`-Dtest=ClassName test\` to run a focused class.

## 11. Test data and environment control

- Create unique synthetic email addresses for registration tests.
- Never rely on test execution order or shared mutable state.
- Reset mocks, browser storage and database fixtures between tests.
- Use deterministic timestamps, fixed dates and controlled timezone assumptions for planner tests.
- Stub Groq/YouTube success and failure payloads; do not depend on live model output.
- Ensure test data is owned by the intended user and verify isolation with a second user.
- Record environment variables by name only; never record their values.

## 12. Entry, exit and reporting criteria

**Entry criteria**
- Requirements/API contract and target commit identified.
- Test environment available and isolated.
- Required dependencies installed.
- Test data and stubs prepared.
- No known environment blocker preventing execution.

**Exit criteria**
- All planned critical tests executed or explicitly marked blocked/not run.
- No unresolved release-blocking (Critical/High) defects.
- Failed tests have defect references or documented test/environment causes.
- Regression suites complete and results recorded.
- No application-code changes are hidden within a documentation-only contribution.
- Test evidence and environment details are retained for review.

Report totals for Pass, Fail, Not Run and Blocked separately. A test case is Pass only when it was executed and observed behavior matched the expected result.

## 13. Tools and technologies

| Purpose | Tool / technology |
|---|---|
| Frontend unit/component tests | Vitest, React Testing Library, user-event, jest-dom, jsdom |
| Frontend static analysis/build | Oxlint, Vite |
| Backend unit/integration tests | JUnit 5, Spring Boot Test, Mockito |
| Outbound HTTP stubs | Spring MockRestServiceServer |
| Backend build | Maven, Java 21 |
| Persistence | Spring Data JPA, Hibernate, H2, PostgreSQL |
| Schema migration | Flyway |
| API verification | HTTP client/API client (e.g. Postman or curl); use documented endpoint contract |
| Browser compatibility | Chrome/Chromium, Firefox, Edge; manual viewport testing |
| Performance | Repeatable HTTP/load measurement tooling selected by team; establish baseline before thresholds |
| Defect tracking | GitHub Issues / Pull Request review with evidence |

## 14. Known limitations and test gaps to track

- Current frontend tests run in jsdom and mock API modules; they do not prove real-browser rendering, live backend integration or real YouTube playback.
- External provider behavior is covered with stubs; live quota, credentials and availability require a controlled manual check.
- Stateless JWT authentication has no documented server-side logout/revocation endpoint. Client logout must not be described as token revocation.
- H2 automated tests alone do not establish PostgreSQL compatibility.
- No performance or security certification is claimed by the existence of unit tests.
- This document does not claim that any test was executed during its creation.

## 15. Change control

When an endpoint, DTO, database migration, provider integration, authentication rule or user journey changes:
1. Update the API/data/security documentation if its contract changes.
2. Add or update unit and integration tests.
3. Update the relevant cases in \`TEST_CASES.md\`.
4. Re-run impacted suites and the full regression set.
5. Record confirmed defects and evidence in \`BUG_REPORT.md\`.
6. Reassess release readiness in \`QUALITY_ASSURANCE.md\`.
