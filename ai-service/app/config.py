"""Settings come only from environment variables."""

from functools import lru_cache
from typing import Literal

from pydantic import Field, SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict

MINIMUM_SECRET_BYTES = 32


class Settings(BaseSettings):
    model_config = SettingsConfigDict(extra="ignore")

    # Shared with the Spring Boot backend. Without it every request is refused.
    ai_service_secret: SecretStr = SecretStr("")
    # auto: Claude when AI_API_KEY is set, otherwise no model.
    # mock: fixed test answers, clearly labelled. It is not artificial intelligence.
    ai_service_provider: Literal["auto", "claude", "mock", "none"] = "auto"
    ai_service_docs: bool = False

    ai_api_key: SecretStr = SecretStr("")
    ai_model: str = "claude-opus-5-5"
    # low | medium | high. Empty for models without an effort setting.
    ai_effort: str = "medium"
    # Only for a proxy or gateway that speaks the Anthropic API.
    ai_base_url: str = ""
    ai_timeout_seconds: float = Field(30, gt=0, le=120)
    ai_max_retries: int = Field(1, ge=0, le=3)
    ai_max_output_tokens: int = Field(16000, ge=1000, le=64000)

    @property
    def secret_is_usable(self) -> bool:
        return len(self.ai_service_secret.get_secret_value().encode()) >= MINIMUM_SECRET_BYTES


@lru_cache
def get_settings() -> Settings:
    return Settings()
