package com.MyNicProject.hrms.ai.remote;

import com.MyNicProject.hrms.ai.AiProvider;
import com.MyNicProject.hrms.ai.AiReply;
import com.MyNicProject.hrms.ai.AiUnavailableException;
import com.MyNicProject.hrms.ai.ChatTurn;
import com.MyNicProject.hrms.ai.remote.AiContracts.*;
import com.MyNicProject.hrms.ai.tool.ToolOutcome;
import com.MyNicProject.hrms.ai.tool.ToolSession;
import com.MyNicProject.hrms.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The assistant through the AI service. The service asks the model; this class
 * runs whatever tools the model requests, here, with the signed-in user's
 * permissions. The service never reads HRMS data itself.
 */
@Component
@RequiredArgsConstructor
public class RemoteAiProvider implements AiProvider {

    private final AiServiceClient client;
    private final AppProperties properties;
    private final JsonMapper json;
    private final Clock clock;

    @Override
    public String mode() {
        return client.health().filter(Health::ready)
                .map(health -> "mock".equals(health.provider()) ? "mock" : "ai")
                .orElse("offline");
    }

    @Override
    public String model() {
        return client.health().filter(Health::ready).map(Health::model).orElse(null);
    }

    /** The AI service owns the instructions, so {@code systemPrompt} is not sent. */
    @Override
    public AiReply reply(String systemPrompt, List<ChatTurn> history, String message, ToolSession tools) {
        List<Message> earlier = history.stream()
                .map(turn -> new Message(turn.role().name(), turn.content()))
                .toList();
        List<Tool> definitions = tools.definitions().stream()
                .map(t -> new Tool(t.name(), t.description(), t.properties(), t.required()))
                .toList();
        List<Exchange> exchanges = new ArrayList<>();
        String role = tools.user().isAdmin() ? "OFFICER" : "EMPLOYEE";
        Instant deadline = clock.instant().plus(properties.ai().assistantTimeBudget());
        Meta total = null;

        for (int round = 0; round <= properties.ai().maxToolRounds(); round++) {
            Duration remaining = Duration.between(clock.instant(), deadline);
            if (remaining.toMillis() < 1000) {
                throw new AiUnavailableException("The question took longer than the time allowed", null, total);
            }
            Duration timeout = remaining.compareTo(properties.ai().serviceTimeout()) < 0
                    ? remaining : properties.ai().serviceTimeout();
            TurnResponse turn;
            try {
                turn = client.post("/v1/assistant/turn", new TurnRequest(role, LocalDate.now(clock), earlier,
                        message, definitions, exchanges), TurnResponse.class, timeout);
            } catch (AiUnavailableException e) {
                throw new AiUnavailableException(e.getMessage(), e, add(total, e.usage()));
            }
            total = add(total, turn.meta());
            if (!"tool_calls".equals(turn.type())) {
                if (turn.text() == null || turn.text().isBlank()) {
                    throw new AiUnavailableException("The AI service sent an empty answer", null, total);
                }
                return new AiReply(turn.text(), total != null && "mock".equals(total.provider()) ? "mock" : "ai",
                        total);
            }
            if (turn.calls() == null || turn.calls().isEmpty() || turn.state() == null) {
                throw new AiUnavailableException("The AI service sent an incomplete tool request", null, total);
            }
            List<ToolResult> results = turn.calls().stream().map(call -> {
                ToolOutcome outcome = tools.call(call.name(),
                        call.arguments() == null ? java.util.Map.of() : call.arguments());
                return new ToolResult(call.id(),
                        outcome.isError() ? outcome.error() : json.writeValueAsString(outcome.data()),
                        outcome.isError());
            }).toList();
            exchanges.add(new Exchange(turn.state(), results));
        }
        return new AiReply("That question needed too many steps. Please ask something more specific.", "ai", total);
    }

    private static Meta add(Meta total, Meta next) {
        if (next == null) {
            return total;
        }
        if (total == null) {
            return next;
        }
        return new Meta(next.provider(), next.model(), next.promptVersion(),
                total.inputTokens() + next.inputTokens(), total.outputTokens() + next.outputTokens());
    }
}
