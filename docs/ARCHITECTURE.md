# StoryMaker — Architecture Decision Record (ADR)

## System Architecture

```
                         ┌─────────────────────────────┐
                         │       User's Browser         │
                         └──────────────┬──────────────┘
                                        │ HTTP (port 80)
                         ┌──────────────▼──────────────┐
                         │    Nginx (Angular SPA)        │
                         │  Serves static files          │
                         │  Reverse proxies /api/        │
                         └──────────────┬──────────────┘
                                        │ HTTP (port 8080)
                         ┌──────────────▼──────────────┐
                         │   Spring Boot Backend         │
                         │  - Auth (JWT)                 │
                         │  - Business logic             │
                         │  - REST API                   │
                         │  - DB queries (JPA)           │
                         └──────┬──────────┬────────────┘
                                │          │
               ┌────────────────▼──┐  ┌───▼─────────────┐
               │   PostgreSQL DB    │  │  Python AI Svc   │
               │  (users, stories,  │  │  (LLM calls,     │
               │   videos)          │  │   video diffusion)│
               └───────────────────┘  └──────────────────┘
```

## Key Design Decisions

### 1. Why separate the AI Service?
The Python ecosystem has near-exclusive dominance in AI/ML tooling (PyTorch, Hugging Face Diffusers, LangChain). Running Python models from JVM would require JNI or subprocess calls — both fragile and slow. A dedicated FastAPI service gives us:
- Independent scaling (AI service needs GPU, backend needs CPU/memory)
- Independent deployment and updates without touching auth/business logic
- Clean interface contract (HTTP + JSON) that is easy to mock/test

### 2. Why Spring Boot for the core?
- Spring Security provides battle-tested JWT + RBAC out of the box
- Spring Data JPA + Flyway gives type-safe, versioned database access
- Java's compile-time safety catches whole classes of bugs early
- Spring Boot Actuator provides production-grade health/metrics endpoints

### 3. Why Angular (not React/Vue)?
- Angular's opinionated structure (modules, services, guards) scales well for multi-team development
- Built-in HttpClient with interceptors makes adding JWT headers trivial
- Route Guards provide first-class support for RBAC on the frontend
- Strong TypeScript integration matches the backend's type-safety philosophy

### 4. Why JWT (not sessions)?
- Stateless — the backend scales horizontally without session store synchronization
- Mobile/API-friendly — the same JWT works for future mobile apps or third-party integrations
- RBAC claims are embedded in the token — no DB lookup needed to check roles on most requests

### 5. Why Flyway (not Hibernate auto-ddl)?
- `spring.jpa.hibernate.ddl-auto=create-drop` is a production disaster waiting to happen
- Flyway gives deterministic, auditable, version-controlled schema evolution
- Rollback scripts can be scripted (V2__rollback.sql)
- Works correctly across environments (local, staging, prod) without surprises

### 6. Inter-service Security (Spring Boot → Python)
The AI service is NOT publicly accessible. It is protected by:
1. Docker network isolation — only `backend` container can reach `ai-service`
2. `X-Internal-Secret` header — a shared secret verified on every request using constant-time comparison (prevents timing attacks)

## Data Flow: Story Generation

```
User clicks "Generate Story"
    │
    ▼
Angular StoryCreateComponent
    │  POST /api/v1/stories/generate
    │  { prompt, genre }
    │  Authorization: Bearer <JWT>
    ▼
Spring Boot AuthFilter validates JWT
    │
    ▼
StoryController.generateStory()
    │  Creates Story entity (status=PENDING)
    │  Saves to DB
    │  Returns { storyId, status: 'PENDING' }
    │
    ▼ (async, non-blocking)
AiGenerationService.generateStoryAsync()
    │  Updates Story status=PROCESSING
    │  POST http://ai-service:8000/api/v1/generate/story
    │  X-Internal-Secret: <shared_secret>
    │  { prompt, genre, userId }
    ▼
Python StoryService
    │  Calls OpenAI / Anthropic / Dummy
    │  Returns { story_text, model_used, token_count }
    ▼
Spring Boot updates Story (status=COMPLETED, story_text=...)
    │
    ▼
Angular polls GET /api/v1/stories/{storyId}
    │  Until status=COMPLETED or FAILED
    ▼
Angular renders story in the dashboard
```
