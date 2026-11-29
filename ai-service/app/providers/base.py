"""The only thing the rest of the service knows about a model vendor."""

from typing import Protocol, TypeVar

from app.schemas import Meta, ModelOutput, TurnRequest, TurnResponse

Output = TypeVar("Output", bound=ModelOutput)


class Provider(Protocol):
    name: str
    model: str

    def structured(
        self, system: str, data: str, schema: type[Output], prompt_version: str
    ) -> tuple[Output, Meta]:
        """Returns output matching the schema, or raises ServiceError."""

    def turn(self, system: str, request: TurnRequest, prompt_version: str) -> TurnResponse:
        """One model reply in a conversation that may use tools."""
