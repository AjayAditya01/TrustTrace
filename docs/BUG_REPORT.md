# TrustTrace Bug Report and Defect Management

**Purpose:** Standardize defect discovery, evidence capture, triage and resolution for TrustTrace.  
**Current confirmed defects:** None recorded by this documentation contribution. No issue is labelled reproducible without an executed reproduction.

## 1. Bug identification format

Use the identifier:

\`TT-[AREA]-[NNN]\`

Suggested area codes:

| Code | Area |
|---|---|
| AUTH | Registration, login, JWT and authorization |
| DISC | Search, filters and recommendations |
| AI | Groq integration and study assistant |
| PLAY | Playlists |
| WATCH | Player, history and video notes |
| PLAN | Study plans, sessions and milestones |
| API | REST contract and error handling |
| DB | Persistence, migrations and data integrity |
| UI | Layout, accessibility and browser behavior |
| PERF | Performance and scalability |
| SEC | Security and privacy |

Example identifier: \`TT-AUTH-001\`. Assign the next available number within the area. Do not reuse an identifier.

## 2. Severity classification

Severity describes technical/user impact, independent of delivery urgency.

| Severity | Definition | TrustTrace example |
|---|---|---|
| S1 — Critical | Security compromise, widespread data loss/corruption, or application-wide outage with no safe workaround | Cross-account disclosure of private learning data; production database corruption |
| S2 — High | Core user journey unusable, serious data integrity failure, or major security weakness | Login impossible for all users; playlist/plan operations corrupt records |
| S3 — Medium | Feature materially impaired but workaround exists or impact is limited | Search filters fail for a subset of inputs; planner reschedule fails for valid dates |
| S4 — Low | Cosmetic, minor usability or low-impact inconsistency | Minor alignment issue; non-blocking copy or icon defect |

Severity must be justified with scope, affected users, data/security impact and reproducibility.

## 3. Priority classification

Priority defines order of work and release urgency.

| Priority | Meaning | Typical action |
|---|---|---|
| P0 — Immediate | Stop-ship / urgent incident | Triage immediately; block release |
| P1 — High | Fix before next release or before affected feature is enabled | Assign owner and target release |
| P2 — Normal | Schedule in planned sprint | Fix when capacity permits |
| P3 — Low | Backlog improvement | Revisit during maintenance |

Severity and priority are related but not interchangeable. For example, a low-severity visual issue on a key submission screen may be prioritized for a demo; a high-severity security issue is normally P0/P1.

## 4. Required bug report fields

Every confirmed defect should include:

- **Bug ID:** \`TT-[AREA]-[NNN]\`
- **Title:** Short, specific statement of observed failure.
- **Feature/module:** Affected TrustTrace area.
- **Environment:** Build/commit SHA, branch, OS, browser/version, viewport, Java/Node version where relevant, backend profile and database type/version.
- **Preconditions:** Account role/data state, configuration and setup.
- **Steps to reproduce:** Numbered, deterministic actions with exact endpoint/payload where applicable.
- **Expected behaviour:** Requirement or API contract that should be met.
- **Actual behaviour:** Exact observed result, status code, UI state or exception.
- **Reproducibility:** Always / Intermittent / Once / Unable to reproduce, with attempt count.
- **Severity / Priority:** From the classifications above.
- **Evidence:** Screenshot, sanitized request/response, server/client logs, test output, correlation/request ID and relevant test data.
- **Impact:** Affected users, data and workflows.
- **Workaround:** Safe temporary path, if any.
- **Owner:** Assigned developer/tester.
- **Resolution status:** New / Triaged / In Progress / Fixed / Ready for Retest / Verified / Reopened / Deferred / Won't Fix.
- **Fix reference:** Commit, PR or issue link.
- **Retest result:** Tester, date, build and evidence.

Do not include passwords, JWTs, API keys, personal data or production secrets in a bug report. Redact authorization headers and user-identifying data.

## 5. Steps to reproduce standard

1. Start from a clean, documented test environment.
2. Identify the exact commit/build and active application profile.
3. Create or reset the minimum required synthetic test data.
4. Record the account role and ownership context without exposing credentials.
5. Follow numbered steps exactly; include HTTP method, endpoint and sanitized payload when relevant.
6. Record the first failing observation and relevant logs.
7. Repeat at least once to establish reproducibility, unless the defect is destructive or security-sensitive.
8. Compare behavior against the API contract, acceptance criteria or existing implementation.
9. Attach evidence and state whether the issue is confirmed, suspected or not reproducible.

## 6. Evidence requirements

Acceptable evidence includes:
- Screenshot or short screen recording showing the relevant UI state.
- Sanitized HTTP request and response, including status code and relevant headers.
- Frontend console output and backend exception/log excerpt with secrets removed.
- Automated test name, command and complete failing assertion.
- Database row/constraint evidence from a disposable test database.
- Environment/version details and commit SHA.

Evidence should demonstrate the reported behavior and be reproducible by another team member. Avoid screenshots that expose tokens, email addresses of real users, personal notes or provider credentials.

## 7. Defect lifecycle

\`\`\`text
New -> Triaged -> In Progress -> Fixed -> Ready for Retest -> Verified
  |        |           |                         |
  |        +-> Deferred / Won't Fix              +-> Reopened (if still failing)
  +-> Need Information
\`\`\`

- **New:** Report submitted; not yet validated.
- **Triaged:** Reproduction and impact reviewed; severity/priority assigned.
- **In Progress:** Developer investigating or implementing a fix.
- **Fixed:** Change is committed; not yet accepted by QA.
- **Ready for Retest:** Fix is available in a testable build.
- **Verified:** QA reproduced the original steps and confirmed the fix without regression.
- **Reopened:** Original defect persists or recurs.
- **Deferred / Won't Fix:** Explicit decision with rationale and approver.

A developer's statement that a defect is fixed is not equivalent to QA verification.

## 8. Potential issue areas to monitor (not confirmed bugs)

The following are test risks inferred from integration boundaries and documented architecture. They are **not defect reports** and must not be entered as confirmed bugs without reproduction:

1. **External API availability/quota:** YouTube or Groq may return quota, rate-limit, timeout or 5xx responses. Verify controlled error mapping and UI recovery.
2. **JWT expiry and logout semantics:** The API is stateless and no server-side logout/revocation route is documented. Verify client state clearing and token-expiry handling; do not describe this architectural choice alone as a defect.
3. **H2/PostgreSQL differences:** H2-based tests may not expose PostgreSQL-specific migration, type or query issues. Verify against PostgreSQL before release.
4. **Ownership checks:** Database schema documentation notes that several \`user_id\` columns are application ownership fields rather than SQL foreign keys. Exercise authorization at service/API level.
5. **AI response variability:** Live model output is nondeterministic. Validate response schema and fallback behavior instead of exact prose.
6. **Embedded video availability:** Playback can depend on YouTube availability, embed permissions, browser policies and network. Capture the exact failure source before assigning a product defect.

No reproducible defect is asserted by this list.

## 9. Bug report template

Copy the template below for each new defect.

### [TT-AREA-NNN] Short descriptive title

| Field | Value |
|---|---|
| Status | New |
| Severity | TBD |
| Priority | TBD |
| Feature/module | TBD |
| Environment / build SHA | TBD |
| Browser / OS / runtime | TBD |
| Database / backend profile | TBD |
| Reproducibility | TBD |
| Reporter / owner | TBD |
| First observed | YYYY-MM-DD |

**Preconditions**
- [Required account/data/configuration]

**Steps to reproduce**
1. [Action]
2. [Action]
3. [Action]

**Expected behaviour**

[Describe the expected result and its source.]

**Actual behaviour**

[Describe the observed result precisely. Do not leave this as an assumption.]

**Evidence**
- Screenshot / recording:
- Sanitized request/response:
- Logs / test output:
- Related test case:
- Related issue/PR:

**Impact and workaround**

[Who/what is affected; safe workaround if one exists.]

**Resolution**
- Fix commit / PR:
- Retest build:
- Retest result:
- Verified by / date:

## 10. Example template (illustrative only)

> **Example only — not an observed TrustTrace defect. Do not create an issue from this sample.**

### [TT-DISC-EXAMPLE] Search failure is not displayed to the user

| Field | Value |
|---|---|
| Status | Example / Not submitted |
| Severity | TBD after reproduction |
| Priority | TBD after triage |
| Feature/module | Course Discovery |
| Environment | Placeholder |
| Reproducibility | Not tested |

**Preconditions:** Test backend configured with a YouTube provider stub.

**Steps to reproduce**
1. Configure stub to return a provider error.
2. Submit a search from the Discover page.
3. Observe loading and error states.

**Expected behaviour:** A controlled, understandable error state is displayed and the user can retry where supported.

**Actual behaviour:** [Record only what was observed during execution.]

**Evidence:** [Attach sanitized screenshot, request/response and logs.]

**Resolution status:** Not submitted; illustrative template only.

## 11. Triage and reporting rules

- Prioritize security, data ownership, data loss and authentication defects first.
- Link each defect to a test case or requirement where possible.
- Add a regression test for confirmed defects where practical.
- Do not close a bug until QA verifies the fix on a recorded build.
- Keep expected and actual behavior distinct.
- Do not inflate defect counts with unverified risks, expected provider outages or illustrative examples.
