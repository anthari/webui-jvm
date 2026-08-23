# Open WebUI on the JVM

A scoped, portfolio-sized rebuild of a slice of [Open WebUI](https://github.com/open-webui/open-webui) on a Java/Angular stack — built to get hands-on with current Spring and Angular before interviews, not to reach feature parity with the original. See the sprint plan for the full rationale and the "what's reference-only vs. actually built" scope.

## Stack

| | |
|---|---|
| Backend | Spring Boot 4.1, Spring Framework 7, Java 25 (Temurin) |
| Modularity | Spring Modulith 2.1 — package-per-module boundaries, enforced by an ArchUnit-backed test, not just convention |
| Auth | Spring Security 7 — self-issued RSA-signed JWT (resource server + encoder), GitHub OAuth2 login, method-level RBAC |
| Persistence | Spring Data JPA + Hibernate, Postgres |
| Testing | JUnit 5, Testcontainers (real Postgres in CI, not H2), Surefire for unit tests / Failsafe for integration tests |
| Build | Maven (wrapper committed, no local Maven install required) |
| CI | GitHub Actions (`.github/workflows/backend-ci.yml`) |

## Repo layout

```
backend/
  src/main/java/dev/webuijvm/
    core/
      user/   — User entity, repository, Role, admin-only user listing
      auth/   — JWT signing/validation, password encoding, register/login,
                GitHub OAuth2 login, SecurityFilterChain
    chat/     — stub, sprint 03
    rag/      — stub, sprint 04
    tools/    — Tools / MCP module (GitHub HTTP interface client demo)
  src/test/java/dev/webuijvm/
    ModularityTests.java              — fails the build on a module boundary violation
    core/user/UserRepositoryIT.java   — Testcontainers-backed persistence test
    core/auth/AuthFlowIT.java         — register/login/RBAC over the real security filter chain
```

Each top-level package under `dev.webuijvm` is a Spring Modulith application module. `ModularityTests` calls `ApplicationModules.of(BackendApplication.class).verify()` — if `chat` reaches into `rag`'s internals without going through a public API, the build fails.

## Running locally

Prerequisites: JDK 25, Docker (for Testcontainers and the dev Postgres instance).

```bash
cd backend
./mvnw spring-boot:run
```

Spring Boot's Docker Compose support (`spring-boot-docker-compose`) starts `compose.yaml`'s Postgres container automatically — no manual `docker compose up` needed. The app comes up on `http://localhost:8080`.

Try the endpoints built so far:

```bash
# health check
curl http://localhost:8080/actuator/health

# declarative HTTP interface client (Spring generates the implementation
# from the GitHubClient interface at runtime — no hand-written HTTP code)
curl http://localhost:8080/api/tools/github/spring-projects/spring-boot

# register — returns a Bearer JWT
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"ada@example.com","displayName":"Ada Lovelace","password":"correct-horse"}'

# login — same shape of response
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"ada@example.com","password":"correct-horse"}'

# protected endpoint — needs a token, and ADMIN role (new users default to USER)
curl http://localhost:8080/api/admin/users -H "Authorization: Bearer <token>"
```

There's deliberately no self-service "make me admin" endpoint. To try the admin path locally, promote a row directly:

```bash
docker exec backend-postgres-1 psql -U webuijvm -d webuijvm \
  -c "UPDATE app_user SET role='ADMIN' WHERE email='ada@example.com';"
```
then log in again — the new token carries the updated role.

### GitHub OAuth2 login

`/oauth2/authorization/github` starts the flow, but it needs a real GitHub OAuth App — there's no API to create one programmatically, it's a one-time manual step:

1. GitHub → Settings → Developer settings → OAuth Apps → New OAuth App
2. Homepage URL: `http://localhost:8080`
3. Authorization callback URL: `http://localhost:8080/login/oauth2/code/github`
4. Export the generated credentials before starting the app:
   ```bash
   export GITHUB_CLIENT_ID=...
   export GITHUB_CLIENT_SECRET=...
   ```

Without these, the app still boots fine (falls back to a placeholder so CI and local dev aren't blocked on it) — the GitHub login button just won't complete the handshake until real credentials are set.

## Testing

```bash
cd backend
./mvnw clean verify
```

This runs unit/context tests (Surefire) plus the Modulith boundary check, `UserRepositoryIT`, and `AuthFlowIT` — all three against a real Postgres container (Failsafe). `verify` is also what CI runs.

## Sprint status

- [x] **01 — Spring Boot 4 skeleton, Modulith-shaped.** Module boundaries, one JPA entity + Testcontainers IT, one declarative HTTP interface client, GitHub Actions CI.
- [x] **02 — Auth (Spring Security 7, JWT, OAuth2).** Self-issued RSA-signed JWTs (register/login), GitHub OAuth2 login minting the same token type, `@PreAuthorize`-enforced admin endpoint, delegating password encoder.
- [ ] 03 — Streaming chat (Spring AI `ChatClient`, WebSocket/STOMP, virtual threads)
- [ ] 04 — RAG slice (Tika, pgvector via Spring AI `VectorStore`)
- [ ] 05 — Tool calling & MCP
- [ ] 06 — Angular 22 UI (signals, zoneless, `httpResource()`)
