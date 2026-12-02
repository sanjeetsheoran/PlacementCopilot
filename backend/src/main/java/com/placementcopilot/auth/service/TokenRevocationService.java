package com.placementcopilot.auth.service;

import java.time.Instant;

/**
 * Abstraction for revoking JWT access tokens by JTI until natural expiration.
 * Allows swapping in-memory storage for Redis without modifying auth callers.
 */
public interface TokenRevocationService {

    void revoke(String jti, Instant expiresAt);

    boolean isRevoked(String jti);
}
