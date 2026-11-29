"""Accepts only short-lived tokens signed by the backend."""

import jwt
from fastapi import Depends, Header

from app.config import Settings, get_settings
from app.errors import ServiceError

AUDIENCE = "ai-service"
ISSUER = "nextgen-hrms"
MAX_LIFETIME_SECONDS = 120


def require_backend(
    authorization: str | None = Header(default=None),
    settings: Settings = Depends(get_settings),
) -> None:
    if not settings.secret_is_usable:
        # Fails closed: an unconfigured service answers nobody.
        raise ServiceError(503, "The service has no usable AI_SERVICE_SECRET")
    scheme, _, token = (authorization or "").partition(" ")
    if scheme.lower() != "bearer" or not token:
        raise ServiceError(401, "A service token is required")
    try:
        claims = jwt.decode(
            token,
            settings.ai_service_secret.get_secret_value(),
            algorithms=["HS256"],
            audience=AUDIENCE,
            issuer=ISSUER,
            options={"require": ["exp", "iat", "aud", "iss"]},
            leeway=10,
        )
    except jwt.PyJWTError:
        raise ServiceError(401, "The service token is not valid") from None
    if claims["exp"] - claims["iat"] > MAX_LIFETIME_SECONDS:
        raise ServiceError(401, "The service token lives too long")
