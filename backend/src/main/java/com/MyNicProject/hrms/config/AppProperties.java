package com.MyNicProject.hrms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

/** All application settings, bound from {@code app.*} (see application.properties). */
@ConfigurationProperties("app")
public record AppProperties(
        /* Decides what "today" is, wherever the server happens to run. */
        @DefaultValue("Asia/Kolkata") ZoneId timeZone,
        @DefaultValue Security security,
        @DefaultValue Upload upload,
        @DefaultValue Bootstrap bootstrap,
        @DefaultValue Demo demo,
        @DefaultValue Ai ai) {

    public record Security(
            @DefaultValue("") String jwtSecret,
            @DefaultValue("8h") Duration tokenTtl,
            @DefaultValue("http://localhost:5173") List<String> allowedOrigins,
            @DefaultValue("30") int loginPerMinutePerIp,
            /* One network address trying one account. */
            @DefaultValue("10") int loginPerFiveMinutesPerAddressAndAccount,
            /* All addresses together trying one account. */
            @DefaultValue("50") int loginPerFiveMinutesPerAccount,
            @DefaultValue("10") int registrationsPerHourPerIp) {
    }

    public record Upload(@DefaultValue("uploads/certificates") String dir) {
    }

    public record Bootstrap(
            @DefaultValue("") String adminId,
            @DefaultValue("System Administrator") String adminName,
            @DefaultValue("") String adminPassword) {
    }

    public record Demo(@DefaultValue("") String password) {
    }

    public record Ai(
            @DefaultValue("auto") String provider,
            @DefaultValue("claude-opus-5-5") String model,
            @DefaultValue("") String apiKey,
            @DefaultValue("") String baseUrl,
            @DefaultValue("medium") String effort,
            @DefaultValue("60s") Duration timeout,
            @DefaultValue("5") int maxToolRounds,
            @DefaultValue("16000") int maxOutputTokens,
            @DefaultValue("20") int messagesPerMinute,
            @DefaultValue("100") int messagesPerDay,
            /* Characters of earlier conversation passed on to the model. */
            @DefaultValue("12000") int maxHistoryChars) {
    }
}
