package com.thekkekkara.insiders.gateway.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
final class RedisLoginRateLimiter implements LoginRateLimiter {
    // Atomic, bounded fixed-window counter. No password, username or token is stored.
    private static final RedisScript<Long> LIMIT = RedisScript.of("""
            local current = redis.call('GET', KEYS[1])
            if not current then
                redis.call('SET', KEYS[1], '1', 'EX', ARGV[2])
                return 1
            end
            if tonumber(current) >= tonumber(ARGV[1]) then return 0 end
            redis.call('INCR', KEYS[1])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final int maxAttempts;
    private final long windowSeconds;

    RedisLoginRateLimiter(StringRedisTemplate redis,
                          @Value("${gateway.login.max-attempts}") int maxAttempts,
                          @Value("${gateway.login.window-seconds}") long windowSeconds) {
        if (maxAttempts < 1 || maxAttempts > 1000 || windowSeconds < 1 || windowSeconds > 3600) {
            throw new IllegalArgumentException("Invalid login rate limit configuration.");
        }
        this.redis = redis;
        this.maxAttempts = maxAttempts;
        this.windowSeconds = windowSeconds;
    }

    @Override
    public boolean allow(String remoteAddress) {
        Long result = redis.execute(LIMIT, List.of("insiders:gateway:review:login:v1:" + remoteAddress),
                Integer.toString(maxAttempts), Long.toString(windowSeconds));
        if (result == null) throw new DataAccessResourceFailureException("Rate limiter returned no decision.");
        return result == 1L;
    }

    @Override
    public long windowSeconds() { return windowSeconds; }
}
