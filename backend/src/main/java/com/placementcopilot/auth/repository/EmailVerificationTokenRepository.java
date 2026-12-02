package com.placementcopilot.auth.repository;

import com.placementcopilot.auth.entity.EmailVerificationToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {

    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.verifiedAt = :now WHERE t.user.id = :userId AND t.verifiedAt IS NULL")
    int invalidateOutstandingForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
