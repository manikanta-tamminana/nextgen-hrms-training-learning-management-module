"""The real SDK against a local stand-in for the Claude API. No live model is called."""

import json
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import pytest
from conftest import SECRET, authorised, contract
from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app


class Stub:
    def __init__(self):
        self.replies = []
        self.received = []

        stub = self

        class Handler(BaseHTTPRequestHandler):
            def do_POST(self):
                body = self.rfile.read(int(self.headers["content-length"])).decode()
                stub.received.append({"path": self.path, "headers": {k.lower(): v for k, v in self.headers.items()}, "body": json.loads(body)})
                status, reply, delay = stub.replies.pop(0)
                time.sleep(delay)
                data = json.dumps(reply).encode()
                try:
                    self.send_response(status)
                    self.send_header("content-type", "application/json")
                    self.send_header("content-length", str(len(data)))
                    self.end_headers()
                    self.wfile.write(data)
                except (BrokenPipeError, ConnectionResetError):
                    pass  # the client gave up, as the timeout test intends

            def log_message(self, *args):
                pass

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def add(self, reply, status=200, delay=0.0):
        self.replies.append((status, reply, delay))


def message(content, stop_reason="end_turn"):
    return {
        "id": "msg_1",
        "type": "message",
        "role": "assistant",
        "model": "claude-opus-5-5",
        "content": content,
        "stop_reason": stop_reason,
        "stop_sequence": None,
        "usage": {"input_tokens": 100, "output_tokens": 40, "cache_read_input_tokens": 5},
    }


def text(value):
    return [{"type": "text", "text": value}]


@pytest.fixture
def stub():
    server = Stub()
    yield server
    server.server.shutdown()


@pytest.fixture
def client(stub):
    settings = Settings(
        ai_service_secret=SECRET,
        ai_service_provider="claude",
        ai_api_key="test-key-not-real",
        ai_base_url=f"http://127.0.0.1:{stub.server.server_address[1]}",
        ai_timeout_seconds=1,
        ai_max_retries=0,
    )
    return TestClient(create_app(settings))


def explain(client):
    return client.post("/v1/recommendations/explain", json=contract("explain-request"), headers=authorised())


GOOD = json.dumps({"summary": "One course helps.", "items": [{"moduleId": 3, "explanation": "Reaches level 3."}]})


def test_asks_for_structured_output_with_the_configured_model(stub, client):
    stub.add(message(text(GOOD)))

    response = explain(client)

    assert response.status_code == 200
    assert response.json()["meta"] == {
        "provider": "claude",
        "model": "claude-opus-5-5",
        "promptVersion": "explain-v1",
        "inputTokens": 105,
        "outputTokens": 40,
    }
    sent = stub.received[0]
    assert sent["path"].startswith("/v1/messages")
    assert sent["body"]["model"] == "claude-opus-5-5"
    assert sent["body"]["fallbacks"] == "default"
    assert sent["body"]["output_config"]["effort"] == "medium"
    assert sent["body"]["output_config"]["format"]["type"] == "json_schema"
    assert "server-side-fallback-2026-07-01" in sent["headers"].get("anthropic-beta", "")
    # The SDK version decides which header carries the key; either way it must be the configured one.
    keys = {sent["headers"].get("x-api-key"), sent["headers"].get("authorization")}
    assert keys & {"test-key-not-real", "Bearer test-key-not-real"}
    assert sent["body"]["messages"][0]["content"].startswith("<data>")


@pytest.mark.parametrize(
    ("reply", "detail"),
    [
        (message(text("{"), "max_tokens"), "cut off"),
        (message([], "refusal"), "declined"),
        (message(text("not json")), "required format"),
        (message(text('{"summary": "x"}')), "required format"),
    ],
)
def test_unusable_answers_fail_and_still_report_usage(stub, client, reply, detail):
    stub.add(reply)

    response = explain(client)

    assert response.status_code == 502
    assert detail in response.json()["detail"]
    assert response.json()["meta"]["outputTokens"] == 40


@pytest.mark.parametrize(("status", "expected"), [(401, 502), (500, 502), (429, 503), (529, 503)])
def test_provider_errors_do_not_leak_their_bodies(stub, client, status, expected):
    stub.add({"type": "error", "error": {"type": "x", "message": "echo of private content"}}, status=status)

    response = explain(client)

    assert response.status_code == expected
    assert "private" not in response.text
    assert "test-key" not in response.text


def test_a_slow_model_times_out(stub, client):
    stub.add(message(text(GOOD)), delay=2.0)

    started = time.monotonic()
    response = explain(client)

    assert response.status_code == 504
    assert time.monotonic() - started < 1.9


def test_a_tool_request_is_returned_and_the_reply_blocks_go_back_unchanged(stub, client):
    blocks = [
        {"type": "thinking", "thinking": "", "signature": "sig-123"},
        {"type": "tool_use", "id": "toolu_1", "name": "get_skill_gaps", "input": {}},
    ]
    stub.add(message(blocks, "tool_use"))
    request = contract("turn-request") | {"exchanges": []}

    first = client.post("/v1/assistant/turn", json=request, headers=authorised()).json()

    assert first["type"] == "tool_calls"
    assert first["calls"] == [{"id": "toolu_1", "name": "get_skill_gaps", "arguments": {}}]
    assert "reporting officer" not in stub.received[0]["body"]["system"]
    assert "an employee who may see only their own information" in stub.received[0]["body"]["system"]
    assert stub.received[0]["body"]["tools"][0]["input_schema"]["additionalProperties"] is False

    stub.add(message(text("Your largest gap is Financial Rules.")))
    request["exchanges"] = [
        {"state": first["state"], "results": [{"callId": "toolu_1", "content": '{"x":1}', "isError": False}]}
    ]
    second = client.post("/v1/assistant/turn", json=request, headers=authorised()).json()

    assert second == {
        "type": "answer",
        "text": "Your largest gap is Financial Rules.",
        "calls": [],
        "state": [],
        "meta": second["meta"],
    }
    messages = stub.received[1]["body"]["messages"]
    assert messages[-2] == {"role": "assistant", "content": blocks}
    assert messages[-1]["content"][0]["tool_use_id"] == "toolu_1"


def test_a_refused_chat_question_gets_a_polite_answer(stub, client):
    stub.add(message([], "refusal"))

    response = client.post(
        "/v1/assistant/turn", json=contract("turn-request") | {"exchanges": []}, headers=authorised()
    )

    assert response.json()["text"].startswith("I can't help with that")
