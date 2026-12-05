package com.placementcopilot.auth.repository;

import com.placementcopilot.auth.entity.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    @Query("SELECT ur.role.name FROM UserRole ur WHERE ur.user.id = :userId")
    List<String> findRoleNamesByUserId(@Param("userId") UUID userId);

    @Query("SELECT DISTINCT ur.user.id FROM UserRole ur WHERE ur.role.name = :roleName")
    List<UUID> findUserIdsByRoleName(@Param("roleName") String roleName);

    boolean existsByUserIdAndRoleName(UUID userId, String roleName);
}
