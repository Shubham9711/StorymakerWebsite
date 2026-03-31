"""
Integration tests for the AI service story generation endpoint.

Uses FastAPI's TestClient (backed by httpx) to test the full request/response
cycle including security checks, validation, and dummy AI output.

Set USE_DUMMY_AI=true in the test environment — we don't want real API calls in tests.
"""

import pytest
from fastapi.testclient import TestClient
from app.main import app
from app.config import get_settings, Settings


# Override settings for tests — ensures dummy mode and known secret
def override_settings():
    return Settings(
        ai_service_secret="test-secret-12345",
        use_dummy_ai=True,
        video_output_dir="/tmp/test_outputs",
    )


app.dependency_overrides[get_settings] = override_settings

client = TestClient(app)
VALID_HEADERS = {"X-Internal-Secret": "test-secret-12345"}


class TestHealthEndpoint:
    def test_health_returns_ok(self):
        response = client.get("/api/v1/health")
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "ok"
        assert data["dummy_mode"] is True


class TestStoryGeneration:

    def test_generate_story_success_dummy_mode(self):
        """Full happy path — returns a story with all expected fields."""
        response = client.post(
            "/api/v1/generate/story",
            json={
                "prompt": "A lonely robot discovers what it means to dream",
                "genre": "sci-fi",
                "user_id": "test-user-001",
            },
            headers=VALID_HEADERS,
        )
        assert response.status_code == 200
        data = response.json()
        assert "story_text" in data
        assert len(data["story_text"]) > 50
        assert data["model_used"] == "dummy-model-v0"
        assert data["token_count"] is not None

    def test_generate_story_missing_secret_returns_403(self):
        """Requests without the shared secret must be rejected."""
        response = client.post(
            "/api/v1/generate/story",
            json={"prompt": "A test prompt here", "genre": "general", "user_id": "u1"},
            # No X-Internal-Secret header
        )
        assert response.status_code == 403

    def test_generate_story_wrong_secret_returns_403(self):
        response = client.post(
            "/api/v1/generate/story",
            json={"prompt": "A test prompt here", "genre": "general", "user_id": "u1"},
            headers={"X-Internal-Secret": "wrong-secret"},
        )
        assert response.status_code == 403

    def test_generate_story_prompt_too_short_returns_422(self):
        """Pydantic validation rejects prompts under 10 characters."""
        response = client.post(
            "/api/v1/generate/story",
            json={"prompt": "Short", "genre": "general", "user_id": "u1"},
            headers=VALID_HEADERS,
        )
        assert response.status_code == 422

    def test_generate_story_prompt_too_long_returns_422(self):
        response = client.post(
            "/api/v1/generate/story",
            json={"prompt": "x" * 501, "genre": "general", "user_id": "u1"},
            headers=VALID_HEADERS,
        )
        assert response.status_code == 422


class TestVideoGeneration:

    def test_submit_video_job_returns_job_id(self):
        """Video submission returns a job ID immediately."""
        response = client.post(
            "/api/v1/generate/video",
            json={
                "prompt": "A sunset over the ocean with gentle waves",
                "duration_seconds": 4,
                "user_id": "test-user-001",
            },
            headers=VALID_HEADERS,
        )
        assert response.status_code == 200
        data = response.json()
        assert "job_id" in data
        assert len(data["job_id"]) > 0
        assert data["status"] in ("queued", "processing", "completed")

    def test_poll_nonexistent_job_returns_404(self):
        response = client.get(
            "/api/v1/generate/video/status/nonexistent-job-id-xyz",
            headers=VALID_HEADERS,
        )
        assert response.status_code == 404

    def test_video_duration_above_max_returns_422(self):
        response = client.post(
            "/api/v1/generate/video",
            json={"prompt": "A beautiful mountain landscape", "duration_seconds": 99, "user_id": "u1"},
            headers=VALID_HEADERS,
        )
        assert response.status_code == 422
