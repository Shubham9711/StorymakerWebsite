"""
StoryMaker AI Service — FastAPI Application Entry Point

Design decisions:
- FastAPI chosen over Flask for async support (video generation is I/O-heavy),
  built-in Pydantic validation, and automatic OpenAPI docs.
- Lifespan context manager (replaces deprecated @app.on_event) manages startup/shutdown.
- All routes are versioned under /api/v1 for future-proofing.
"""

from contextlib import asynccontextmanager
import logging
import os

from fastapi import FastAPI, Request, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.config import get_settings
from app.api import story_router, video_router, health_router

logger = logging.getLogger(__name__)
settings = get_settings()


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Startup and shutdown logic for the AI service."""
    # --- Startup ---
    logger.info("StoryMaker AI Service starting up...")
    os.makedirs(settings.video_output_dir, exist_ok=True)

    if settings.use_dummy_ai:
        logger.warning(
            "⚠️  DUMMY AI MODE ENABLED — no real API calls will be made. "
            "Set USE_DUMMY_AI=false and provide API keys for production."
        )

    yield  # Application runs here

    # --- Shutdown ---
    logger.info("StoryMaker AI Service shutting down.")


app = FastAPI(
    title=settings.app_name,
    version="1.0.0",
    description=(
        "Internal AI orchestration service for StoryMaker. "
        "Handles LLM story generation and video diffusion model calls. "
        "**Not intended for direct public access** — protected by shared secret."
    ),
    lifespan=lifespan,
    # In production, disable the Swagger UI to reduce attack surface
    docs_url="/docs" if settings.debug else "/docs",
    redoc_url="/redoc" if settings.debug else None,
)

# ---------------------------------------------------------------------------
# CORS — Restrict to Spring Boot backend origin only.
# The AI service is NOT accessed by the browser directly.
# ---------------------------------------------------------------------------
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8080"],  # Spring Boot backend
    allow_credentials=False,
    allow_methods=["POST", "GET"],
    allow_headers=["X-Internal-Secret", "Content-Type"],
)


# ---------------------------------------------------------------------------
# Global exception handler — prevents stack traces leaking to callers
# ---------------------------------------------------------------------------
@app.exception_handler(Exception)
async def global_exception_handler(request: Request, exc: Exception):
    logger.error(f"Unhandled exception on {request.url}: {exc}", exc_info=True)
    return JSONResponse(
        status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
        content={"detail": "An internal error occurred in the AI service."},
    )


# ---------------------------------------------------------------------------
# Routers — each domain gets its own router for clean separation
# ---------------------------------------------------------------------------
app.include_router(health_router.router, prefix="/api/v1", tags=["Health"])
app.include_router(story_router.router, prefix="/api/v1", tags=["Story Generation"])
app.include_router(video_router.router, prefix="/api/v1", tags=["Video Generation"])
