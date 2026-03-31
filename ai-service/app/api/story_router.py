"""
Story generation endpoint.

The Spring Boot backend calls POST /api/v1/generate/story with a prompt
and receives back a generated story. All requests must include the
X-Internal-Secret header matching the shared secret in config.
"""

from fastapi import APIRouter, Depends, HTTPException, Header, status
from pydantic import BaseModel, Field

from app.config import get_settings, Settings
from app.services.story_service import StoryService

router = APIRouter()


# ---------------------------------------------------------------------------
# Request / Response models
# ---------------------------------------------------------------------------

class StoryRequest(BaseModel):
    prompt: str = Field(
        ...,
        min_length=10,
        max_length=500,
        description="User's story idea (already sanitized by Spring Boot)",
        examples=["A lonely lighthouse keeper discovers a message in a bottle that changes his life."]
    )
    genre: str = Field(
        default="general",
        description="Story genre hint: fantasy, sci-fi, thriller, romance, general",
    )
    user_id: str = Field(
        ...,
        description="The authenticated user's ID — for audit logging only.",
    )


class StoryResponse(BaseModel):
    story_text: str
    model_used: str
    token_count: int | None = None


# ---------------------------------------------------------------------------
# Dependency: validate the internal secret header
# ---------------------------------------------------------------------------

def verify_internal_secret(
    x_internal_secret: str | None = Header(default=None, alias="X-Internal-Secret"),
    settings: Settings = Depends(get_settings),
) -> None:
    """
    Validates the shared secret sent by Spring Boot.
    Prevents external callers from directly hitting the AI service.
    Uses constant-time comparison to prevent timing attacks.
    """
    import hmac
    if x_internal_secret is None or not hmac.compare_digest(x_internal_secret, settings.ai_service_secret):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Invalid internal service secret.",
        )


# ---------------------------------------------------------------------------
# Route
# ---------------------------------------------------------------------------

@router.post(
    "/generate/story",
    response_model=StoryResponse,
    dependencies=[Depends(verify_internal_secret)],
    summary="Generate a story from a text prompt",
)
async def generate_story(
    request: StoryRequest,
    settings: Settings = Depends(get_settings),
):
    """
    Orchestrates story generation:
    1. Routes to dummy service (development) or real LLM (production)
    2. Returns the generated story text with metadata
    """
    service = StoryService(settings)
    result = await service.generate(prompt=request.prompt, genre=request.genre)
    return StoryResponse(**result)
