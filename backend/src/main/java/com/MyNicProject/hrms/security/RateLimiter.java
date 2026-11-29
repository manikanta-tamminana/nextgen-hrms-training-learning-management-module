package com.MyNicProject.hrms.security;

import com.MyNicProject.hrms.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window counter held in memory. Enough for one server instance; several
 * instances would need a shared store such as Redis.
 */
@Component
@RequiredArgsConstructor
public class RateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public void check(String key, int limit, Duration period) {
        check(key, limit, period, "Too many attempts. Please wait a few minutes and try again");
    }

    public void check(String key, int limit, Duration period, String refusal) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> window.endsAt() <= now);
        }
        Window window = windows.compute(key, (ignored, current) ->
                current == null || current.endsAt() <= now
                        ? new Window(1, now + period.toMillis())
                        : new Window(current.count() + 1, current.endsAt()));
        if (window.count() > limit) {
            throw ApiException.tooManyRequests(refusal);
        }
    }

    /** Used by tests. */
    public void reset() {
        windows.clear();
    }

    private record Window(int count, long endsAt) {
    }
}
