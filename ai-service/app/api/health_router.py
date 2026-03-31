"""
Health check endpoint — used by Docker Compose and load balancers.
"""

from fastapi import APIRouter, Depends
from pydantic import BaseModel
from app.config import Settings, get_settings

router = APIRouter()


class HealthResponse(BaseModel):
    status: str
    service: str
    dummy_mode: bool


@router.get("/health", response_model=HealthResponse)
async def health_check(settings: Settings = Depends(get_settings)):
    """Returns service health status. Always returns 200 if the service is up."""
    return HealthResponse(
        status="ok",
        service=settings.app_name,
        dummy_mode=settings.use_dummy_ai,
    )
