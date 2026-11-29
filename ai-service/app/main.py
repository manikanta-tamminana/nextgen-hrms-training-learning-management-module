"""The HTTP interface. It stores nothing and never calls the backend."""

import logging
import re
import time
import uuid
from contextvars import ContextVar

from fastapi import Depends, FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app import features
from app.config import Settings, get_settings
from app.errors import ServiceError
from app.providers import build_provider
from app.providers.base import Provider
from app.schemas import (
    ExplainRequest,
    ExplainResponse,
    Health,
    InterpretRequest,
    InterpretResponse,
    NarrateRequest,
    NarrateResponse,
    TurnRequest,
    TurnResponse,
)
from app.security import require_backend

MAX_BODY_BYTES = 1_000_000
_REQUEST_ID = re.compile(r"^[A-Za-z0-9-]{1,64}$")
request_id: ContextVar[str] = ContextVar("request_id", default="-")

log = logging.getLogger("ai-service")


class _RequestIdFilter(logging.Filter):
    def filter(self, record: logging.LogRecord) -> bool:
        record.request_id = request_id.get()
        return True


def _configure_logging() -> None:
    if log.handlers:
        return
    handler = logging.StreamHandler()
    handler.setFormatter(
        logging.Formatter("%(asctime)s %(levelname)s [%(request_id)s] %(name)s: %(message)s")
    )
    handler.addFilter(_RequestIdFilter())
    log.addHandler(handler)
    log.setLevel(logging.INFO)


def create_app(settings: Settings | None = None, provider: Provider | None = None) -> FastAPI:
    """`settings` and `provider` are given by tests; otherwise the environment decides."""
    settings = settings or get_settings()
    provider = provider or build_provider(settings)
    _configure_logging()

    docs = settings.ai_service_docs
    app = FastAPI(
        title="NextGen HRMS – Training and Learning Management Module: AI service",
        version="1.0.0",
        docs_url="/docs" if docs else None,
        redoc_url=None,
        openapi_url="/openapi.json" if docs else None,
    )
    app.dependency_overrides[get_settings] = lambda: settings
    app.state.provider = provider

    if not settings.secret_is_usable:
        log.warning("AI_SERVICE_SECRET is missing or shorter than 32 bytes: every request will be refused")
    log.info("provider: %s", f"{provider.name} ({provider.model})" if provider else "none")

    @app.middleware("http")
    async def trace(request: Request, call_next):
        supplied = request.headers.get("x-request-id", "")
        current = supplied if _REQUEST_ID.match(supplied) else uuid.uuid4().hex[:8]
        token = request_id.set(current)
        started = time.perf_counter()
        try:
            length = request.headers.get("content-length")
            if request.method == "POST" and (length is None or not length.isdigit() or int(length) > MAX_BODY_BYTES):
                response = _problem(413, "The request is too large or has no length")
            else:
                response = await call_next(request)
            response.headers["X-Request-Id"] = current
            # Paths and status only. Request and answer text is never logged.
            log.info(
                "%s %s -> %s (%d ms)",
                request.method,
                request.url.path,
                response.status_code,
                (time.perf_counter() - started) * 1000,
            )
            return response
        finally:
            request_id.reset(token)

    @app.exception_handler(ServiceError)
    async def service_error(_: Request, error: ServiceError):
        return _problem(error.status, error.detail, error.meta)

    @app.exception_handler(RequestValidationError)
    async def invalid_request(_: Request, error: RequestValidationError):
        # Field names only: the rejected values are not repeated.
        fields = sorted({".".join(str(part) for part in item["loc"][1:]) for item in error.errors()})
        return _problem(422, "Invalid request: " + ", ".join(fields)[:300])

    @app.exception_handler(Exception)
    async def unexpected(_: Request, error: Exception):
        log.error("unexpected failure: %s", type(error).__name__)
        return _problem(500, "The AI service failed")

    def model() -> Provider:
        if app.state.provider is None:
            raise ServiceError(503, "No model is configured")
        return app.state.provider

    guarded = [Depends(require_backend)]

    @app.get("/health", response_model=Health)
    def health() -> Health:
        current: Provider | None = app.state.provider
        return Health(
            status="ok",
            provider=current.name if current else "none",
            model=current.model if current else None,
            ready=current is not None and settings.secret_is_usable,
        )

    # Plain functions: FastAPI runs them in a thread pool, so a slow model blocks no one else.
    @app.post("/v1/recommendations/explain", response_model=ExplainResponse, dependencies=guarded)
    def explain(body: ExplainRequest) -> ExplainResponse:
        return features.explain(model(), body)

    @app.post("/v1/roadmaps/narrate", response_model=NarrateResponse, dependencies=guarded)
    def narrate(body: NarrateRequest) -> NarrateResponse:
        return features.narrate(model(), body)

    @app.post("/v1/insights/interpret", response_model=InterpretResponse, dependencies=guarded)
    def interpret(body: InterpretRequest) -> InterpretResponse:
        return features.interpret(model(), body)

    @app.post("/v1/assistant/turn", response_model=TurnResponse, dependencies=guarded)
    def turn(body: TurnRequest) -> TurnResponse:
        return features.assistant_turn(model(), body)

    return app


def _problem(status: int, detail: str, meta=None) -> JSONResponse:
    body = {"title": "AI service error", "status": status, "detail": detail}
    if meta is not None:
        body["meta"] = meta.model_dump(by_alias=True)
    return JSONResponse(body, status_code=status, media_type="application/problem+json")
