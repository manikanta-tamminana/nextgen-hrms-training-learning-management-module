package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = "app.ai.messages-per-day=3")
class AssistantDailyLimitTest extends IntegrationTest {

    @Test
    void eachUserHasADailyAllowance() throws Exception {
        String first = signedIn("E-1", Role.USER);
        String second = signedIn("E-2", Role.USER);
        for (int i = 0; i < 3; i++) {
            post_("/api/assistant/chat", first, Map.of("message", "hello")).andExpect(status().isOk());
        }
        post_("/api/assistant/chat", first, Map.of("message", "hello"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value(containsString("today")));
        post_("/api/assistant/chat", second, Map.of("message", "hello")).andExpect(status().isOk());
    }

    @Test
    void oversizedHistoryTurnsAreRefused() throws Exception {
        String user = signedIn("E-1", Role.USER);
        post_("/api/assistant/chat", user, Map.of("message", "hello", "history",
                List.of(Map.of("role", "user", "content", "x".repeat(4001)))))
                .andExpect(status().isBadRequest());
    }
}
