"""The contract with the backend, and the shapes a model must return.

Field names are camelCase on the wire to match the Java records. Requests refuse
unknown fields, so an accidental extra field (such as a name) is caught.
"""

from datetime import date
from typing import Annotated, Any, Literal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

Level = Annotated[int, Field(ge=0, le=5)]
ShortText = Annotated[str, Field(max_length=300)]
LongText = Annotated[str, Field(max_length=4000)]


class Wire(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, extra="forbid")


class Meta(Wire):
    provider: str
    model: str
    prompt_version: str
    input_tokens: int = 0
    output_tokens: int = 0


class Closes(Wire):
    skill: ShortText
    from_level: Level
    to_level: Level
    points: int = Field(ge=0)


# ---------------------------------------------------------------- explanations


class Gap(Wire):
    skill: ShortText
    required_level: Level
    current_level: Level
    importance: ShortText
    assessed: bool


class Course(Wire):
    module_id: int
    title: ShortText
    description: LongText | None = None
    requires_first: list[ShortText] = Field(max_length=20)
    readiness: ShortText
    score: float = Field(ge=0, le=100)
    closes: list[Closes] = Field(max_length=50)


class ExplainRequest(Wire):
    job_role: ShortText | None = None
    gap_score: float | None = Field(default=None, ge=0, le=100)
    gaps: list[Gap] = Field(max_length=100)
    courses: list[Course] = Field(min_length=1, max_length=10)


class CourseExplanation(Wire):
    module_id: int
    explanation: str


class ExplainResponse(Wire):
    summary: str | None = None
    items: list[CourseExplanation]
    meta: Meta


# ---------------------------------------------------------------- roadmaps


class Target(Wire):
    skill: ShortText
    current_level: Level
    required_level: Level
    projected_level: Level


class Step(Wire):
    order: int = Field(ge=1)
    module_id: int
    title: ShortText
    description: LongText | None = None
    requires_first: list[ShortText] = Field(max_length=20)
    closes: list[Closes] = Field(max_length=50)
    score_after: float | None = Field(default=None, ge=0, le=100)


class NarrateRequest(Wire):
    job_role: ShortText | None = None
    start_score: float | None = Field(default=None, ge=0, le=100)
    projected_score: float | None = Field(default=None, ge=0, le=100)
    targets: list[Target] = Field(max_length=100)
    steps: list[Step] = Field(min_length=1, max_length=12)
    uncovered_skills: list[ShortText] = Field(max_length=100)


class StepGuidance(Wire):
    module_id: int
    guidance: str


class NarrateResponse(Wire):
    overview: str | None = None
    steps: list[StepGuidance]
    meta: Meta


# ---------------------------------------------------------------- insights


class Fact(Wire):
    id: Annotated[str, Field(min_length=1, max_length=60)]
    statement: Annotated[str, Field(min_length=1, max_length=600)]


class InterpretRequest(Wire):
    facts: list[Fact] = Field(min_length=1, max_length=60)


class Finding(Wire):
    title: str
    interpretation: str
    suggested_action: str
    fact_ids: list[str]


class InterpretResponse(Wire):
    findings: list[Finding]
    meta: Meta


# ---------------------------------------------------------------- assistant


class Message(Wire):
    role: Literal["user", "assistant"]
    content: Annotated[str, Field(min_length=1, max_length=4000)]


class Tool(Wire):
    name: Annotated[str, Field(pattern=r"^[a-zA-Z0-9_-]{1,64}$")]
    description: LongText
    properties: dict[str, Any]
    required: list[str]


class ToolResult(Wire):
    call_id: ShortText
    content: Annotated[str, Field(max_length=100_000)]
    is_error: bool


class Exchange(Wire):
    # The model's own reply blocks, exactly as this service returned them.
    state: list[dict[str, Any]] = Field(min_length=1, max_length=64)
    results: list[ToolResult] = Field(min_length=1, max_length=32)


class TurnRequest(Wire):
    user_role: Literal["EMPLOYEE", "OFFICER"]
    today: date
    history: list[Message] = Field(max_length=20)
    message: Annotated[str, Field(min_length=1, max_length=2000)]
    tools: list[Tool] = Field(max_length=40)
    exchanges: list[Exchange] = Field(max_length=10)


class ToolCall(Wire):
    id: str
    name: str
    arguments: dict[str, Any]


class TurnResponse(Wire):
    type: Literal["answer", "tool_calls"]
    text: str | None = None
    calls: list[ToolCall] = Field(default_factory=list)
    state: list[dict[str, Any]] = Field(default_factory=list)
    meta: Meta


class Health(Wire):
    status: str
    provider: str
    model: str | None
    ready: bool


# ---------------------------------------------------------------- model output
# What the model is asked to produce. Nothing here is trusted until checked.


class ModelOutput(BaseModel):
    model_config = ConfigDict(extra="forbid")


class ExplainedCourse(ModelOutput):
    moduleId: int
    explanation: str


class Explanations(ModelOutput):
    summary: str
    items: list[ExplainedCourse]


class GuidedStep(ModelOutput):
    moduleId: int
    guidance: str


class Guidance(ModelOutput):
    overview: str
    steps: list[GuidedStep]


class DraftFinding(ModelOutput):
    title: str
    interpretation: str
    suggestedAction: str
    factIds: list[str]


class Findings(ModelOutput):
    findings: list[DraftFinding]
