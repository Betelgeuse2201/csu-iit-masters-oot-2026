package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

public final class RateLimitFilter implements Filter {

    private static final int TOO_MANY_REQUESTS = 429;
    private static final int SECONDS_PER_MINUTE = 60;

    private final Clock clock;
    private final int perMinute;
    private final Map<String, Integer> counts = new HashMap<>();
    private Instant currentMinute;

    public RateLimitFilter(Clock clock, int perMinute) {
        this.clock = clock;
        this.perMinute = perMinute;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String key = ((HttpServletRequest) request).getHeader(ApiKeyFilter.HEADER);
        int retryAfter = acquire(key);
        if (retryAfter > 0) {
            HttpServletResponse httpResponse = (HttpServletResponse) response;
            httpResponse.setStatus(TOO_MANY_REQUESTS);
            httpResponse.setHeader("Retry-After", Integer.toString(retryAfter));
            return;
        }
        chain.doFilter(request, response);
    }

    private synchronized int acquire(String key) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        Instant minute = now.truncatedTo(ChronoUnit.MINUTES).toInstant();
        if (!minute.equals(currentMinute)) {
            counts.clear();
            currentMinute = minute;
        }
        int count = counts.getOrDefault(key, 0);
        if (count >= perMinute) {
            return SECONDS_PER_MINUTE - now.getSecond();
        }
        counts.put(key, count + 1);
        return 0;
    }
}
