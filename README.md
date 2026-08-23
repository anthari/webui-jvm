# Open WebUI on the JVM

A scoped, portfolio-sized rebuild of a slice of [Open WebUI](https://github.com/open-webui/open-webui) on a Java/Angular stack — built to get hands-on with current Spring and Angular before interviews, not to reach feature parity with the original. See the sprint plan for the full rationale and the "what's reference-only vs. actually built" scope.

## Stack

| | |
|---|---|
| Backend | Spring Boot 4.1, Spring Framework 7, Java 25 (Temurin) |
| Modularity | Spring Modulith 2.1 — package-per-module boundaries, enforced by an ArchUnit-backed test, not just convention |
| Persistence | Spring Data JPA + Hibernate, Postgres |
| Testing | JUnit 5, Testcontainers (real Postgres in CI, not H2), Surefire for unit tests / Failsafe for integration tests |
| Build | Maven (wrapper committed, no local Maven install required) |
| CI | GitHub Actions (`.github/workflows/backend-ci.yml`) |

## Repo layout

```
backend/
  src/main/java/dev/webuijvm/
    core/     — Core / Auth module (User entity + repository)
    chat/     — stub, sprint 03
    rag/      — stub, sprint 04
    tools/    — Tools / MCP module (GitHub HTTP interface client demo)
  src/test/java/dev/webuijvm/
    ModularityTests.java         — fails the build on a module boundary violation
    core/user/UserRepositoryIT.java — Testcontainers-backed persistence test
```

Each top-level package under `dev.webuijvm` is a Spring Modulith application module. `ModularityTests` calls `ApplicationModules.of(BackendApplication.class).verify()` — if `chat` reaches into `rag`'s internals without going through a public API, the build fails.

## Running locally

Prerequisites: JDK 25, Docker (for Testcontainers and the dev Postgres instance).

```bash
cd backend
./mvnw spring-boot:run
```

Spring Boot's Docker Compose support (`spring-boot-docker-compose`) starts `compose.yaml`'s Postgres container automatically — no manual `docker compose up` needed. The app comes up on `http://localhost:8080`.

Try the two things sprint 01 actually built:

```bash
# health check
curl http://localhost:8080/actuator/health

# declarative HTTP interface client (Spring generates the implementation
# from the GitHubClient interface at runtime — no hand-written HTTP code)
curl http://localhost:8080/api/tools/github/spring-projects/spring-boot
```

## Testing

```bash
cd backend
./mvnw clean verify
```

This runs three things: unit/context tests (Surefire), the Modulith boundary check, and `UserRepositoryIT` against a real Postgres container (Failsafe). `verify` is also what CI runs.

## Sprint status

- [x] **01 — Spring Boot 4 skeleton, Modulith-shaped.** Module boundaries, one JPA entity + Testcontainers IT, one declarative HTTP interface client, GitHub Actions CI.
- [ ] 02 — Auth (Spring Security 7, JWT, OAuth2)
- [ ] 03 — Streaming chat (Spring AI `ChatClient`, WebSocket/STOMP, virtual threads)
- [ ] 04 — RAG slice (Tika, pgvector via Spring AI `VectorStore`)
- [ ] 05 — Tool calling & MCP
- [ ] 06 — Angular 22 UI (signals, zoneless, `httpResource()`)
