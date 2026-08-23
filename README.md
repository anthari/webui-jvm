# Open WebUI on the JVM

A scoped, portfolio-sized rebuild of a slice of [Open WebUI](https://github.com/open-webui/open-webui) on a Java/Angular stack — built to get hands-on with current Spring and Angular before interviews, not to reach feature parity with the original. See the sprint plan for the full rationale and the "what's reference-only vs. actually built" scope.

## Stack

| | |
|---|---|
| Backend | Spring Boot 4.1, Spring Framework 7, Java 25 (Temurin) |
| Modularity | Spring Modulith 2.1 — package-per-module boundaries, enforced by an ArchUnit-backed test, not just convention |
| Auth | Spring Security 7 — self-issued RSA-signed JWT (resource server + encoder), GitHub OAuth2 login, method-level RBAC |
| Chat | Spring AI 2.0 `ChatClient` over Ollama, streamed token-by-token over WebSocket/STOMP, JWT-authenticated on the STOMP CONNECT frame, virtual threads on both the HTTP and STOMP channels |
| RAG | Apache Tika ingestion, `TokenTextSplitter` chunking, pgvector via Spring AI's `VectorStore`, per-user retrieval wired into the chat stream with citations |
| Persistence | Spring Data JPA + Hibernate, Postgres (pgvector-enabled image — see below) |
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
    chat/     — Chat/ChatMessage (owner referenced by id only, not a JPA
                relationship — see the note in Chat.java), REST history
                endpoints, WebSocket/STOMP config, streaming message handler
                with retrieval + citations wired in
    rag/      — KnowledgeController (Tika parse -> chunk -> embed -> pgvector)
    tools/    — Tools / MCP module (GitHub HTTP interface client demo)
  src/test/java/dev/webuijvm/
    ModularityTests.java              — fails the build on a module boundary violation
    core/user/UserRepositoryIT.java   — Testcontainers-backed persistence test
    core/auth/AuthFlowIT.java         — register/login/RBAC over the real security filter chain
    chat/ChatStreamIT.java            — real WebSocket, real JWT, real STOMP frames,
                                         stubbed model (see StubChatModelConfig)
    chat/RagChatIT.java               — upload a doc, ask about it, assert the citation
                                         comes back (stubbed embeddings, see rag/StubEmbeddingModelConfig)
```

Each top-level package under `dev.webuijvm` is a Spring Modulith application module. `ModularityTests` calls `ApplicationModules.of(BackendApplication.class).verify()` — if `chat` reaches into `rag`'s internals without going through a public API, the build fails.

## Running locally

Prerequisites: JDK 25, Docker (for Testcontainers and the dev Postgres instance — note the dev/test image is `pgvector/pgvector:pg17`, not plain `postgres`, so RAG's embedding column has somewhere to live).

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

### Chat

Needs [Ollama](https://ollama.com) running locally with a model pulled (`ollama pull gemma3:270m` — small and fast to iterate against; swap via `OLLAMA_MODEL` env var for anything else you've already pulled). The app boots and every non-chat endpoint works fine even without Ollama running — Spring AI's `ChatModel` bean doesn't connect eagerly, it only reaches out when a chat message actually gets sent.

Chat history is plain REST:

```bash
# create a chat
curl -X POST http://localhost:8080/api/chats -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" -d '{"title":"My chat"}'

# list your chats / a chat's message history
curl http://localhost:8080/api/chats -H "Authorization: Bearer <token>"
curl http://localhost:8080/api/chats/<chatId>/messages -H "Authorization: Bearer <token>"
```

Sending a message and receiving the streamed reply happens over WebSocket/STOMP, not REST — curl can't speak that protocol, so there's no one-liner for it. Connect to `ws://localhost:8080/ws`, send a STOMP CONNECT frame with an `Authorization: Bearer <token>` header, subscribe to `/user/queue/chats.<chatId>`, then send a `{"content": "..."}` JSON body to `/app/chats/<chatId>/send`. Tokens arrive as `{"content": "...", "done": false}` until a final `{"content": "", "done": true}`.

`backend/src/test/java/dev/webuijvm/chat/ChatStreamIT.java` is a complete, runnable example of this exact flow using `WebSocketStompClient` — read that if you want working client code instead of the protocol description above.

### Knowledge (RAG)

Also needs Ollama, plus an embedding model pulled (`ollama pull nomic-embed-text` — 768-dimensional output, which is why `spring.ai.vectorstore.pgvector.dimensions=768` is hardcoded rather than inferred; swap both together if you use a different embedding model).

```bash
curl -X POST http://localhost:8080/api/knowledge -H "Authorization: Bearer <token>" \
  -F "file=@notes.pdf"
```

Tika extracts the text (PDF, DOCX, plain text, whatever it supports), `TokenTextSplitter` chunks it, and each chunk is embedded and stored in pgvector tagged with your `ownerId` and the original filename. From then on, every chat message you send runs a similarity search scoped to your own uploads first — if anything relevant comes back, it's injected into the model's prompt as context, and the filenames used show up in the final streamed frame's `citations` array. Nothing uploaded yet, or nothing relevant found, just means an empty `citations` list and a plain, uncontextualized answer — same code path either way, no special-casing.

## Testing

```bash
cd backend
./mvnw clean verify
```

This runs unit/context tests (Surefire) plus the Modulith boundary check, `UserRepositoryIT`, `AuthFlowIT`, `ChatStreamIT`, and `RagChatIT` — all against a real pgvector-enabled Postgres container (Failsafe). None of it needs Ollama running; `StubChatModelConfig` and `StubEmbeddingModelConfig` (both `@Primary`) swap in canned models so both the streaming and RAG tests are deterministic and CI-safe. `verify` is also what CI runs.

## Sprint status

- [x] **01 — Spring Boot 4 skeleton, Modulith-shaped.** Module boundaries, one JPA entity + Testcontainers IT, one declarative HTTP interface client, GitHub Actions CI.
- [x] **02 — Auth (Spring Security 7, JWT, OAuth2).** Self-issued RSA-signed JWTs (register/login), GitHub OAuth2 login minting the same token type, `@PreAuthorize`-enforced admin endpoint, delegating password encoder.
- [x] **03 — Streaming chat (Spring AI `ChatClient`, WebSocket/STOMP, virtual threads).** Chat/ChatMessage persistence (owner referenced by id — first real cross-module boundary), JWT-authenticated STOMP CONNECT, token-by-token streaming from a real Ollama model, virtual threads wired explicitly onto the STOMP channels (Spring MVC's virtual-thread switch doesn't cover them).
- [x] **04 — RAG slice (Tika, pgvector via Spring AI `VectorStore`).** Upload → Tika → chunk → embed → pgvector, per-user-scoped similarity search wired into the chat stream, citations surfaced on the final frame. Live-verified with a fact the model couldn't possibly know from training data.
- [ ] 05 — Tool calling & MCP
- [ ] 06 — Angular 22 UI (signals, zoneless, `httpResource()`)
