package com.placementcopilot.common.ratelimit;

import com.placementcopilot.common.exception.RateLimitExceededException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Thread-safe single-node sliding-window rate limiter for Phase 1.
 * Designed behind RateLimitService so Redis-backed distributed limiting
 * can be swapped in without touching callers.
 */
@Service
public class InMemoryRateLimitService implements RateLimitService {

    private static final int PRUNE_THRESHOLD = 1024;
    private final Map<String, Deque<Long>> requestTimestamps = new ConcurrentHashMap<>();

    @Override
    public void checkAndConsume(String key, int maxRequests, long windowSeconds) {
        long nowSeconds = Instant.now().getEpochSecond();
        long cutoff = nowSeconds - windowSeconds;

        if (requestTimestamps.size() > PRUNE_THRESHOLD) {
            pruneStaleKeys(cutoff);
        }

        Deque<Long> deque = requestTimestamps.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxRequests) {
                long oldest = deque.peekFirst() != null ? deque.peekFirst() : nowSeconds;
                long retryAfter = Math.max(1L, (oldest + windowSeconds) - nowSeconds);
                throw new RateLimitExceededException(
                        "Too many requests. Please retry after " + retryAfter + " seconds.",
                        retryAfter
                );
            }
            deque.addLast(nowSeconds);
        }
    }

    private void pruneStaleKeys(long cutoff) {
        requestTimestamps.entrySet().removeIf(entry -> {
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                    deque.pollFirst();
                }
                return deque.isEmpty();
            }
        });
    }
}
