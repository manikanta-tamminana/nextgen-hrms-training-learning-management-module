"""A fixed-answer stand-in for development and integration tests.

It is NOT artificial intelligence. Every answer says so, and the backend labels
text from it as MOCK.
"""

import json

from app.providers.base import Output
from app.schemas import (
    Explanations,
    Findings,
    Guidance,
    Meta,
    ToolCall,
    TurnRequest,
    TurnResponse,
)

LABEL = "Test text from the mock provider, not AI."


class MockProvider:
    name = "mock"
    model = "mock-1"

    def structured(
        self, system: str, data: str, schema: type[Output], prompt_version: str
    ) -> tuple[Output, Meta]:
        supplied = json.loads(data)
        if schema is Explanations:
            value = {
                "summary": LABEL,
                "items": [
                    {"moduleId": c["moduleId"], "explanation": f"{LABEL} About the course {c['title']}."}
                    for c in supplied["courses"]
                ],
            }
        elif schema is Guidance:
            value = {
                "overview": LABEL,
                "steps": [
                    {"moduleId": s["moduleId"], "guidance": f"{LABEL} About the course {s['title']}."}
                    for s in supplied["steps"]
                ],
            }
        elif schema is Findings:
            first = supplied["facts"][0]["id"]
            value = {
                "findings": [
                    {
                        "title": "Mock finding",
                        "interpretation": LABEL,
                        "suggestedAction": "Configure a real model to get an interpretation.",
                        "factIds": [first],
                    }
                ]
            }
        else:  # pragma: no cover - every schema the service uses is handled above
            raise AssertionError(schema)
        return schema.model_validate(value), self._meta(prompt_version)

    def turn(self, system: str, request: TurnRequest, prompt_version: str) -> TurnResponse:
        offered = {tool.name for tool in request.tools}
        if not request.exchanges and "gap" in request.message.lower() and "get_skill_gaps" in offered:
            return TurnResponse(
                type="tool_calls",
                calls=[ToolCall(id="mock-call-1", name="get_skill_gaps", arguments={})],
                state=[{"type": "tool_use", "id": "mock-call-1", "name": "get_skill_gaps", "input": {}}],
                meta=self._meta(prompt_version),
            )
        used = sum(len(exchange.results) for exchange in request.exchanges)
        return TurnResponse(
            type="answer",
            text=f"{LABEL} Tool results received: {used}.",
            meta=self._meta(prompt_version),
        )

    def _meta(self, prompt_version: str) -> Meta:
        return Meta(provider=self.name, model=self.model, prompt_version=prompt_version)
