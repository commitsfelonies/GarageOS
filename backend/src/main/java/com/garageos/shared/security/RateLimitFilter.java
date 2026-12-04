package com.garageos.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window rate limiter supporting PostgreSQL-backed distributed counters (jdbc mode)
 * with an in-memory fallback when JDBC is absent or explicitly configured to memory mode.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final boolean enabled;
    private final int maxRequestsPerMinute;
    private final boolean useJdbc;
    private final JdbcTemplate jdbcTemplate;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public RateLimitFilter(boolean enabled, int maxRequestsPerMinute) {
        this(enabled, maxRequestsPerMinute, "memory", null);
    }

    public RateLimitFilter(
        boolean enabled,
        int maxRequestsPerMinute,
        String mode,
        JdbcTemplate jdbcTemplate
    ) {
        this.enabled = enabled;
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.jdbcTemplate = jdbcTemplate;
        this.useJdbc = "jdbc".equalsIgnoreCase(mode) && jdbcTemplate != null;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        if (!enabled || !isRateLimitedPath(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientKey = resolveClientKey(request);
        long currentMinuteBucket = Instant.now().getEpochSecond() / 60L;

        int currentCount = useJdbc
            ? incrementDistributedBucket(clientKey, currentMinuteBucket)
            : incrementMemoryBucket(clientKey, currentMinuteBucket);

        if (currentCount > maxRequestsPerMinute) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/problem+json");
            response.getWriter().write(
                "{\"title\":\"Too Many Requests\",\"status\":429,\"detail\":\"Rate limit exceeded. Please retry shortly.\"}"
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private int incrementDistributedBucket(String clientKey, long currentMinuteBucket) {
        String safeKey = clientKey.length() > 160 ? clientKey.substring(0, 160) : clientKey;
        try {
            Integer count = jdbcTemplate.queryForObject(
                """
                INSERT INTO rate_limit_buckets (bucket_key, window_epoch_minute, request_count)
                VALUES (?, ?, 1)
                ON CONFLICT (bucket_key) DO UPDATE
                    SET request_count = CASE
                            WHEN rate_limit_buckets.window_epoch_minute = EXCLUDED.window_epoch_minute
                                THEN rate_limit_buckets.request_count + 1
                            ELSE 1
                        END,
                        window_epoch_minute = EXCLUDED.window_epoch_minute
                RETURNING request_count
                """,
                Integer.class,
                safeKey,
                currentMinuteBucket
            );
            return count != null ? count : 1;
        } catch (Exception ex) {
            return incrementMemoryBucket(clientKey, currentMinuteBucket);
        }
    }

    private int incrementMemoryBucket(String clientKey, long currentMinuteBucket) {
        WindowCounter counter = counters.compute(clientKey, (key, existing) -> {
            if (existing == null || existing.minuteBucket != currentMinuteBucket) {
                return new WindowCounter(currentMinuteBucket, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        return counter.count.get();
    }

    private static boolean isRateLimitedPath(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        return path.equals("/api/v1/auth/login")
            || path.equals("/api/v1/auth/register")
            || path.equals("/api/v1/auth/refresh")
            || path.startsWith("/api/v1/auth/mobile/")
            || path.startsWith("/api/v1/auth/recovery/")
            || path.startsWith("/api/v1/auth/passkeys/login/")
            || path.endsWith("/documents/upload-url");
    }

    private static String resolveClientKey(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String ip = forwardedFor != null && !forwardedFor.isBlank()
            ? forwardedFor.split(",")[0].trim()
            : request.getRemoteAddr();
        return ip + "|" + request.getRequestURI();
    }

    private record WindowCounter(long minuteBucket, AtomicInteger count) {
    }
}
