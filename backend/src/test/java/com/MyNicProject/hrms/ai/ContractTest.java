package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiContracts.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * The files in {@code ai-service/contracts} are the agreement with the Python service,
 * which checks them too. Reading and writing each one must change nothing.
 */
class ContractTest {

    private final JsonMapper json = JsonMapper.builder().build();

    static Stream<org.junit.jupiter.params.provider.Arguments> contracts() {
        return Stream.of(
                arguments("explain-request", ExplainRequest.class),
                arguments("explain-response", ExplainResponse.class),
                arguments("narrate-request", NarrateRequest.class),
                arguments("narrate-response", NarrateResponse.class),
                arguments("interpret-request", InterpretRequest.class),
                arguments("interpret-response", InterpretResponse.class),
                arguments("turn-request", TurnRequest.class),
                arguments("turn-response", TurnResponse.class));
    }

    @ParameterizedTest
    @MethodSource("contracts")
    void shapeSurvivesARoundTrip(String name, Class<?> type) throws IOException {
        String wire = Files.readString(Path.of("..", "ai-service", "contracts", name + ".json"));

        Object parsed = json.readValue(wire, type);

        assertEquals(json.readTree(wire), json.readTree(json.writeValueAsString(parsed)));
    }
}
