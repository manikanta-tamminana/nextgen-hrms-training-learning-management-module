"""What the service does: build the prompt, ask the provider, check the answer."""

from functools import lru_cache
from pathlib import Path

from app import grounding
from app.errors import ServiceError
from app.providers.base import Provider
from app.schemas import (
    CourseExplanation,
    ExplainRequest,
    ExplainResponse,
    Explanations,
    Finding,
    Findings,
    Guidance,
    InterpretRequest,
    InterpretResponse,
    NarrateRequest,
    NarrateResponse,
    StepGuidance,
    TurnRequest,
    TurnResponse,
)

PROMPTS = Path(__file__).parent / "prompts"
# The version is saved with every answer. Add a new file rather than editing an old one.
EXPLAIN, ROADMAP, INSIGHTS, ASSISTANT = "explain-v1", "roadmap-v1", "insights-v1", "assistant-v1"

MAX_TEXT = 1200
MAX_FINDINGS = 8


@lru_cache
def prompt(version: str) -> str:
    return (PROMPTS / f"{version.replace('-', '_')}.md").read_text(encoding="utf-8")


def explain(provider: Provider, request: ExplainRequest) -> ExplainResponse:
    data = request.model_dump_json(by_alias=True)
    output, meta = provider.structured(prompt(EXPLAIN), data, Explanations, EXPLAIN)
    allowed = grounding.numbers_in(data)
    offered = {course.module_id for course in request.courses}
    items: dict[int, CourseExplanation] = {}
    for item in output.items:
        if item.moduleId in offered and grounding.accepts(item.explanation, allowed, MAX_TEXT):
            items.setdefault(
                item.moduleId, CourseExplanation(module_id=item.moduleId, explanation=item.explanation)
            )
    if not items:
        raise ServiceError(502, "No explanation passed the grounding checks", meta)
    summary = output.summary if grounding.accepts(output.summary, allowed, MAX_TEXT) else None
    return ExplainResponse(summary=summary, items=list(items.values()), meta=meta)


def narrate(provider: Provider, request: NarrateRequest) -> NarrateResponse:
    data = request.model_dump_json(by_alias=True)
    output, meta = provider.structured(prompt(ROADMAP), data, Guidance, ROADMAP)
    allowed = grounding.numbers_in(data)
    planned = {step.module_id for step in request.steps}
    steps: dict[int, StepGuidance] = {}
    for step in output.steps:
        if step.moduleId in planned and grounding.accepts(step.guidance, allowed, MAX_TEXT):
            steps.setdefault(step.moduleId, StepGuidance(module_id=step.moduleId, guidance=step.guidance))
    if not steps:
        raise ServiceError(502, "No guidance passed the grounding checks", meta)
    overview = output.overview if grounding.accepts(output.overview, allowed, MAX_TEXT) else None
    return NarrateResponse(overview=overview, steps=list(steps.values()), meta=meta)


def interpret(provider: Provider, request: InterpretRequest) -> InterpretResponse:
    data = request.model_dump_json(by_alias=True)
    output, meta = provider.structured(prompt(INSIGHTS), data, Findings, INSIGHTS)
    facts = {fact.id: fact.statement for fact in request.facts}
    findings = []
    for draft in output.findings:
        if not draft.factIds or not set(draft.factIds) <= facts.keys():
            continue
        # Only figures from the facts this finding cites.
        allowed = grounding.numbers_in(" ".join(facts[i] for i in draft.factIds))
        if (
            grounding.accepts(draft.title, allowed, 200)
            and grounding.accepts(draft.interpretation, allowed, 1500)
            and grounding.accepts(draft.suggestedAction, allowed, 1000)
        ):
            findings.append(
                Finding(
                    title=draft.title,
                    interpretation=draft.interpretation,
                    suggested_action=draft.suggestedAction,
                    fact_ids=draft.factIds,
                )
            )
    if not findings:
        raise ServiceError(502, "No finding passed the grounding checks", meta)
    return InterpretResponse(findings=findings[:MAX_FINDINGS], meta=meta)


def assistant_turn(provider: Provider, request: TurnRequest) -> TurnResponse:
    role = (
        "a reporting officer who may see information about all employees"
        if request.user_role == "OFFICER"
        else "an employee who may see only their own information"
    )
    system = prompt(ASSISTANT).format(today=request.today.isoformat(), role_description=role)
    return provider.turn(system, request, ASSISTANT)
