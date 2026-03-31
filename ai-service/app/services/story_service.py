"""
Story Service — orchestrates LLM calls for story generation.

Pattern: The service checks 'use_dummy_ai' flag.
- Dummy mode: returns a hardcoded response (Phase 3 development)
- Real mode: calls OpenAI or Anthropic API based on which key is configured

This abstraction means the router never needs to change when we swap providers.
"""

import logging
from app.config import Settings

logger = logging.getLogger(__name__)


class StoryService:

    def __init__(self, settings: Settings):
        self.settings = settings

    async def generate(self, prompt: str, genre: str) -> dict:
        """
        Generate a story from a prompt.
        Returns a dict matching StoryResponse fields.
        """
        if self.settings.use_dummy_ai:
            return await self._dummy_generate(prompt, genre)

        if self.settings.openai_api_key:
            return await self._openai_generate(prompt, genre)

        if self.settings.anthropic_api_key:
            return await self._anthropic_generate(prompt, genre)

        raise RuntimeError(
            "No AI provider configured. Set OPENAI_API_KEY or ANTHROPIC_API_KEY, "
            "or enable USE_DUMMY_AI=true for development."
        )

    async def _dummy_generate(self, prompt: str, genre: str) -> dict:
        """
        Returns a canned story response.
        Simulates a short delay to mimic real API latency in the UI.
        """
        import asyncio
        logger.info(f"[DUMMY] Generating story for prompt: '{prompt[:50]}...'")
        await asyncio.sleep(1.5)  # Simulate network latency

        dummy_story = (
            f"[DUMMY STORY — Genre: {genre.upper()}]\n\n"
            f"Once upon a time, inspired by the idea: \"{prompt}\"\n\n"
            "The old lighthouse stood at the edge of the world, where the sea met the sky "
            "in an eternal grey embrace. Its keeper, a man named Elias, had not spoken to "
            "another soul in three years — until the morning he found the bottle.\n\n"
            "Inside, on paper so thin it seemed made of dried sea-foam, were seven words:\n"
            "\"I know you are still waiting. Come home.\"\n\n"
            "Elias read the message forty-seven times before the storm hit.\n\n"
            "[This is a placeholder story. Connect a real LLM API to generate authentic content.]"
        )

        return {
            "story_text": dummy_story,
            "model_used": "dummy-model-v0",
            "token_count": len(dummy_story.split()),
        }

    async def _openai_generate(self, prompt: str, genre: str) -> dict:
        """Calls OpenAI Chat Completions API."""
        from openai import AsyncOpenAI

        client = AsyncOpenAI(api_key=self.settings.openai_api_key)

        system_prompt = (
            "You are a creative fiction writer. Write an engaging, well-structured short story "
            f"in the {genre} genre. The story should be 3-5 paragraphs, suitable for all ages, "
            "with a clear beginning, middle, and satisfying ending."
        )

        response = await client.chat.completions.create(
            model=self.settings.story_model,
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": f"Write a story about: {prompt}"},
            ],
            max_tokens=self.settings.story_max_tokens,
            temperature=0.8,  # Higher creativity for stories
        )

        content = response.choices[0].message.content
        return {
            "story_text": content,
            "model_used": self.settings.story_model,
            "token_count": response.usage.total_tokens,
        }

    async def _anthropic_generate(self, prompt: str, genre: str) -> dict:
        """Calls Anthropic Claude API."""
        import anthropic

        client = anthropic.AsyncAnthropic(api_key=self.settings.anthropic_api_key)

        message = await client.messages.create(
            model="claude-3-haiku-20240307",
            max_tokens=self.settings.story_max_tokens,
            messages=[
                {
                    "role": "user",
                    "content": (
                        f"Write a {genre} short story (3-5 paragraphs) about: {prompt}. "
                        "Make it engaging with a clear narrative arc."
                    ),
                }
            ],
        )

        content = message.content[0].text
        return {
            "story_text": content,
            "model_used": "claude-3-haiku-20240307",
            "token_count": message.usage.input_tokens + message.usage.output_tokens,
        }
