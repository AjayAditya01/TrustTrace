# TrustTrace Security Analysis

## Scope and method

Static review of backend security configuration, JWT filter/utility, authentication service/controller, DTO validation, exception handler, database migration, properties, Render blueprint, Dockerfile and Vercel rewrite. This is a source review, not a live penetration test. Provider-dashboard settings cannot be proven from source.

## Architecture

```mermaid
flowchart TD
 Browser -->|HTTPS + Bearer JWT| API[Spring Boot API]
 API --> Filter[JwtAuthFilter]
 Filter --> Verify[JwtUtil: HMAC signature and expiry]
 Verify --> Details[CustomUserDetailsService]
 Details --> Context[Spring SecurityContext]
 Context --> Authz[SecurityFilterChain]
 Authz --> Controllers
 Controllers --> Services[Services and ownership checks]
 Services --> DB[(PostgreSQL / H2)]
 Services --> Groq[Groq API]
 Services --> YouTube[YouTube Data API]
```

## Implemented controls verified in source

### Authentication and password storage
- Public registration/login endpoints are `POST /api/auth/register` and `POST /api/auth/login`.
- Email is trimmed and lowercased before persistence/lookup.
- Registration encodes the password with Spring's `BCryptPasswordEncoder`; the hash is stored in `users.password_hash`.
- Login uses `PasswordEncoder.matches` and returns a generic invalid email/password message.
- Registration DTO requires nonblank name/email/password, valid email and password length of at least six.
- Auth controller limits attempts to 20 per minute per derived client-IP/email key.

### JWT
- JJWT 0.12.6 is used.
- Token subject is normalized email; issued-at and expiry claims are set.
- HMAC signing key is derived from configured secret bytes.
- Signed claims are parsed with signature verification; expired/invalid tokens fail validation.
- `JwtAuthFilter` reads Authorization: Bearer, reloads UserDetails, sets authentication in SecurityContext and clears context for stale/deleted users.
- Default expiry is 86,400,000 ms (24 hours); sessions are stateless.

### Authorization
- Public matchers: `/`, `/api/health`, `/api/auth/**`, `/api/search/**`, `/error`; H2 console is public only if explicitly enabled.
- All other requests require authentication.
- Authenticated controllers obtain the principal via `@AuthenticationPrincipal UserDetails` and pass the user's email to services. Services implement user-scoped access.
- Authentication failures return 401; access denied returns 403.

### CORS and CSRF
- CORS allows configured origins, credentials, GET/POST/PUT/PATCH/DELETE/OPTIONS/HEAD and a defined header list including Authorization and Content-Type.
- Development localhost origin patterns are configurable.
- Production properties set `app.cors.allow-dev-patterns=false` and use `FRONTEND_URL`.
- CSRF is disabled in the stateless bearer-token API configuration. This is appropriate only while authentication remains header-token based rather than cookie/session based.

### Validation and error handling
- Jakarta validation and `@Valid` are used for registration/login, AI requests, playlist operations, watch creation, profile/preferences and study-plan requests.
- Limits include AI question max 1,000 chars; daily minutes 15–480; session actual minutes 1–720; required plan course list/date.
- Global advice returns 400 for validation/malformed requests, generic 500 for unhandled exceptions, and logs unexpected errors server-side.
- Security handlers return compact JSON 401/403 messages.

### Database and secrets
- Production properties require DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET and FRONTEND_URL.
- H2 console is disabled in production.
- Hibernate uses validate; Flyway manages schema.
- Groq and YouTube API keys are backend properties/environment values, not Vite frontend keys.
- Render blueprint declares sensitive variables as unsynchronized/private values.
- Docker runtime uses a non-root user.

## Configuration-sensitive findings

1. **Development JWT fallback exists in base application.properties.** The production profile requires JWT_SECRET without fallback, but production safety depends on actually activating `SPRING_PROFILES_ACTIVE=prod`. Running production without that profile risks using a known development signing secret. Keep production profile mandatory and fail deployment if it is absent.
2. **JWT utility itself also defines a fallback secret.** Ensure production profile and validator prevent this fallback from ever being used. Use a unique cryptographically random secret of at least 32 bytes.
3. **Token revocation/refresh is not evident.** There is no refresh token or server-side token revocation in the reviewed utility/filter; stolen tokens can remain valid until expiry or signing-key rotation.
4. **Rate limits are in-memory.** Auth and AI limits are per process, reset on restart and not shared across multiple Render instances. Auth key uses X-Forwarded-For if present; trust this only when requests pass through a trusted proxy that overwrites the header.
5. **Password minimum is six characters.** Raise it, encourage long passphrases and consider breached-password checks. BCrypt work factor is not explicitly set; benchmark and configure an appropriate cost.
6. **Most user_id columns lack FK constraints.** Ownership relies on application service checks; orphaned data/integrity errors are possible.
7. **Some request bodies are raw maps.** Note save and history-completion payloads lack typed DTO validation. Search query/filter parameters also lack explicit controller-level size/allowlist constraints.
8. **CORS allows credentials.** Production must use exact trusted origins; never combine credentials with wildcard origins. Production profile disables dev patterns.
9. **H2 console is dangerous if enabled on a reachable deployment.** Keep disabled outside local debugging.
10. **Docker build skips tests.** CI must run tests before image publication.

## Risk register

| Finding | Potential impact | Priority |
|---|---|---|
| Production profile not activated | Known development JWT fallback could be used | High |
| H2 console exposed | Database console exposure | High if enabled/reachable |
| In-memory rate limits | Distributed bypass and reset | Medium |
| Weak password minimum | Increased credential guessing risk | Medium |
| No token revocation | Stolen token usable until expiry | Medium |
| Missing user FKs | Integrity/orphan risk | Medium |
| Raw map inputs | Weaker validation | Medium |
| CORS credentials | Cross-origin exposure if origin policy misconfigured | Medium |
| Docker skips tests | Regressions may reach image | Medium |
| Provider settings unknown | TLS, backup, DB grants and API-key restrictions unverified | Operational |

These are source/configuration findings, not proof of exploitation in the deployed environment.

## Recommendations

1. Enforce `SPRING_PROFILES_ACTIVE=prod` in Render; fail fast if missing.
2. Generate JWT secret with a cryptographically secure random source (>=32 bytes); rotate if exposed.
3. Increase password minimum and tune BCrypt cost against production capacity.
4. Use shared rate limiting (gateway/WAF/Redis) and trust forwarded IP only from known proxy infrastructure.
5. Add typed validated DTOs for note and history completion; bound search query lengths and accepted filters.
6. Add user foreign keys after a data cleanup and deletion-policy review.
7. Decide whether refresh/revocation is required; add token lifecycle controls if logout must invalidate tokens immediately.
8. Keep exact production CORS origins and H2 console disabled.
9. Add CI tests and dependency/security scanning before Docker release.
10. Verify Supabase TLS, least-privilege DB role, network controls, backups/PITR and restore process.
11. Restrict and rotate Google/Groq keys; monitor quotas and errors.
12. Ensure logs never include passwords, JWTs, API keys or Authorization headers; add correlation IDs and security-event monitoring.

## Deployment security checklist

- [ ] Render activates prod profile and required environment variables exist.
- [ ] JWT_SECRET is unique, high entropy and not committed.
- [ ] DB and provider secrets remain server-side.
- [ ] H2 console disabled.
- [ ] CORS origin is exact Vercel origin; development patterns disabled.
- [ ] HTTPS used for frontend, backend and database connection.
- [ ] Supabase runtime role is least privilege; backups and restore are tested.
- [ ] Rate limiting is effective across instances.
- [ ] Password policy and BCrypt work factor reviewed.
- [ ] All write inputs have appropriate validation.
- [ ] Logs exclude credentials and bearer tokens.
- [ ] Tests and dependency scans run before deployment.

## Review boundaries

Source-visible controls are stated as implemented. Render, Vercel, Supabase, Google Cloud and Groq account-level settings (TLS enforcement, database grants, network restrictions, backups, key restrictions and deployed environment values) require dashboard verification. A live penetration test and dependency scan were not performed.
