"""
Configuration management for the AI Service.

Uses Pydantic Settings to load from environment variables and .env file.
This pattern gives us type safety, validation, and IDE autocomplete on all config values.
"""

from pydantic_settings import BaseSettings, SettingsConfigDict
from functools import lru_cache


class Settings(BaseSettings):
    """
    All settings are loaded from environment variables (case-insensitive).
    Defaults are provided for local development; production must set them all.
    """

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
    )

    # --- Service Identity ---
    app_name: str = "StoryMaker AI Service"
    debug: bool = False

    # --- Security ---
    # Shared secret that Spring Boot includes in the X-Internal-Secret header.
    # This prevents unauthorized direct calls to the AI service.
    # Empty default allows module-level import in tests (overridden via dependency_overrides).
    ai_service_secret: str = ""

    # --- LLM Configuration ---
    openai_api_key: str = ""
    anthropic_api_key: str = ""
    story_model: str = "gpt-4o-mini"
    story_max_tokens: int = 2048

    # --- Google Gemini (for video generation) ---
    google_api_key: str = ""

    # --- Hugging Face (for open-source models) ---
    huggingface_api_token: str = ""

    # --- Video Generation ---
    video_model_id: str = "damo-vilab/text-to-video-ms-1.7b"
    video_output_dir: str = "./outputs/videos"

    # --- Dummy Mode ---
    # When True, all AI calls return canned responses — useful for development
    # without API keys or GPU hardware.
    use_dummy_ai: bool = True


@lru_cache
def get_settings() -> Settings:
    """
    Returns a cached Settings instance.
    Using @lru_cache ensures settings are read once at startup, not on every request.
    """
    return Settings()
