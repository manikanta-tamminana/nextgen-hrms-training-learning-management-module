import json
import time
from pathlib import Path

import jwt
import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app
from app.schemas import Meta

SECRET = "test-only-service-secret-0123456789-abcdefghij"
CONTRACTS = Path(__file__).parent.parent / "contracts"


def contract(name: str) -> dict:
    return json.loads((CONTRACTS / f"{name}.json").read_text())


def settings(**overrides) -> Settings:
    values = {"ai_service_secret": SECRET, "ai_service_provider": "none", "ai_api_key": ""}
    return Settings(**(values | overrides))


def token(secret: str = SECRET, **claims) -> str:
    now = int(time.time())
    payload = {"iss": "nextgen-hrms", "aud": ["ai-service"], "iat": now, "exp": now + 60} | claims
    return jwt.encode(payload, secret, algorithm="HS256")


def authorised() -> dict:
    return {"Authorization": f"Bearer {token()}"}


class FakeProvider:
    """A model that says whatever the test wants, to check what happens to bad answers."""

    name = "claude"
    model = "fake-model"

    def __init__(self, output=None, error=None):
        self.output = output
        self.error = error
        self.calls = []

    def structured(self, system, data, schema, prompt_version):
        self.calls.append({"system": system, "data": data})
        if self.error:
            raise self.error
        meta = Meta(provider=self.name, model=self.model, prompt_version=prompt_version, input_tokens=11, output_tokens=7)
        return schema.model_validate(self.output), meta

    def turn(self, system, request, prompt_version):  # pragma: no cover - not used with this fake
        raise NotImplementedError


@pytest.fixture
def client_for():
    def build(provider=None, **overrides) -> TestClient:
        return TestClient(create_app(settings(**overrides), provider), raise_server_exceptions=False)

    return build
