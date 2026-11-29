"""Failures that are safe to report to the backend."""

from app.schemas import Meta


class ServiceError(Exception):
    """A problem with a short, safe message.

    Messages never contain request content or provider error bodies.
    """

    def __init__(self, status: int, detail: str, meta: Meta | None = None):
        super().__init__(detail)
        self.status = status
        self.detail = detail
        self.meta = meta
