package com.MyNicProject.hrms;

import com.MyNicProject.hrms.ai.remote.AiServiceClient;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.function.Function;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The application with an AI service configured. The service here is a stand-in
 * that says exactly what each test tells it to, including wrong things.
 */
@TestPropertySource(properties = {
        "app.ai.provider=auto",
        "app.ai.service-secret=" + AiServiceIntegrationTest.SECRET,
        "app.ai.service-async=false",
        "app.ai.service-timeout=2s",
        "app.ai.generations-per-day=6",
        "app.ai.daily-token-budget=10000",
        "app.ai.input-price-per-million=4",
        "app.ai.output-price-per-million=20"
})
class AiServiceIntegrationTest extends PlanningFixture {

    static final String SECRET = "test-only-ai-service-secret-0123456789-abcdef";

    private static final HttpServer SERVICE = start();
    private static final Queue<Reply> REPLIES = new ConcurrentLinkedQueue<>();
    private static final List<Received> RECEIVED = Collections.synchronizedList(new ArrayList<>());
    private static volatile String health = "{\"status\":\"ok\",\"provider\":\"claude\",\"model\":\"stub-model\",\"ready\":true}";

    private record Reply(int status, Function<JsonNode, Object> body, Duration delay) {
    }

    private record Received(String path, String token, String requestId, String body) {
    }

    @Autowired
    private AiServiceClient client;

    @DynamicPropertySource
    static void service(DynamicPropertyRegistry registry) {
        registry.add("app.ai.service-url", () -> "http://127.0.0.1:" + SERVICE.getAddress().getPort());
    }

    @BeforeEach
    void reset() {
        REPLIES.clear();
        RECEIVED.clear();
        health = "{\"status\":\"ok\",\"provider\":\"claude\",\"model\":\"stub-model\",\"ready\":true}";
        client.forgetHealth();
    }

    // ---------------------------------------------------------- explanations

    @Test
    void addsGroundedExplanationsAndDropsInventedOnes() throws Exception {
        reply(request -> {
            long cyber = request.get("courses").get(0).get("moduleId").asLong();
            long basicsId = request.get("courses").get(1).get("moduleId").asLong();
            long third = request.get("courses").get(2).get("moduleId").asLong();
            return Map.of("summary", "Three courses help.",
                    "items", List.of(
                            Map.of("moduleId", cyber, "explanation", "Builds your security skill to level 2."),
                            Map.of("moduleId", 987654, "explanation", "An imaginary course."),
                            Map.of("moduleId", basicsId, "explanation", "Finish it in 3 weeks to gain 99%."),
                            Map.of("moduleId", third, "explanation", "More at https://example.com")),
                    "meta", meta("claude", 1000, 500));
        });

        send("/api/employees/E-1/recommendation-runs", employee).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("READY"))
                .andExpect(jsonPath("$.ai.source").value("AI"))
                .andExpect(jsonPath("$.ai.model").value("stub-model"))
                .andExpect(jsonPath("$.ai.promptVersion").value("stub-v1"))
                .andExpect(jsonPath("$.ai.text").value("Three courses help."))
                .andExpect(jsonPath("$.recommendations.length()").value(3))
                .andExpect(jsonPath("$.recommendations[0].aiExplanation").value("Builds your security skill to level 2."))
                .andExpect(jsonPath("$.recommendations[1].aiExplanation").isEmpty())
                .andExpect(jsonPath("$.recommendations[2].aiExplanation").isEmpty())
                .andExpect(jsonPath("$.recommendations[1].explanation").value(containsString("Financial Rules")));

        Received sent = RECEIVED.get(0);
        assertEquals("/v1/recommendations/explain", sent.path());
        Jwt token = verify(sent.token());
        assertEquals(List.of("ai-service"), token.getAudience());
        assertTrue(Duration.between(token.getIssuedAt(), token.getExpiresAt()).toSeconds() <= 60);
        assertNotNull(sent.requestId());
        // Nothing that identifies the person leaves the application.
        for (String secret : List.of("Name E-1", "\"E-1\"", "ADM-1", "employeeId", "certificate")) {
            assertFalse(sent.body().contains(secret), secret);
        }

        get_("/api/ai/usage", officer)
                .andExpect(jsonPath("$.calls").value(1))
                .andExpect(jsonPath("$.inputTokens").value(1000))
                .andExpect(jsonPath("$.outputTokens").value(500))
                // 1000 x $4 + 500 x $20 per million.
                .andExpect(jsonPath("$.estimatedCostUsd").value(0.014))
                .andExpect(jsonPath("$.dailyTokenBudget").value(10000))
                .andExpect(jsonPath("$.breakdown[0].feature").value("RECOMMENDATION_EXPLANATION"))
                .andExpect(jsonPath("$.breakdown[0].outcome").value("SUCCESS"));
    }

    @Test
    void keepsTheRuleTextWhenTheAnswerIsAllWrong() throws Exception {
        reply(request -> Map.of("summary", "x", "items",
                List.of(Map.of("moduleId", 987654, "explanation", "Imaginary.")), "meta", meta("claude", 10, 10)));

        send("/api/employees/E-1/recommendation-runs", employee).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("FAILED"))
                .andExpect(jsonPath("$.ai.source").value("RULES"))
                .andExpect(jsonPath("$.ai.note").value(containsString("did not match")))
                .andExpect(jsonPath("$.recommendations.length()").value(3));

        assertEquals("REJECTED", jdbc.queryForObject("select outcome from ai_call", String.class));
    }

    @Test
    void worksWhenTheServiceFailsOrIsSlowAndCanBeAskedAgain() throws Exception {
        REPLIES.add(new Reply(502, request -> Map.of("detail", "private provider text",
                "meta", meta("claude", 70, 3)), Duration.ZERO));
        String failed = body(send("/api/employees/E-1/recommendation-runs", employee)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("FAILED"))
                .andExpect(jsonPath("$.ai.note").value("The AI service answered with HTTP 502")));
        assertEquals(70L, jdbc.queryForObject("select input_tokens from ai_call", Long.class));

        REPLIES.add(new Reply(200, request -> Map.of(), Duration.ofSeconds(3)));
        long id = number(failed, "$.id");
        send("/api/recommendation-runs/" + id + "/explanations", employee)
                .andExpect(jsonPath("$.ai.status").value("FAILED"))
                .andExpect(jsonPath("$.ai.note").value("The AI service did not answer in time"));

        reply(request -> Map.of("summary", "Ready.", "items", List.of(Map.of("moduleId",
                        request.get("courses").get(0).get("moduleId").asLong(), "explanation", "Useful.")),
                "meta", meta("mock", 0, 0)));
        send("/api/recommendation-runs/" + id + "/explanations", employee)
                .andExpect(jsonPath("$.ai.status").value("READY"))
                // The stand-in is never labelled as AI.
                .andExpect(jsonPath("$.ai.source").value("MOCK"));
    }

    @Test
    void stopsAskingAtTheDailyLimitAndBudget() throws Exception {
        for (int i = 0; i < 6; i++) {
            REPLIES.add(new Reply(503, request -> Map.of(), Duration.ZERO));
            send("/api/employees/E-1/recommendation-runs", employee).andExpect(jsonPath("$.ai.status").value("FAILED"));
        }
        send("/api/employees/E-1/recommendation-runs", employee).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.ai.note").value(containsString("limit")));
        assertEquals(6, RECEIVED.size());

        // Another person is within their own limit until the shared budget is spent.
        jdbc.update("update ai_call set input_tokens = 10000 where ai_call_id = (select max(ai_call_id) from ai_call)");
        send("/api/employees/E-1/recommendation-runs", officer)
                .andExpect(jsonPath("$.ai.note").value(containsString("budget")));
        ask(officer, "How many training records are there?")
                .andExpect(jsonPath("$.mode").value("offline"))
                .andExpect(jsonPath("$.notice").value(containsString("budget")));
        get_("/api/ai/status", employee).andExpect(jsonPath("$.generation.available").value(false));
        assertEquals(6, RECEIVED.size());
    }

    // ---------------------------------------------------------- roadmaps and insights

    @Test
    void addsGuidanceOnlyForPlannedCourses() throws Exception {
        reply(request -> Map.of("overview", "Follow the order.", "steps", List.of(
                        Map.of("moduleId", request.get("steps").get(0).get("moduleId").asLong(),
                                "guidance", "Start here."),
                        Map.of("moduleId", 987654, "guidance", "Imaginary.")),
                "meta", meta("claude", 20, 20)));

        send("/api/employees/E-1/roadmaps", employee).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("READY"))
                .andExpect(jsonPath("$.ai.text").value("Follow the order."))
                .andExpect(jsonPath("$.steps.length()").value(3))
                .andExpect(jsonPath("$.steps[0].guidance").value("Start here."))
                .andExpect(jsonPath("$.steps[1].guidance").isEmpty());

        assertEquals("/v1/roadmaps/narrate", RECEIVED.get(0).path());
        assertFalse(RECEIVED.get(0).body().contains("Name E-1"));
    }

    @Test
    void keepsRuleFindingsAndAddsOnlyCitedOnes() throws Exception {
        reply(request -> Map.of("findings", List.of(
                        finding("Cited", "The score is 45.5%.", "org.skills"),
                        finding("Invented figure", "The score is 12%.", "org.skills"),
                        finding("Invented fact", "Fine.", "no.such.fact")),
                "meta", meta("claude", 30, 30)));

        String created = body(send("/api/workforce/insights", officer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("READY"))
                .andExpect(jsonPath("$.findings[?(@.source == 'AI')].title").value(contains("Cited")))
                .andExpect(jsonPath("$.findings[?(@.source == 'RULES')]").value(not(empty()))));

        reply(request -> Map.of("findings", List.of(finding("Newer", "Fine.", "org.skills")),
                "meta", meta("claude", 30, 30)));
        send("/api/workforce/insights/" + number(created, "$.id") + "/interpretation", officer)
                .andExpect(jsonPath("$.findings[?(@.source == 'AI')].title").value(contains("Newer")));
    }

    // ---------------------------------------------------------- assistant

    @Test
    void runsTheAssistantsToolsHereWithTheUsersPermissions() throws Exception {
        List<Map<String, Object>> state = List.of(
                Map.of("type", "thinking", "thinking", "", "signature", "sig-1"),
                Map.of("type", "tool_use", "id", "t1", "name", "get_skill_gaps", "input", Map.of()));
        reply(request -> Map.of("type", "tool_calls", "calls", List.of(
                        Map.of("id", "t1", "name", "get_skill_gaps", "arguments", Map.of()),
                        // Never offered to an employee, and refused when asked for anyway.
                        Map.of("id", "t2", "name", "get_organisation_skill_gaps", "arguments", Map.of())),
                "state", state, "meta", meta("claude", 100, 10)));
        reply(request -> Map.of("type", "answer", "text", "Your gap score is 45.5%.", "calls", List.of(),
                "state", List.of(), "meta", meta("claude", 200, 20)));

        ask(employee, "What are my gaps?")
                .andExpect(jsonPath("$.mode").value("ai"))
                .andExpect(jsonPath("$.reply").value("Your gap score is 45.5%."))
                .andExpect(jsonPath("$.toolsUsed").value(contains("get_skill_gaps")));

        String first = RECEIVED.get(0).body();
        assertEquals("/v1/assistant/turn", RECEIVED.get(0).path());
        assertTrue(first.contains("\"userRole\":\"EMPLOYEE\"") && first.contains("get_skill_gaps"));
        assertFalse(first.contains("get_organisation_skill_gaps"));
        assertFalse(first.contains("Name E-1") || first.contains("\"E-1\""));
        JsonNode second = json.readTree(RECEIVED.get(1).body());
        JsonNode exchange = second.get("exchanges").get(0);
        assertEquals(json.valueToTree(state), exchange.get("state"), "the model's blocks go back unchanged");
        assertFalse(exchange.get("results").get(0).get("isError").asBoolean());
        assertTrue(exchange.get("results").get(0).get("content").asString().contains("45.5"));
        assertTrue(exchange.get("results").get(1).get("isError").asBoolean());
        assertTrue(exchange.get("results").get(1).get("content").asString().contains("not available to you"));
        assertEquals(300L, jdbc.queryForObject(
                "select input_tokens from ai_call where feature = 'ASSISTANT'", Long.class));
    }

    @Test
    void answersInBasicModeWhenTheServiceCannot() throws Exception {
        REPLIES.add(new Reply(504, request -> Map.of(), Duration.ZERO));

        ask(employee, "What are my biggest skill gaps?")
                .andExpect(jsonPath("$.mode").value("offline"))
                .andExpect(jsonPath("$.notice").value(containsString("unavailable")))
                .andExpect(jsonPath("$.reply").value(containsString("45.5%")));

        assertEquals("FALLBACK", jdbc.queryForObject("select outcome from ai_call", String.class));
    }

    @Test
    void stopsAfterTooManyToolRounds() throws Exception {
        for (int i = 0; i < 6; i++) {
            reply(request -> Map.of("type", "tool_calls", "calls",
                    List.of(Map.of("id", "t", "name", "get_training_summary", "arguments", Map.of())),
                    "state", List.of(Map.of("type", "tool_use")), "meta", meta("claude", 1, 1)));
        }

        ask(employee, "Loop").andExpect(jsonPath("$.reply").value(containsString("too many steps")));
        assertEquals(6, RECEIVED.size());
    }

    @Test
    void reportsHonestlyWhatIsAnswering() throws Exception {
        get_("/api/ai/status", employee)
                .andExpect(jsonPath("$.assistant.mode").value("ai"))
                .andExpect(jsonPath("$.assistant.model").value("stub-model"))
                .andExpect(jsonPath("$.generation.available").value(true));

        health = "{\"status\":\"ok\",\"provider\":\"mock\",\"model\":\"mock-1\",\"ready\":true}";
        client.forgetHealth();
        get_("/api/assistant/status", employee).andExpect(jsonPath("$.mode").value("mock"));

        health = "{\"status\":\"ok\",\"provider\":\"none\",\"model\":null,\"ready\":false}";
        client.forgetHealth();
        get_("/api/ai/status", employee)
                .andExpect(jsonPath("$.assistant.mode").value("offline"))
                .andExpect(jsonPath("$.generation.available").value(false))
                .andExpect(jsonPath("$.generation.reason").value("The AI service is not ready"));
    }

    // ---------------------------------------------------------- the stand-in service

    private static Map<String, Object> meta(String provider, int input, int output) {
        return Map.of("provider", provider, "model", "stub-model", "promptVersion", "stub-v1",
                "inputTokens", input, "outputTokens", output);
    }

    private static Map<String, Object> finding(String title, String interpretation, String factId) {
        return Map.of("title", title, "interpretation", interpretation, "suggestedAction", "Act.",
                "factIds", List.of(factId));
    }

    private static void reply(Function<JsonNode, Object> body) {
        REPLIES.add(new Reply(200, body, Duration.ZERO));
    }

    private ResultActions ask(String token, String message) throws Exception {
        return post_("/api/assistant/chat", token, Map.of("message", message)).andExpect(status().isOk());
    }

    private static Jwt verify(String token) {
        return NimbusJwtDecoder
                .withSecretKey(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build().decode(token);
    }

    private static HttpServer start() {
        try {
            var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool(runnable -> {
                Thread thread = new Thread(runnable);
                thread.setDaemon(true);
                return thread;
            }));
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                int status = 200;
                String answer;
                if (path.equals("/health")) {
                    answer = health;
                } else {
                    String authorization = exchange.getRequestHeaders().getFirst("Authorization");
                    RECEIVED.add(new Received(path, authorization == null ? "" : authorization.substring(7),
                            exchange.getRequestHeaders().getFirst("X-Request-Id"), body));
                    Reply next = REPLIES.poll();
                    if (next == null) {
                        status = 500;
                        answer = "{}";
                    } else {
                        try {
                            Thread.sleep(next.delay().toMillis());
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        status = next.status();
                        answer = mapper.writeValueAsString(next.body().apply(mapper.readTree(body)));
                    }
                }
                byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
