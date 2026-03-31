"""
Video Service — orchestrates video diffusion model calls.

Architecture note: Video generation can take 30 seconds to several minutes.
In production this MUST be async (job queue pattern). In dummy mode we
simulate completion immediately so the frontend flow can be tested end-to-end
without GPU hardware.

Production upgrade path:
  Replace the in-memory job_store with Redis.
  Replace asyncio.create_task with Celery tasks.
  The router and Spring Boot code do not need to change.
"""

import asyncio
import logging
import uuid
from datetime import datetime
from typing import Optional

from app.config import Settings

logger = logging.getLogger(__name__)

# In-memory job store — ONLY for development/dummy mode.
# In production, use Redis or a database table.
_job_store: dict[str, dict] = {}


class VideoService:

    def __init__(self, settings: Settings):
        self.settings = settings

    async def generate(self, prompt: str, duration_seconds: int, user_id: str) -> dict:
        """Submit a video generation job. Returns immediately with a job ID."""
        job_id = str(uuid.uuid4())
        _job_store[job_id] = {
            "job_id": job_id,
            "status": "queued",
            "video_url": None,
            "message": "Video generation queued.",
            "created_at": datetime.utcnow().isoformat(),
            "user_id": user_id,
        }

        if self.settings.use_dummy_ai:
            # Run dummy generation in the background (non-blocking)
            asyncio.create_task(
                self._dummy_generate(job_id, prompt, duration_seconds)
            )
        else:
            # TODO: Dispatch to Celery worker for real GPU generation
            asyncio.create_task(
                self._real_generate(job_id, prompt, duration_seconds)
            )

        return _job_store[job_id]

    async def get_status(self, job_id: str) -> Optional[dict]:
        """Returns the current status of a generation job."""
        return _job_store.get(job_id)

    async def _dummy_generate(self, job_id: str, prompt: str, duration_seconds: int):
        """Simulates video generation with a delay, then marks as complete."""
        logger.info(f"[DUMMY] Starting video generation job {job_id}")
        _job_store[job_id]["status"] = "processing"

        # Fixed 5-second delay in dummy mode — fast enough for testing
        await asyncio.sleep(5)

        _job_store[job_id].update({
            "status": "completed",
            "video_url": f"/api/v1/outputs/videos/dummy_{job_id[:8]}.mp4",
            "message": f"[DUMMY] Video generated successfully ({duration_seconds}s). "
                       f"Prompt: '{prompt[:40]}...'",
        })
        logger.info(f"[DUMMY] Video generation job {job_id} completed.")

    async def _real_generate(self, job_id: str, prompt: str, duration_seconds: int):
        """
        Real video generation using Hugging Face Diffusers.
        Requires a GPU with sufficient VRAM (8GB+ recommended).
        Uncomment and install torch/diffusers dependencies to enable.
        """
        _job_store[job_id]["status"] = "processing"
        try:
            # --- Uncomment for real GPU generation ---
            # import torch
            # from diffusers import DiffusionPipeline
            # import imageio
            # import os
            #
            # pipe = DiffusionPipeline.from_pretrained(
            #     self.settings.video_model_id,
            #     torch_dtype=torch.float16,
            # )
            # pipe = pipe.to("cuda")
            #
            # video_frames = pipe(prompt, num_frames=duration_seconds * 8).frames[0]
            #
            # output_path = os.path.join(
            #     self.settings.video_output_dir,
            #     f"{job_id}.mp4"
            # )
            # imageio.mimsave(output_path, video_frames, fps=8)
            #
            # _job_store[job_id].update({
            #     "status": "completed",
            #     "video_url": f"/outputs/videos/{job_id}.mp4",
            #     "message": "Video generated successfully.",
            # })

            raise NotImplementedError(
                "Real video generation is not enabled. "
                "Install GPU dependencies and uncomment the code above."
            )

        except Exception as e:
            logger.error(f"Video generation failed for job {job_id}: {e}")
            _job_store[job_id].update({
                "status": "failed",
                "message": "Video generation failed. Please try again.",
            })
