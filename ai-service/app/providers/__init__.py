"""Chooses what answers: a real model, the labelled test stand-in, or nothing."""

from app.config import Settings
from app.providers.base import Provider


def build_provider(settings: Settings) -> Provider | None:
    choice = settings.ai_service_provider
    has_key = bool(settings.ai_api_key.get_secret_value().strip())
    if choice == "mock":
        from app.providers.mock import MockProvider

        return MockProvider()
    if choice in ("auto", "claude") and has_key:
        from app.providers.claude import ClaudeProvider

        return ClaudeProvider(settings)
    return None
