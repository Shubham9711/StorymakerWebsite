# StoryMaker — Complete Startup & Verification Guide

## Option A: Docker Compose (Recommended)

### Step 1 — Prerequisites
```bash
docker --version        # 24+
docker compose version  # 2.x
```

### Step 2 — Environment
```bash
cd "c:/Worklearning/AI tools Projects/StorymakerWebsite"
cp .env.example .env
```

Open `.env` and set the required values:

| Variable | What to set |
|----------|-------------|
| `POSTGRES_PASSWORD` | Any strong password |
| `JWT_SECRET` | Run: `openssl rand -base64 64` |
| `AI_SERVICE_SECRET` | Run: `openssl rand -hex 32` |
| `USE_DUMMY_AI` | `true` (no API key needed for testing) |

### Step 3 — Build and start all services
```bash
docker compose up --build
```

Expected startup sequence (watch the logs):
```
storymaker-postgres   | database system is ready to accept connections
storymaker-backend    | Flyway: Successfully applied 3 migrations
storymaker-backend    | Started StoryMakerApplication in 8.3 seconds
storymaker-ai         | Uvicorn running on http://0.0.0.0:8000
storymaker-frontend   | nginx: ready
```

### Step 4 — Verify all services are healthy
```bash
docker compose ps
```
All four services should show `(healthy)`.

### Step 5 — Access the platform

| Service | URL |
|---------|-----|
| Frontend (Angular) | http://localhost:4200 |
| Backend API Docs | http://localhost:8080/swagger-ui.html |
| AI Service Docs | http://localhost:8000/docs |
| Actuator Health | http://localhost:8080/actuator/health |

---

## Option B: Manual Development Setup

### 1. PostgreSQL
```bash
docker run -d --name storymaker-db \
  -e POSTGRES_DB=storymaker \
  -e POSTGRES_USER=storymaker \
  -e POSTGRES_PASSWORD=yourpassword \
  -p 5432:5432 \
  postgres:15-alpine
```

### 2. Spring Boot Backend
```bash
cd backend

# Set environment variables (PowerShell)
$env:JWT_SECRET="$(openssl rand -base64 64)"
$env:AI_SERVICE_SECRET="local-dev-secret"
$env:POSTGRES_DB="storymaker"
$env:POSTGRES_USER="storymaker"
$env:POSTGRES_PASSWORD="yourpassword"
$env:FRONTEND_ORIGIN="http://localhost:4200"
$env:AI_SERVICE_URL="http://localhost:8000"

mvn spring-boot:run -Dspring-boot.run.profiles=local
# Flyway migrations run automatically on startup
# Swagger UI: http://localhost:8080/swagger-ui.html
```

### 3. Python AI Service
```bash
cd ai-service
python -m venv venv
source venv/bin/activate      # Windows: venv\Scripts\activate
pip install -r requirements.txt

# Create .env from example
cp .env.example .env
# Set AI_SERVICE_SECRET to match the Spring Boot value above

uvicorn app.main:app --reload --port 8000
# API Docs: http://localhost:8000/docs
```

### 4. Angular Frontend
```bash
cd frontend
npm install
ng serve
# Proxy config routes /api → http://localhost:8080 automatically
# App: http://localhost:4200
```

---

## Verification Checklist

Run through each check to confirm end-to-end functionality.

### Auth Flow
```bash
# Register a new user
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","email":"test@example.com","password":"Test@1234"}'
# Expected: 201 with { "accessToken": "eyJ...", "role": "ROLE_USER" }

# Login
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"Test@1234"}'
# Expected: 200 with tokens

# Save the access token
TOKEN="<paste accessToken here>"
```

### Story Generation Flow
```bash
# Submit a story (returns 202 immediately)
curl -X POST http://localhost:8080/api/v1/stories/generate \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"prompt":"A robot discovers music for the first time","genre":"sci-fi"}'
# Expected: 202 with { "id": "uuid", "status": "PENDING" }

STORY_ID="<paste id here>"

# Poll until complete (takes ~2s in dummy mode)
curl http://localhost:8080/api/v1/stories/$STORY_ID \
  -H "Authorization: Bearer $TOKEN"
# Expected: { "status": "COMPLETED", "storyText": "..." }
```

### Video Generation Flow
```bash
curl -X POST http://localhost:8080/api/v1/videos/generate \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"prompt":"A dragon soaring over mountains at sunset","durationSeconds":4}'
# Expected: 202 with { "id": "uuid", "status": "PENDING" }

VIDEO_ID="<paste id here>"

# Poll status (dummy mode completes in ~8s)
curl http://localhost:8080/api/v1/videos/$VIDEO_ID \
  -H "Authorization: Bearer $TOKEN"
# Expected: { "status": "COMPLETED", "videoUrl": "/api/v1/outputs/..." }
```

### Admin Flow
```bash
# Login as admin (seeded by V3 migration)
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@storymaker.local","password":"Admin@StoryMaker1"}' \
  | python -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

# Platform stats
curl http://localhost:8080/api/v1/admin/stats \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# Expected: { "totalUsers": 1, "totalStories": 1, ... }

# List all users
curl http://localhost:8080/api/v1/admin/users \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# Verify ROLE_USER cannot access admin (must return 403)
curl http://localhost:8080/api/v1/admin/stats \
  -H "Authorization: Bearer $TOKEN"
# Expected: 403 Forbidden
```

### AI Service Direct Verification
```bash
AI_SECRET="<your AI_SERVICE_SECRET>"

curl http://localhost:8000/api/v1/health
# Expected: { "status": "ok", "dummy_mode": true }

curl -X POST http://localhost:8000/api/v1/generate/story \
  -H "X-Internal-Secret: $AI_SECRET" \
  -H "Content-Type: application/json" \
  -d '{"prompt":"A child finds a magic library","genre":"fantasy","user_id":"test-001"}'
# Expected: { "story_text": "...", "model_used": "dummy-model-v0" }
```

### Python Test Suite
```bash
cd ai-service
source venv/bin/activate
pytest tests/ -v
# Expected: 11 tests pass
```

### Spring Boot Test Suite
```bash
cd backend
mvn test
# Expected: JwtServiceTest (5 tests) + AuthControllerTest (6 tests) + AdminControllerTest (6 tests)
```

---

## Enabling Real AI (Production)

### Story Generation with OpenAI
```env
USE_DUMMY_AI=false
OPENAI_API_KEY=sk-proj-...
STORY_MODEL=gpt-4o-mini
```

### Story Generation with Anthropic Claude
```env
USE_DUMMY_AI=false
ANTHROPIC_API_KEY=sk-ant-...
```

### Video Generation (requires GPU)
In `ai-service/app/services/video_service.py`, uncomment the GPU generation block
and install the heavy dependencies:
```bash
pip install torch diffusers transformers accelerate imageio[ffmpeg]
```
Minimum: NVIDIA GPU with 8GB VRAM. Recommended: A10G (24GB) or better.

---

## Switching from Dummy to Real AI (Zero Downtime)
```bash
# Update .env
USE_DUMMY_AI=false
OPENAI_API_KEY=sk-proj-...

# Restart only the AI service (no DB downtime, Spring Boot keeps running)
docker compose up -d --build --no-deps ai-service
```

---

## Admin First-Run Security
```
Default admin credentials (from V3 Flyway migration):
  Email:    admin@storymaker.local
  Password: Admin@StoryMaker1

⚠️  Change this password immediately after first login.
⚠️  In production, replace the bcrypt hash in V3__seed_admin_user.sql
    before running migrations, or update via direct DB query.
```

---

## Troubleshooting

| Symptom | Likely cause | Fix |
|---------|-------------|-----|
| Backend exits with `WeakKeyException` | JWT_SECRET too short | Must be 64+ chars base64 — run `openssl rand -base64 64` |
| Story stays in PENDING forever | AI service unreachable | Check `docker compose logs ai-service` |
| 403 on all API calls | Wrong CORS origin | Set `FRONTEND_ORIGIN` to match your browser URL |
| Flyway migration fails | Schema version conflict | Run `SELECT * FROM flyway_schema_history` in DB to inspect |
| Angular shows blank page | Build error | Run `ng build` locally to see TypeScript errors |
| Video never completes | Polling scheduler not running | Ensure `@EnableScheduling` is on `AsyncConfig.java` |
