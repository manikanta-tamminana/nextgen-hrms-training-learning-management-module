package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiContracts.Meta;
import com.MyNicProject.hrms.ai.tool.ToolDefinition;
import com.MyNicProject.hrms.ai.tool.ToolOutcome;
import com.MyNicProject.hrms.ai.tool.ToolSession;
import com.MyNicProject.hrms.config.AppProperties;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.messages.*;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Claude through the official Anthropic SDK, using a manual tool loop:
 * ask the model, run the tools it requests (with the user's permissions), send
 * the results back, repeat until it answers in words.
 */
@Slf4j
public class AnthropicAiProvider implements AiProvider {

    /** Models that accept server-side refusal fallbacks. */
    private static final Set<String> FALLBACK_MODELS = Set.of(
            "claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5-1", "claude-fable-5-2");
    private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";
    /** Raise this when the instructions in {@link AssistantService} change. */
    private static final String PROMPT_VERSION = "assistant-java-3";

    private final AppProperties.Ai settings;
    private final AnthropicClient client;
    private final JsonMapper json;

    public AnthropicAiProvider(AppProperties.Ai settings, JsonMapper json) {
        this.settings = settings;
        this.json = json;
        var builder = AnthropicOkHttpClient.builder()
                .apiKey(settings.apiKey())
                .timeout(settings.timeout())
                .maxRetries(1);
        if (!settings.baseUrl().isBlank()) {
            builder.baseUrl(settings.baseUrl());
        }
        this.client = builder.build();
    }

    @Override
    public String mode() {
        return "ai";
    }

    @Override
    public String model() {
        return settings.model();
    }

    @Override
    public AiReply reply(String systemPrompt, List<ChatTurn> history, String message, ToolSession tools) {
        MessageCreateParams.Builder request = MessageCreateParams.builder()
                .model(settings.model())
                .maxTokens(settings.maxOutputTokens())
                .system(systemPrompt);
        if (!settings.effort().isBlank()) {
            request.outputConfig(BetaOutputConfig.builder()
                    .effort(BetaOutputConfig.Effort.of(settings.effort().trim().toLowerCase(Locale.ROOT)))
                    .build());
        }
        if (FALLBACK_MODELS.contains(settings.model())) {
            request.addBeta(FALLBACK_BETA).fallbacksDefault();
        }
        tools.definitions().forEach(tool -> request.addTool(toSdkTool(tool)));
        addHistory(request, history);
        request.addUserMessage(message);

        Usage usage = new Usage();
        long deadline = System.nanoTime() + settings.assistantTimeBudget().toNanos();
        try {
            for (int round = 0; round <= settings.maxToolRounds(); round++) {
                Duration remaining = Duration.ofNanos(deadline - System.nanoTime());
                if (remaining.toMillis() < 1000) {
                    throw new AiUnavailableException("the question took longer than the time allowed", null,
                            usage.meta());
                }
                BetaMessage response = client.beta().messages().create(request.build(), RequestOptions.builder()
                        .timeout(remaining.compareTo(settings.timeout()) < 0 ? remaining : settings.timeout())
                        .build());
                usage.add(response);
                BetaStopReason stop = response.stopReason().orElse(null);
                if (BetaStopReason.REFUSAL.equals(stop)) {
                    return answer("I can't help with that request. "
                            + "Try asking about training records or how to use the HRMS.", usage);
                }
                if (!BetaStopReason.TOOL_USE.equals(stop)) {
                    String text = textOf(response);
                    if (BetaStopReason.MAX_TOKENS.equals(stop)) {
                        text = (text + "\n(The answer was cut short.)").trim();
                    }
                    return answer(text.isBlank()
                            ? "I could not produce an answer. Please rephrase the question." : text, usage);
                }
                // The assistant turn goes back unchanged, followed by one message with every result.
                request.addMessage(response);
                request.addUserMessageOfContentBlockParams(runTools(response, tools));
            }
            return answer("That question needed too many steps. Please ask something more specific.", usage);
        } catch (AnthropicServiceException e) {
            // Status only: provider error bodies can echo request content.
            throw new AiUnavailableException("provider returned HTTP " + e.statusCode(), e, usage.meta());
        } catch (AnthropicException e) {
            throw new AiUnavailableException("provider request failed (" + e.getClass().getSimpleName() + ")", e,
                    usage.meta());
        } finally {
            usage.log(tools.user().employeeId());
        }
    }

    private AiReply answer(String text, Usage usage) {
        return new AiReply(text, mode(), usage.meta());
    }

    /** Tokens used to answer one question, across all tool rounds. No message text is logged. */
    private final class Usage {

        private int calls;
        private long input;
        private long output;

        private void add(BetaMessage response) {
            calls++;
            var used = response.usage();
            // Cached input is reported separately; it still counts towards usage.
            input += used.inputTokens()
                    + used.cacheCreationInputTokens().orElse(0L)
                    + used.cacheReadInputTokens().orElse(0L);
            output += used.outputTokens();
        }

        private Meta meta() {
            return calls == 0 ? null : new Meta("anthropic", settings.model(), PROMPT_VERSION, input, output);
        }

        private void log(String employeeId) {
            if (calls > 0) {
                log.info("AI usage for '{}': model {}, {} call(s), input tokens {}, output tokens {}",
                        employeeId, settings.model(), calls, input, output);
            }
        }
    }

    private List<BetaContentBlockParam> runTools(BetaMessage response, ToolSession tools) {
        return response.content().stream()
                .flatMap(block -> block.toolUse().stream())
                .map(call -> {
                    ToolOutcome outcome = tools.call(call.name(), arguments(call));
                    String content = outcome.isError() ? outcome.error() : json.writeValueAsString(outcome.data());
                    return BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder()
                            .toolUseId(call.id())
                            .content(content)
                            .isError(outcome.isError())
                            .build());
                })
                .toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> arguments(BetaToolUseBlock call) {
        Map<String, Object> input = call._input().convert(Map.class);
        return input == null ? Map.of() : input;
    }

    private static BetaTool toSdkTool(ToolDefinition tool) {
        BetaTool.InputSchema.Properties.Builder properties = BetaTool.InputSchema.Properties.builder();
        tool.properties().forEach((name, schema) -> properties.putAdditionalProperty(name, JsonValue.from(schema)));
        return BetaTool.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(BetaTool.InputSchema.builder()
                        .properties(properties.build())
                        .required(tool.required())
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                        .build())
                .build();
    }

    /** The API expects the conversation to open with the user. */
    private static void addHistory(MessageCreateParams.Builder request, List<ChatTurn> history) {
        history.stream()
                .dropWhile(turn -> turn.role() == ChatTurn.Speaker.assistant)
                .forEach(turn -> {
                    if (turn.role() == ChatTurn.Speaker.user) {
                        request.addUserMessage(turn.content());
                    } else {
                        request.addAssistantMessage(turn.content());
                    }
                });
    }

    private static String textOf(BetaMessage response) {
        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(BetaTextBlock::text)
                .collect(Collectors.joining("\n"))
                .trim();
    }
}
