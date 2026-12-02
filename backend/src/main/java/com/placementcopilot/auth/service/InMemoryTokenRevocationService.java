package com.placementcopilot.auth.service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Single-node in-memory implementation of TokenRevocationService for Phase 1.
 * Not shared across horizontal replicas; replace with Redis SETEX in multi-instance deployments.
 */
@Service
public class InMemoryTokenRevocationService implements TokenRevocationService {

    private final Map<String, Instant> revokedJtis = new ConcurrentHashMap<>();

    @Override
    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        cleanupExpired();
        revokedJtis.put(jti, expiresAt);
    }

    @Override
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Instant expiry = revokedJtis.get(jti);
        if (expiry == null) {
            return false;
        }
        if (expiry.isBefore(Instant.now())) {
            revokedJtis.remove(jti);
            return false;
        }
        return true;
    }

    private void cleanupExpired() {
        Instant now = Instant.now();
        revokedJtis.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }
}
