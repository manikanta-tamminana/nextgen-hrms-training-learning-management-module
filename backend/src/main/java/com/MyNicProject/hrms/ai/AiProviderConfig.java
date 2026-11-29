package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.util.Locale;

/**
 * AI_PROVIDER = auto (default) | anthropic | offline.
 * "auto" uses Claude when AI_API_KEY is present and the built-in rules otherwise.
 */
@Slf4j
@Configuration
public class AiProviderConfig {

    @Bean
    ActiveAiProvider activeAiProvider(AppProperties properties, OfflineAiProvider offline, JsonMapper json) {
        var ai = properties.ai();
        String choice = ai.provider().trim().toLowerCase(Locale.ROOT);
        boolean hasKey = !ai.apiKey().isBlank();
        AiProvider selected = switch (choice) {
            case "offline" -> offline;
            case "auto", "anthropic" -> {
                if (hasKey) {
                    yield new AnthropicAiProvider(ai, json);
                }
                if (choice.equals("anthropic")) {
                    log.warn("AI_PROVIDER is anthropic but AI_API_KEY is empty; using the offline assistant.");
                }
                yield offline;
            }
            default -> throw new IllegalStateException(
                    "Unknown AI_PROVIDER '" + ai.provider() + "'. Use auto, anthropic or offline.");
        };
        log.info("Assistant mode: {}{}", selected.mode(),
                selected.model() == null ? "" : " (" + selected.model() + ")");
        return new ActiveAiProvider(selected);
    }
}
