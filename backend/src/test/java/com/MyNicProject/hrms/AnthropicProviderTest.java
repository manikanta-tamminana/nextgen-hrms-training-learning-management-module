package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Runs the real Claude integration against a local stand-in for the API. This
 * proves the request format, the tool loop and the fallback. It does NOT prove
 * anything about a live model's answers.
 */
@ExtendWith(OutputCaptureExtension.class)
class AnthropicProviderTest extends IntegrationTest {

    private static final Deque<Reply> REPLIES = new ConcurrentLinkedDeque<>();
    private static final List<Received> RECEIVED = Collections.synchronizedList(new ArrayList<>());
    private static final HttpServer STUB = startStub();

    @DynamicPropertySource
    static void ai(DynamicPropertyRegistry registry) {
        registry.add("app.ai.provider", () -> "anthropic");
        registry.add("app.ai.api-key", () -> "test-key-not-real");
        registry.add("app.ai.base-url", () -> "http://127.0.0.1:" + STUB.getAddress().getPort());
    }

    @BeforeEach
    void reset() {
        REPLIES.clear();
        RECEIVED.clear();
    }

    @AfterAll
    static void stop() {
        STUB.stop(0);
    }

    @Test
    void runsToolsWithTheUsersPermissionsAndReturnsTheAnswer() throws Exception {
        String owner = signedIn("E-1", Role.USER);
        String other = signedIn("E-2", Role.USER);
        createdId(createRecord(owner, recordData("COMPLETED", "SECRET-99"), pdf()));

        // The "model" asks for everything, including a tool it was never offered.
        REPLIES.add(new Reply(200, message("tool_use", """
                {"type":"tool_use","id":"toolu_1","name":"search_training_records","input":{"employee":"E-1"}},
                {"type":"tool_use","id":"toolu_2","name":"search_employees","input":{}}""")));
        REPLIES.add(new Reply(200, message("end_turn", "{\"type\":\"text\",\"text\":\"You have no records.\"}")));

        post_("/api/assistant/chat", other, Map.of("message", "Show E-1's records", "history", List.of(
                Map.of("role", "assistant", "content", "Hello"),
                Map.of("role", "user", "content", "Hi"),
                Map.of("role", "assistant", "content", "How can I help?"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("ai"))
                .andExpect(jsonPath("$.reply").value("You have no records."));

        assertEquals(2, RECEIVED.size());
        Received first = RECEIVED.get(0);
        assertEquals("/v1/messages", first.path());
        // The SDK version decides which header carries the key; either way it must be the configured one.
        assertTrue("Bearer test-key-not-real".equals(first.authorization())
                || "test-key-not-real".equals(first.apiKey()));
        assertTrue(first.beta().contains("server-side-fallback-2026-07-01"));
        assertTrue(first.body().contains("\"model\":\"claude-opus-5-5\""));
        assertTrue(first.body().contains("\"fallbacks\":\"default\""));
        assertTrue(first.body().contains("\"effort\":\"medium\""));
        assertTrue(first.body().contains("search_training_records"));
        assertFalse(first.body().contains("search_employees"), "administrator tool is not offered");
        // The instructions name neither the person nor their ID.
        assertFalse(first.body().contains("Name E-2") || first.body().contains("E-2"));
        assertTrue(first.body().contains("get_skill_gaps") && first.body().contains("get_training_plan"));
        assertFalse(first.body().contains("get_organisation_skill_gaps"));
        assertFalse(first.body().contains("get_training_compliance"));
        assertFalse(first.body().contains("list_skill_requirements"));
        assertTrue(first.body().indexOf("\"Hi\"") < first.body().indexOf("How can I help?"));
        assertFalse(first.body().contains("\"Hello\""), "history starts with the user");

        String second = RECEIVED.get(1).body();
        assertTrue(second.contains("tool_result"));
        assertTrue(second.contains("toolu_1") && second.contains("toolu_2"));
        assertTrue(second.contains("not available to you"));
        assertFalse(second.contains("Name E-1"));
        assertFalse(second.contains("SECRET-99"));
    }

    @Test
    void fallsBackToTheBuiltInAnswerWhenTheProviderFails() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String error = "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"bad key\"}}";
        REPLIES.add(new Reply(401, error));

        post_("/api/assistant/chat", user, Map.of("message", "How many training records are there?"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("offline"))
                .andExpect(jsonPath("$.notice").value(containsString("unavailable")))
                .andExpect(jsonPath("$.reply").value(containsString("0 training record")));
    }

    @Test
    void sendsOnlyRecentHistoryAndLogsTokenUse(CapturedOutput output) throws Exception {
        String user = signedIn("E-1", Role.USER);
        REPLIES.add(new Reply(200, message("tool_use",
                "{\"type\":\"tool_use\",\"id\":\"t1\",\"name\":\"get_training_summary\",\"input\":{}}")));
        REPLIES.add(new Reply(200, message("end_turn", "{\"type\":\"text\",\"text\":\"Done\"}")));
        List<Map<String, String>> history = new ArrayList<>();
        for (int turn = 1; turn <= 6; turn++) {
            history.add(Map.of("role", turn % 2 == 1 ? "user" : "assistant",
                    "content", "turn-" + turn + "-" + "x".repeat(3_900)));
        }

        post_("/api/assistant/chat", user, Map.of("message", "secret question text", "history", history))
                .andExpect(status().isOk());

        String sent = RECEIVED.get(0).body();
        // 12,000 characters hold three turns; the oldest of those is the assistant's and is dropped too.
        assertTrue(sent.contains("turn-5-") && sent.contains("turn-6-"));
        assertFalse(sent.contains("turn-1-") || sent.contains("turn-2-") || sent.contains("turn-3-"));
        assertTrue(output.getOut().contains("AI usage for 'E-1': model claude-opus-5-5, 2 call(s), "
                + "input tokens 2, output tokens 2"));
        assertFalse(output.getOut().contains("secret question text"));
    }

    @Test
    void handlesARefusal() throws Exception {
        String user = signedIn("E-1", Role.USER);
        REPLIES.add(new Reply(200, message("refusal", "")));
        post_("/api/assistant/chat", user, Map.of("message", "something"))
                .andExpect(jsonPath("$.reply").value(containsString("can't help")));
    }

    @Test
    void stopsAfterTooManyToolRounds() throws Exception {
        String user = signedIn("E-1", Role.USER);
        for (int i = 0; i < 10; i++) {
            REPLIES.add(new Reply(200, message("tool_use",
                    "{\"type\":\"tool_use\",\"id\":\"t" + i + "\",\"name\":\"get_training_summary\",\"input\":{}}")));
        }
        post_("/api/assistant/chat", user, Map.of("message", "loop"))
                .andExpect(jsonPath("$.reply").value(containsString("too many steps")));
        assertEquals(6, RECEIVED.size());
    }

    private static String message(String stopReason, String content) {
        return """
                {"id":"msg_test","type":"message","role":"assistant","model":"claude-opus-5-5",
                 "content":[%s],"stop_reason":"%s","stop_sequence":null,
                 "usage":{"input_tokens":1,"output_tokens":1}}""".formatted(content, stopReason);
    }

    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                RECEIVED.add(new Received(exchange.getRequestHeaders().getFirst("authorization"), exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("x-api-key"),
                        String.valueOf(exchange.getRequestHeaders().get("anthropic-beta")),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                Reply reply = Optional.ofNullable(REPLIES.poll())
                        .orElse(new Reply(400, "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\","
                                + "\"message\":\"no reply queued\"}}"));
                byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("content-type", "application/json");
                exchange.sendResponseHeaders(reply.status(), bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record Reply(int status, String body) {
    }

    private record Received(String authorization, String path, String apiKey, String beta, String body) {
    }
}
