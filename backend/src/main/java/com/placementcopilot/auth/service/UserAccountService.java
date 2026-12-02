package com.placementcopilot.auth.service;

import com.placementcopilot.auth.entity.User;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.auth.repository.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public service boundary for user account reads/updates exposed by the auth module.
 */
@Service
public class UserAccountService {

    private final UserRepository userRepository;

    public UserAccountService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User getRequiredUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    @Transactional
    public User updateFullName(UUID userId, String fullName) {
        User user = getRequiredUser(userId);
        user.setFullName(fullName.trim());
        return userRepository.save(user);
    }
}
