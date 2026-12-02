package com.placementcopilot.common.ratelimit;

public interface RateLimitService {

    /**
     * Checks and records a request against a sliding window limit.
     * Throws RateLimitExceededException if the limit is exceeded.
     */
    void checkAndConsume(String key, int maxRequests, long windowSeconds);
}
