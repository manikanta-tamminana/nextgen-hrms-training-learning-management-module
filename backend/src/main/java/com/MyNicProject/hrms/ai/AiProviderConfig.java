package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiServiceClient;
import com.MyNicProject.hrms.ai.remote.RemoteAiProvider;
import com.MyNicProject.hrms.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.util.Locale;

/**
 * AI_PROVIDER = auto (default) | service | anthropic | offline.
 * "auto" uses the AI service when it is configured, else Claude directly when
 * AI_API_KEY is present, else the built-in rules.
 */
@Slf4j
@Configuration
public class AiProviderConfig {

    @Bean
    ActiveAiProvider activeAiProvider(AppProperties properties, OfflineAiProvider offline, JsonMapper json,
                                       RemoteAiProvider remote, AiServiceClient service) {
        var ai = properties.ai();
        String choice = ai.provider().trim().toLowerCase(Locale.ROOT);
        boolean hasKey = !ai.apiKey().isBlank();
        AiProvider selected = switch (choice) {
            case "offline" -> offline;
            case "service" -> {
                if (!service.configured()) {
                    log.warn("AI_PROVIDER is service but the AI service is not configured; using the offline assistant.");
                    yield offline;
                }
                yield remote;
            }
            case "auto", "anthropic" -> {
                if (choice.equals("auto") && service.configured()) {
                    yield remote;
                }
                if (hasKey) {
                    yield new AnthropicAiProvider(ai, json);
                }
                if (choice.equals("anthropic")) {
                    log.warn("AI_PROVIDER is anthropic but AI_API_KEY is empty; using the offline assistant.");
                }
                yield offline;
            }
            default -> throw new IllegalStateException(
                    "Unknown AI_PROVIDER '" + ai.provider() + "'. Use auto, service, anthropic or offline.");
        };
        // Not mode() or model(): for the service those ask it whether it is ready.
        log.info("Assistant provider: {}", selected.getClass().getSimpleName());
        return new ActiveAiProvider(selected);
    }
}
