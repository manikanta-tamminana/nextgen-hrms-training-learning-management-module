package com.MyNicProject.hrms.ai.remote;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * What is sent to and received from the AI service. The Python side declares the
 * same shapes; the files in {@code ai-service/contracts} are checked by both.
 * Nothing here identifies an employee: no names, IDs, certificate numbers or remarks.
 */
public final class AiContracts {

    private AiContracts() {
    }

    /** Which model produced an answer and what it used. */
    public record Meta(String provider, String model, String promptVersion, long inputTokens, long outputTokens) {
    }

    public record Closes(String skill, int fromLevel, int toLevel, int points) {
    }

    // ---------------------------------------------------------- recommendation explanations

    public record Gap(String skill, int requiredLevel, int currentLevel, String importance, boolean assessed) {
    }

    public record Course(Long moduleId, String title, String description, List<String> requiresFirst,
                         String readiness, double score, List<Closes> closes) {
    }

    public record ExplainRequest(String jobRole, Double gapScore, List<Gap> gaps, List<Course> courses) {
    }

    public record CourseExplanation(Long moduleId, String explanation) {
    }

    public record ExplainResponse(String summary, List<CourseExplanation> items, Meta meta) {
    }

    // ---------------------------------------------------------- learning roadmaps

    public record Target(String skill, int currentLevel, int requiredLevel, int projectedLevel) {
    }

    public record Step(int order, Long moduleId, String title, String description, List<String> requiresFirst,
                       List<Closes> closes, Double scoreAfter) {
    }

    public record NarrateRequest(String jobRole, Double startScore, Double projectedScore, List<Target> targets,
                                 List<Step> steps, List<String> uncoveredSkills) {
    }

    public record StepGuidance(Long moduleId, String guidance) {
    }

    public record NarrateResponse(String overview, List<StepGuidance> steps, Meta meta) {
    }

    // ---------------------------------------------------------- workforce insights

    /** One calculated figure written as a sentence, with an identifier findings can cite. */
    public record Fact(String id, String statement) {
    }

    public record InterpretRequest(List<Fact> facts) {
    }

    public record Finding(String title, String interpretation, String suggestedAction, List<String> factIds) {
    }

    public record InterpretResponse(List<Finding> findings, Meta meta) {
    }

    // ---------------------------------------------------------- assistant

    public record Message(String role, String content) {
    }

    public record Tool(String name, String description, Map<String, Object> properties, List<String> required) {
    }

    public record ToolResult(String callId, String content, boolean isError) {
    }

    /** @param state the model's own reply blocks, returned to the service exactly as received */
    public record Exchange(List<Map<String, Object>> state, List<ToolResult> results) {
    }

    public record TurnRequest(String userRole, LocalDate today, List<Message> history, String message,
                              List<Tool> tools, List<Exchange> exchanges) {
    }

    public record ToolCall(String id, String name, Map<String, Object> arguments) {
    }

    /** @param type "answer" or "tool_calls" */
    public record TurnResponse(String type, String text, List<ToolCall> calls, List<Map<String, Object>> state,
                               Meta meta) {
    }

    // ---------------------------------------------------------- service state

    /** @param ready false when the service runs without a usable model */
    public record Health(String status, String provider, String model, boolean ready) {
    }

    public record Problem(String title, Integer status, String detail, Meta meta) {
    }
}
