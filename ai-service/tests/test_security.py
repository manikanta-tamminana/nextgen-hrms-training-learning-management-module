import time

import pytest
from conftest import FakeProvider, authorised, contract, token

URL = "/v1/recommendations/explain"
GOOD = {"summary": "One course helps.", "items": [{"moduleId": 3, "explanation": "It raises the level to 3."}]}


def call(client, headers):
    return client.post(URL, json=contract("explain-request"), headers=headers)


def test_accepts_the_backend(client_for):
    assert call(client_for(FakeProvider(GOOD)), authorised()).status_code == 200


@pytest.mark.parametrize(
    "headers",
    [
        {},
        {"Authorization": "Basic abc"},
        {"Authorization": "Bearer not-a-token"},
        {"Authorization": f"Bearer {token(secret='another-secret-of-sufficient-length-123456')}"},
        {"Authorization": f"Bearer {token(aud=['someone-else'])}"},
        {"Authorization": f"Bearer {token(iss='someone-else')}"},
        {"Authorization": f"Bearer {token(exp=int(time.time()) - 60, iat=int(time.time()) - 120)}"},
        {"Authorization": f"Bearer {token(exp=int(time.time()) + 3600)}"},
    ],
    ids=["none", "basic", "garbage", "wrong-secret", "wrong-audience", "wrong-issuer", "expired", "long-lived"],
)
def test_refuses_everyone_else_without_asking_the_model(client_for, headers):
    provider = FakeProvider(GOOD)

    response = call(client_for(provider), headers)

    assert response.status_code == 401
    assert provider.calls == []


def test_refuses_everything_without_a_usable_secret(client_for):
    client = client_for(FakeProvider(GOOD), ai_service_secret="short")

    assert call(client, authorised()).status_code == 503
    assert client.get("/health").json()["ready"] is False


def test_health_is_open_and_says_when_there_is_no_model(client_for):
    assert client_for().get("/health").json() == {"status": "ok", "provider": "none", "model": None, "ready": False}
    assert client_for(ai_service_provider="mock").get("/health").json()["provider"] == "mock"


def test_without_a_model_requests_are_refused_clearly(client_for):
    response = call(client_for(), authorised())

    assert response.status_code == 503
    assert response.json()["detail"] == "No model is configured"


def test_documentation_is_off_unless_enabled(client_for):
    assert client_for().get("/openapi.json").status_code == 404
    assert client_for(ai_service_docs=True).get("/openapi.json").status_code == 200


def test_unknown_fields_are_refused_without_repeating_them(client_for):
    provider = FakeProvider(GOOD)
    body = contract("explain-request") | {"employeeName": "Private Person"}

    response = client_for(provider).post(URL, json=body, headers=authorised())

    assert response.status_code == 422
    assert "employeeName" in response.json()["detail"]
    assert "Private Person" not in response.text
    assert provider.calls == []


def test_oversized_requests_are_refused(client_for):
    response = client_for(FakeProvider(GOOD)).post(URL, content=b"x" * 1_000_001, headers=authorised())

    assert response.status_code == 413


def test_the_request_id_is_kept_when_safe(client_for):
    client = client_for()

    assert client.get("/health", headers={"X-Request-Id": "abc-123"}).headers["x-request-id"] == "abc-123"
    assert client.get("/health", headers={"X-Request-Id": "bad id\\n"}).headers["x-request-id"] != "bad id\\n"


def test_logs_hold_no_request_text(client_for, caplog):
    import logging

    logging.getLogger("ai-service").addHandler(caplog.handler)
    call(client_for(FakeProvider(GOOD)), authorised())

    logged = " ".join(record.getMessage() for record in caplog.records)
    assert URL in logged
    assert "Financial Rules" not in logged
