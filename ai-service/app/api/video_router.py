"""
Video generation endpoint.

Video generation is computationally expensive (seconds to minutes).
This endpoint accepts the request, starts generation, and returns a job ID.
Spring Boot polls /generate/video/status/{job_id} for completion.

Note: In Phase 3 (dummy mode), generation is instant.
In production, this would use a task queue (Celery + Redis).
"""

from fastapi import APIRouter, Depends, HTTPException, Header, status
from pydantic import BaseModel, Field

from app.config import get_settings, Settings
from app.services.video_service import VideoService

router = APIRouter()


class VideoRequest(BaseModel):
    prompt: str = Field(
        ...,
        min_length=10,
        max_length=300,
        description="Text description of the video scene",
        examples=["A dragon soaring over snow-capped mountains at sunset"]
    )
    duration_seconds: int = Field(
        default=4,
        ge=2,
        le=10,
        description="Desired video duration (2-10 seconds). Longer = more compute.",
    )
    user_id: str = Field(..., description="Authenticated user ID for audit logging.")


class VideoJobResponse(BaseModel):
    job_id: str
    status: str       # 'queued' | 'processing' | 'completed' | 'failed'
    video_url: str | None = None
    message: str


def verify_internal_secret(
    x_internal_secret: str | None = Header(default=None, alias="X-Internal-Secret"),
    settings: Settings = Depends(get_settings),
) -> None:
    import hmac
    if x_internal_secret is None or not hmac.compare_digest(x_internal_secret, settings.ai_service_secret):
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Forbidden.")


@router.post(
    "/generate/video",
    response_model=VideoJobResponse,
    dependencies=[Depends(verify_internal_secret)],
    summary="Submit a video generation request (async)",
)
async def generate_video(
    request: VideoRequest,
    settings: Settings = Depends(get_settings),
):
    service = VideoService(settings)
    result = await service.generate(
        prompt=request.prompt,
        duration_seconds=request.duration_seconds,
        user_id=request.user_id,
    )
    return VideoJobResponse(**result)


@router.get(
    "/generate/video/status/{job_id}",
    response_model=VideoJobResponse,
    dependencies=[Depends(verify_internal_secret)],
    summary="Poll video generation job status",
)
async def get_video_status(
    job_id: str,
    settings: Settings = Depends(get_settings),
):
    service = VideoService(settings)
    result = await service.get_status(job_id=job_id)
    if result is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Job not found.")
    return VideoJobResponse(**result)
