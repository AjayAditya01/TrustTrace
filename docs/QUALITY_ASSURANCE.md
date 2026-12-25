# TrustTrace Quality Assurance Plan

**Purpose:** Define measurable quality objectives, practical checks and release gates for TrustTrace.  
**Quality status:** This document defines the QA process; it does not certify the current application or claim that release checks have passed.

## 1. Software quality objectives

TrustTrace quality is assessed across functional correctness, reliability, usability, performance, security, maintainability and compatibility.

| Quality attribute | Objective | Verification evidence |
|---|---|---|
| Functional correctness | User journeys and API behavior match implemented requirements/contracts | Test cases, API assertions, screenshots |
| Reliability | Provider and application failures are controlled and recoverable | Failure-injection tests, logs, retry/error-state checks |
| Usability | Core journeys are understandable and operable on supported viewports | Manual usability checklist, keyboard checks |
| Performance | Search and application interactions meet agreed response budgets | Repeatable latency measurements and baseline |
| Security | Authentication, authorization, secrets and user data are protected | Security tests, configuration review |
| Maintainability | Code and tests remain understandable and regressions are detectable | Lint/build/test results, review quality |
| Compatibility | UI and core flows work across supported browsers/devices | Browser/viewport execution matrix |
| Data integrity | User-owned data persists consistently and remains isolated | Repository/API/database tests |

## 2. Functional quality

Verify that implemented modules operate end-to-end:
- Registration and login return the expected authentication response.
- Public and protected routes enforce the documented access rules.
- Course search returns provider-backed course results and applies supported level/language filters.
- AI ranking/explanations and heuristic fallback are clearly distinguished.
- Playlists support create, retrieve, rename, delete, add and remove operations.
- Watch history records videos and supports completion state.
- Video notes can be created, read, updated and deleted for the authenticated user.
- Study plans can be created and retrieved; sessions support completion, skip, reschedule and plan rebalance.
- Milestones are persisted and display progress according to planner implementation.

Do not use PRD future ideas as acceptance criteria unless they are implemented and documented in source.

## 3. Reliability

- Test graceful handling of YouTube and Groq timeouts, quota/rate limits, malformed payloads and 5xx responses.
- Verify a failed external service does not crash unrelated application features.
- Verify cache hits and cache misses return consistent response structures.
- Verify database failures are surfaced safely and do not report false success.
- Verify repeat requests do not create unintended duplicate records.
- Verify application startup fails clearly when required production configuration is missing.
- Capture error logs without secrets or sensitive user content.

## 4. Usability

- Primary actions have clear labels and visible feedback.
- Forms communicate required fields and validation errors.
- Loading, empty, success and error states are distinguishable.
- Destructive actions (delete playlist/plan/history) provide appropriate confirmation or clear recovery behavior where implemented.
- Keyboard users can reach and operate controls; focus is visible.
- Text, controls and error messages remain readable at supported viewport sizes.
- Course cards and planner sessions expose enough context to identify the content/action.
- AI-generated and heuristic/fallback recommendations are not misleadingly presented as the same source.

## 5. Performance

The PRD contains an approximate cached-search target of three seconds. Treat it as a target to validate under defined conditions, not a measured current result.

Recommended measurements:
- Frontend build size and initial load.
- Route navigation and render responsiveness.
- Cold vs cached search latency.
- Provider-call latency and timeout distribution.
- API p50/p95 latency under representative concurrency.
- Database query performance for playlists, history and study-plan timelines.
- Error rate and resource use during repeated provider failures.

Record test dataset size, concurrency, environment, warm/cold cache state and number of repetitions. Define numeric release budgets only after collecting a baseline. Avoid stressing live third-party APIs or incurring quota/cost without authorization.

## 6. Security

Verify:
- BCrypt password hashing; no plaintext password storage or response exposure.
- JWT signature, expiry and malformed-token rejection.
- Stateless authentication and correct security-context population.
- Protected endpoints reject anonymous access.
- User A cannot read/update/delete User B's playlists, history, notes, plans or sessions.
- Registration/login validation and generic credential failure responses.
- Documented login rate limit behavior.
- CORS production configuration uses explicitly configured frontend origin(s); development patterns are not enabled in production.
- Production profile requires database credentials, JWT secret and frontend origin; no secret is exposed to frontend bundles.
- H2 console is disabled in production.
- Unexpected errors return safe messages without stack traces or secrets.
- Request validation limits are enforced, including AI question length and planner bounds.
- Provider credentials are supplied only to backend configuration.
- Dependency and container configuration reviews are included in release review.

The existing security analysis is a source review; it is not proof of a live penetration test. Reassess configuration-sensitive findings for every deployment environment.

## 7. Maintainability

- Keep tests close to the relevant frontend/backend module.
- Prefer meaningful test names and deterministic fixtures.
- Mock external HTTP providers in automated tests.
- Avoid brittle assertions on AI-generated prose or implementation-specific DOM details.
- Run Oxlint, frontend build and Maven tests before merge.
- Update API, schema, security and testing documentation when contracts change.
- Add regression tests for confirmed defects.
- Review dependency updates and migration changes separately from unrelated features.
- Keep secrets, local databases, generated artifacts and personal data out of Git.

## 8. Browser compatibility

The product is a web application. Use a compatibility matrix rather than assuming a single browser is sufficient.

| Browser | Desktop | Mobile / responsive viewport |
|---|---|---|
| Chrome / Chromium (current stable) | Required | Required |
| Firefox (current stable) | Required | Where supported |
| Microsoft Edge (current stable) | Required | Where supported |
| Safari (current stable, if available in target user base) | Recommended | Recommended on iOS |

For each browser, verify registration/login, route navigation, search/filtering, playlist actions, player embedding, notes and planner interactions. Record browser version and any provider/embed-specific limitations.

## 9. Responsive design testing

At minimum, manually inspect representative widths:
- Small mobile: 320–375 CSS px.
- Typical mobile: 390–430 CSS px.
- Tablet: 768–1024 CSS px.
- Laptop/desktop: 1280–1440 CSS px.
- Wide desktop: 1600 CSS px and above.

Check:
- No unintended horizontal overflow.
- Navigation and menus remain usable.
- Search controls and filters fit without overlap.
- Course cards reflow and retain readable text.
- Player retains usable aspect ratio and controls.
- Dialogs/forms fit the viewport and can scroll.
- Playlist and history layouts remain navigable.
- Planner timeline/session actions remain reachable.
- Touch targets are practical and controls are not hidden behind overlays.

These are manual viewport checks unless browser automation is added to the project.

## 10. API reliability and error handling

- Confirm each endpoint's method, path, access rule, request DTO, response schema and status code against \`docs/API_DOCUMENTATION.md\`.
- Test validation errors, malformed JSON, unknown IDs and ownership failures.
- Confirm 401 and 403 responses are distinct and do not leak private details.
- Confirm 400 responses identify invalid input without exposing internals.
- Confirm upstream provider failures are converted to controlled API responses.
- Confirm unhandled server errors do not disclose stack traces.
- Verify the health endpoint is reachable without authentication.
- Check cache behavior and avoid stale/incorrect cache reuse across different query/filter combinations.
- Verify repeated update/delete operations produce safe, consistent outcomes.

## 11. Database and data integrity

- Apply Flyway V1 migration to a clean test database.
- Verify Hibernate schema validation succeeds against the migrated schema.
- Test unique email, search cache key and per-user/video notes constraints.
- Verify playlist-item foreign key and cascade delete behavior.
- Test user ownership checks for tables whose \`user_id\` is enforced by application logic rather than a database foreign key.
- Verify history, notes and planner records remain isolated by user.
- Run compatibility checks against PostgreSQL; H2 is not a substitute for PostgreSQL release validation.
- Verify transaction rollback for failed multi-step operations.

## 12. AI and external integration quality

**YouTube**
- Verify request construction, metadata decoding, duration/statistics mapping and filtering.
- Verify missing key, quota/rate limit, malformed response, timeout and provider 5xx behavior.
- Verify cache behavior and that displayed links correspond to provider video IDs.

**Groq**
- Verify valid Chat Completions envelope and structured content parsing.
- Verify missing key, rate limit, malformed/empty response and upstream failure.
- Verify fallback ranking is deterministic for fixed test inputs and reports that it is heuristic/not AI-generated.
- Avoid exact-string assertions against live LLM outputs.
- Verify the study assistant does not return fabricated success when the service is unavailable.

## 13. Existing automated quality assets

Repository inspection identified the following suites:

**Frontend (6 files):**
- \`AuthFlow.test.jsx\`
- \`Discover.test.jsx\`
- \`PlaylistsAndLearning.test.jsx\`
- \`Profile.test.jsx\`
- \`StudyPlanner.test.jsx\`
- \`WatchAndAi.test.jsx\`

Tooling: Vitest, React Testing Library, user-event, jest-dom and jsdom. The frontend package scripts include \`test\`, \`lint\` (Oxlint) and \`build\`.

**Backend (13 classes):**
- \`ApiIntegrationTest\`, \`BackendApplicationTests\`
- \`GroqClientTest\`, \`YouTubeClientTest\`
- \`ProductionConfigValidatorTest\`
- \`AuthServiceTest\`, \`HistoryServiceTest\`, \`PlaylistServiceTest\`, \`ProfileServiceTest\`
- \`RecommendationEvaluationTest\`, \`RecommendationServiceTest\`, \`SearchServiceTest\`, \`StudyPlannerServiceTest\`

Tooling: Java 21, Maven, JUnit 5, Spring Boot Test, Mockito and MockRestServiceServer.

The presence of these files is not a test result. Run the commands in \`TESTING_STRATEGY.md\` and attach actual output before marking release checks complete.

## 14. Regression checklist

Run the relevant checks whenever shared components, services, DTOs, routes, security rules, persistence or provider clients change.

### Authentication
- [ ] Register valid account.
- [ ] Reject duplicate/invalid registration.
- [ ] Login valid and invalid credentials.
- [ ] Reject missing, malformed, tampered and expired JWT.
- [ ] Verify logout clears client state.
- [ ] Verify protected routes and cross-user authorization.
- [ ] Verify login rate limit.

### Discovery and AI
- [ ] Search valid topic and empty query.
- [ ] Apply level and language filters.
- [ ] Verify provider-backed IDs and metadata.
- [ ] Verify cache hit/miss behavior.
- [ ] Verify YouTube quota/missing-key/upstream error.
- [ ] Verify Groq valid, malformed, missing-key and rate-limit paths.
- [ ] Verify heuristic fallback indicator and ranking.

### Learning features
- [ ] Create/rename/delete playlist.
- [ ] Add/remove playlist items.
- [ ] Open video/player and record history.
- [ ] Mark video complete.
- [ ] Create/read/update/delete video notes.
- [ ] Verify user ownership and data isolation.

### Study planner
- [ ] Create plan with valid course inputs/preferences.
- [ ] Validate daily minute limits and unknown duration.
- [ ] Complete, skip and reschedule sessions.
- [ ] Rebalance plan.
- [ ] Verify milestone progress.
- [ ] Verify invalid inputs and cross-user access.

### Platform
- [ ] Run frontend tests.
- [ ] Run backend tests.
- [ ] Run Oxlint.
- [ ] Build frontend.
- [ ] Apply Flyway migration and validate schema.
- [ ] Check PostgreSQL compatibility.
- [ ] Smoke test browser and responsive viewports.
- [ ] Review logs for secrets or sensitive data.

## 15. Release readiness checklist

A release is ready only when the relevant items are verified and evidence is attached.

### Source and build
- [ ] Correct release commit and branch identified.
- [ ] No unreviewed changes or accidental secrets in diff.
- [ ] Frontend dependencies install reproducibly from lockfile.
- [ ] \`npm test\` passes.
- [ ] \`npm run lint\` passes or accepted warnings are documented.
- [ ] \`npm run build\` succeeds.
- [ ] Backend \`mvn test\` succeeds.
- [ ] No unexpected generated files or local configuration committed.

### Functional and regression
- [ ] Critical authentication and discovery journeys pass.
- [ ] Playlist, history, notes and planner flows pass.
- [ ] API contract and validation checks pass.
- [ ] Provider failure/fallback paths pass.
- [ ] No unresolved S1/S2 defects.
- [ ] All failed/not-run tests have explicit disposition.

### Security and configuration
- [ ] Production profile is active and required environment variables are configured.
- [ ] JWT secret is strong, private and not the development fallback.
- [ ] Database credentials and provider keys are stored securely.
- [ ] CORS origins are correct for production; dev patterns disabled.
- [ ] H2 console disabled in production.
- [ ] Protected routes and user ownership verified.
- [ ] No secrets or sensitive data in logs, responses or frontend bundle.

### Data and operations
- [ ] Flyway migration validated on target database engine.
- [ ] Backup/rollback approach reviewed for production schema changes.
- [ ] Health endpoint checked.
- [ ] External API quota/credential readiness reviewed.
- [ ] Error monitoring/logging and operational owner identified.
- [ ] Deployment smoke test completed.

### Documentation and approval
- [ ] API/schema/security documentation matches release implementation.
- [ ] Test execution summary and evidence attached.
- [ ] Known issues and workarounds documented.
- [ ] QA and project owner sign-off recorded.

## 16. QA execution record

Complete this table for each candidate release.

| Field | Value |
|---|---|
| Release/version | Pending |
| Git commit SHA | Pending |
| Test environment | Pending |
| Frontend test result | Not Run |
| Backend test result | Not Run |
| Lint/build result | Not Run |
| Database migration result | Not Run |
| Browser/responsive result | Not Run |
| Open S1/S2 defects | Not assessed |
| QA owner / date | Pending |
| Release decision | Not assessed |

**Release decision rule:** Do not mark a release as QA-approved based solely on this checklist being present. Approval requires completed execution, recorded evidence, defect triage and sign-off.
