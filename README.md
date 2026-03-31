# StoryMaker — AI-Powered Story & Video Generation Platform

## Architecture Overview

```
storymaker/
├── backend/          # Java Spring Boot 3 — Core business logic, auth, REST API
├── frontend/         # Angular 17+ — SPA with dashboard, auth, admin panel
├── ai-service/       # Python FastAPI — AI orchestration (LLM + Video Diffusion)
├── infra/            # Docker Compose, Nginx config, deployment scripts
└── docs/             # Architecture diagrams, API contracts, ADRs
```

### Why this split?
- **Spring Boot** handles auth, RBAC, persistence, and stable business rules — Java's type safety and Spring Security maturity make it ideal for the security-critical core.
- **Python AI Service** is isolated because AI/ML libraries (transformers, diffusers, LangChain) live in the Python ecosystem. Isolation also means the AI service can be scaled independently and swapped without touching the core.
- **Angular** provides a structured, testable frontend with strong typing (TypeScript) and a powerful router for protected routes.

---

## Prerequisites

| Tool | Version |
|------|---------|
| Java (JDK) | 21+ |
| Maven | 3.9+ |
| Node.js | 20+ |
| Angular CLI | 17+ |
| Python | 3.11+ |
| Docker & Docker Compose | Latest |
| PostgreSQL | 15+ (or via Docker) |

---

## Quick Start (Docker — Recommended)

```bash
# 1. Clone and enter the project
git clone <repo-url> && cd storymaker

# 2. Copy and fill in environment variables
cp .env.example .env
# Edit .env with your API keys and secrets

# 3. Start all services
docker compose up --build

# 4. Access the app
# Frontend:   http://localhost:4200
# Backend:    http://localhost:8080
# AI Service: http://localhost:8000
# API Docs:   http://localhost:8000/docs  (FastAPI Swagger)
```

---

## Manual Setup (Development)

### 1. PostgreSQL Database
```bash
# Option A: Docker
docker run -d --name storymaker-db \
  -e POSTGRES_DB=storymaker \
  -e POSTGRES_USER=storymaker \
  -e POSTGRES_PASSWORD=yourpassword \
  -p 5432:5432 postgres:15

# Option B: Local install — create DB manually
psql -U postgres -c "CREATE DATABASE storymaker;"
psql -U postgres -c "CREATE USER storymaker WITH PASSWORD 'yourpassword';"
psql -U postgres -c "GRANT ALL PRIVILEGES ON DATABASE storymaker TO storymaker;"
```

### 2. Spring Boot Backend
```bash
cd backend
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
# Edit with your DB credentials and JWT secret
mvn spring-boot:run -Dspring-boot.run.profiles=local
# Runs on http://localhost:8080
```

### 3. Python AI Service
```bash
cd ai-service
python -m venv venv
source venv/bin/activate      # Windows: venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env          # Edit with your LLM/Video API keys
uvicorn app.main:app --reload --port 8000
# Runs on http://localhost:8000
```

### 4. Angular Frontend
```bash
cd frontend
npm install
cp src/environments/environment.example.ts src/environments/environment.ts
# Edit API URLs if needed
ng serve
# Runs on http://localhost:4200
```

---

## Environment Variables Reference

See [.env.example](.env.example) for all required variables with descriptions.

---

## API Documentation

- **Backend REST API**: `http://localhost:8080/swagger-ui.html`
- **AI Service API**: `http://localhost:8000/docs`

---

## Security Model

- JWT Bearer tokens (15-min access, 7-day refresh)
- Roles: `ROLE_USER`, `ROLE_ADMIN`
- All AI generation requests are scoped to the authenticated user
- Admin endpoints require `ROLE_ADMIN` — validated at both controller and service layers
- CORS restricted to the frontend origin only

---

## Project Phases

- [x] Phase 1: Project structure & architecture
- [x] Phase 2: Security & JWT authentication
- [ ] Phase 3: Python AI service integration
- [ ] Phase 4: Backend story/video core logic
- [ ] Phase 5: Angular frontend & dashboard
- [ ] Phase 6: Admin management panel
- [ ] Phase 7: Docker deployment & production readiness
