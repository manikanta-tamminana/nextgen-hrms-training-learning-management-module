package com.MyNicProject.hrms.ai.remote;

import com.MyNicProject.hrms.ai.AiUnavailableException;
import com.MyNicProject.hrms.config.AppProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The only way this application talks to the AI service. Every request carries a
 * freshly signed token that lives for one minute. The service never calls back
 * and has no database access.
 */
@Slf4j
@Component
public class AiServiceClient {

    static final String AUDIENCE = "ai-service";
    private static final Duration TOKEN_LIFETIME = Duration.ofSeconds(60);
    private static final Duration HEALTH_CACHE = Duration.ofSeconds(30);

    private final String baseUrl;
    private final JwtEncoder tokens;
    private final HttpClient http;
    private final JsonMapper json;
    private final Clock clock;

    private volatile Health cachedHealth;

    public AiServiceClient(AppProperties properties, JsonMapper json, Clock clock) {
        var ai = properties.ai();
        String url = ai.serviceUrl().trim();
        boolean off = ai.provider().trim().toLowerCase(Locale.ROOT).equals("offline");
        String secret = ai.serviceSecret();
        if (!off && !url.isEmpty() && !secret.isEmpty()) {
            byte[] key = secret.getBytes(StandardCharsets.UTF_8);
            if (key.length < 32) {
                throw new IllegalStateException("AI_SERVICE_SECRET must be at least 32 bytes long");
            }
            if (secret.equals(properties.security().jwtSecret())) {
                throw new IllegalStateException("AI_SERVICE_SECRET must differ from JWT_SECRET");
            }
            this.baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
            this.tokens = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(key, "HmacSHA256")));
        } else {
            if (!off && !url.isEmpty()) {
                log.warn("AI_SERVICE_URL is set but AI_SERVICE_SECRET is empty; the AI service is not used.");
            }
            this.baseUrl = null;
            this.tokens = null;
        }
        this.http = HttpClient.newBuilder()
                // The service speaks HTTP/1.1; asking for an upgrade only adds a failure mode.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.json = json.rebuild().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        this.clock = clock;
    }

    public boolean configured() {
        return baseUrl != null;
    }

    /** Empty when the service is not configured or does not answer. Cached briefly. */
    public Optional<AiContracts.Health> health() {
        if (!configured()) {
            return Optional.empty();
        }
        Health current = cachedHealth;
        Instant now = clock.instant();
        if (current == null || current.until().isBefore(now)) {
            AiContracts.Health answer = null;
            try {
                var request = HttpRequest.newBuilder(URI.create(baseUrl + "/health"))
                        .timeout(Duration.ofSeconds(3)).GET().build();
                var response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    answer = json.readValue(response.body(), AiContracts.Health.class);
                }
            } catch (IOException | JacksonException e) {
                log.debug("AI service health check failed: {}", e.getClass().getSimpleName());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            current = new Health(answer, now.plus(HEALTH_CACHE));
            cachedHealth = current;
        }
        return Optional.ofNullable(current.answer());
    }

    /** Used by tests. */
    public void forgetHealth() {
        cachedHealth = null;
    }

    /**
     * Sends one request. Nothing is retried here: the service decides whether a model
     * request is worth repeating.
     *
     * @throws AiUnavailableException with a message that is safe to log and show
     */
    public <T> T post(String path, Object body, Class<T> responseType, Duration timeout) {
        if (!configured()) {
            throw new AiUnavailableException("The AI service is not configured", null);
        }
        String requestId = Optional.ofNullable(MDC.get("requestId"))
                .orElseGet(() -> UUID.randomUUID().toString().substring(0, 8));
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + token())
                    .header("X-Request-Id", requestId)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)))
                    .build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw refused(response);
            }
            return json.readValue(response.body(), responseType);
        } catch (HttpTimeoutException e) {
            throw new AiUnavailableException("The AI service did not answer in time", e);
        } catch (IOException e) {
            throw new AiUnavailableException("The AI service could not be reached", e);
        } catch (JacksonException e) {
            throw new AiUnavailableException("The AI service sent an unreadable answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException("The request to the AI service was interrupted", e);
        }
    }

    private AiUnavailableException refused(HttpResponse<String> response) {
        AiContracts.Meta usage = null;
        try {
            usage = json.readValue(response.body(), AiContracts.Problem.class).meta();
        } catch (JacksonException ignored) {
            // The status code says enough. Bodies are not logged: they may echo request content.
        }
        return new AiUnavailableException("The AI service answered with HTTP " + response.statusCode(), null, usage);
    }

    private String token() {
        Instant now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer("nextgen-hrms")
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_LIFETIME))
                .id(UUID.randomUUID().toString())
                .build();
        return tokens.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private record Health(AiContracts.Health answer, Instant until) {
    }
}
