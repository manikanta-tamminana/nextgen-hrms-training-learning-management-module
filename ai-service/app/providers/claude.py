"""Claude through the official Anthropic SDK."""

import logging

import anthropic
from pydantic import ValidationError

from app.config import Settings
from app.errors import ServiceError
from app.providers.base import Output
from app.schemas import Meta, ToolCall, TurnRequest, TurnResponse

log = logging.getLogger("ai-service.claude")

# Models that accept server-side refusal fallbacks.
FALLBACK_MODELS = frozenset(
    {"claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5-1", "claude-fable-5-2"}
)
FALLBACK_BETA = "server-side-fallback-2026-07-01"
REFUSAL_REPLY = "I can't help with that request. Try asking about training, skills or how to use the HRMS."


class ClaudeProvider:
    name = "claude"

    def __init__(self, settings: Settings):
        self.model = settings.ai_model
        self._effort = settings.ai_effort.strip().lower()
        self._max_tokens = settings.ai_max_output_tokens
        self._client = anthropic.Anthropic(
            api_key=settings.ai_api_key.get_secret_value(),
            base_url=settings.ai_base_url or None,
            timeout=settings.ai_timeout_seconds,
            # The SDK retries connection errors, 408, 409, 429 and server errors with backoff.
            max_retries=settings.ai_max_retries,
        )

    def structured(
        self, system: str, data: str, schema: type[Output], prompt_version: str
    ) -> tuple[Output, Meta]:
        output_config: dict = {
            "format": {"type": "json_schema", "schema": anthropic.transform_schema(schema)}
        }
        if self._effort:
            output_config["effort"] = self._effort
        response = self._create(
            system=system,
            messages=[{"role": "user", "content": f"<data>\n{data}\n</data>"}],
            output_config=output_config,
        )
        meta = self._meta(response, prompt_version)
        if response.stop_reason == "refusal":
            raise ServiceError(502, "The model declined this request", meta)
        if response.stop_reason == "max_tokens":
            raise ServiceError(502, "The model's answer was cut off", meta)
        try:
            return schema.model_validate_json(_text(response)), meta
        except ValidationError:
            raise ServiceError(502, "The model's answer did not match the required format", meta) from None

    def turn(self, system: str, request: TurnRequest, prompt_version: str) -> TurnResponse:
        # The API expects the conversation to open with the user.
        history = list(request.history)
        while history and history[0].role == "assistant":
            history.pop(0)
        messages: list = [{"role": m.role, "content": m.content} for m in history]
        messages.append({"role": "user", "content": request.message})
        for exchange in request.exchanges:
            # The model's own blocks go back unchanged, followed by every result in one message.
            messages.append({"role": "assistant", "content": exchange.state})
            messages.append(
                {
                    "role": "user",
                    "content": [
                        {
                            "type": "tool_result",
                            "tool_use_id": result.call_id,
                            "content": result.content,
                            "is_error": result.is_error,
                        }
                        for result in exchange.results
                    ],
                }
            )
        extra: dict = {}
        if self._effort:
            extra["output_config"] = {"effort": self._effort}
        response = self._create(
            system=system,
            messages=messages,
            tools=[
                {
                    "name": tool.name,
                    "description": tool.description,
                    "input_schema": {
                        "type": "object",
                        "properties": tool.properties,
                        "required": tool.required,
                        "additionalProperties": False,
                    },
                }
                for tool in request.tools
            ],
            **extra,
        )
        meta = self._meta(response, prompt_version)
        if response.stop_reason == "refusal":
            return TurnResponse(type="answer", text=REFUSAL_REPLY, meta=meta)
        if response.stop_reason == "tool_use":
            calls = [
                ToolCall(
                    id=block.id,
                    name=block.name,
                    arguments=block.input if isinstance(block.input, dict) else {},
                )
                for block in response.content
                if block.type == "tool_use"
            ]
            if not calls:
                raise ServiceError(502, "The model asked for a tool but named none", meta)
            state = [block.to_dict(mode="json") for block in response.content]
            return TurnResponse(type="tool_calls", calls=calls, state=state, meta=meta)
        text = _text(response).strip()
        if response.stop_reason == "max_tokens":
            text = f"{text}\n(The answer was cut short.)".strip()
        return TurnResponse(
            type="answer",
            text=text or "I could not produce an answer. Please rephrase the question.",
            meta=meta,
        )

    def _create(self, **request):
        if self.model in FALLBACK_MODELS:
            request["betas"] = [FALLBACK_BETA]
            request["fallbacks"] = "default"
        try:
            return self._client.beta.messages.create(
                model=self.model, max_tokens=self._max_tokens, **request
            )
        # Only status codes are logged: provider error bodies can echo request content.
        except anthropic.APITimeoutError:
            raise ServiceError(504, "The model did not answer in time") from None
        except anthropic.APIConnectionError:
            raise ServiceError(502, "The model provider could not be reached") from None
        except anthropic.APIStatusError as error:
            log.warning("provider returned HTTP %s", error.status_code)
            busy = error.status_code in (429, 529)
            raise ServiceError(
                503 if busy else 502,
                "The model provider is busy" if busy else f"The model provider returned HTTP {error.status_code}",
            ) from None
        except anthropic.AnthropicError as error:
            log.warning("provider request failed: %s", type(error).__name__)
            raise ServiceError(502, "The model request failed") from None

    def _meta(self, response, prompt_version: str) -> Meta:
        usage = response.usage
        # Cached input is reported separately; it still counts towards usage.
        input_tokens = (
            usage.input_tokens
            + (usage.cache_creation_input_tokens or 0)
            + (usage.cache_read_input_tokens or 0)
        )
        return Meta(
            provider=self.name,
            model=response.model,
            prompt_version=prompt_version,
            input_tokens=input_tokens,
            output_tokens=usage.output_tokens,
        )


def _text(response) -> str:
    return "\n".join(block.text for block in response.content if block.type == "text")
