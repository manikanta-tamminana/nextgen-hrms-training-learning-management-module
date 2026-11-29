"""The files in contracts/ are the agreement with the Java backend, which checks them too."""

import pytest
from conftest import contract

from app import schemas

CASES = {
    "explain-request": schemas.ExplainRequest,
    "explain-response": schemas.ExplainResponse,
    "narrate-request": schemas.NarrateRequest,
    "narrate-response": schemas.NarrateResponse,
    "interpret-request": schemas.InterpretRequest,
    "interpret-response": schemas.InterpretResponse,
    "turn-request": schemas.TurnRequest,
    "turn-response": schemas.TurnResponse,
}


@pytest.mark.parametrize("name", CASES)
def test_shape_survives_a_round_trip(name):
    wire = contract(name)

    parsed = CASES[name].model_validate(wire)

    assert parsed.model_dump(by_alias=True, mode="json") == wire
