package com.placementcopilot.config;

import com.placementcopilot.auth.entity.Role;
import com.placementcopilot.auth.entity.User;
import com.placementcopilot.auth.entity.UserRole;
import com.placementcopilot.auth.repository.RoleRepository;
import com.placementcopilot.auth.repository.UserRepository;
import com.placementcopilot.auth.repository.UserRoleRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Optional environment-driven bootstrap for an initial admin account.
 * Disabled by default; never hardcodes an active admin credential.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(
            AppProperties appProperties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.AdminSeed seed = appProperties.getAdminSeed();
        if (!seed.isEnabled()) {
            return;
        }
        if (!StringUtils.hasText(seed.getEmail()) || !StringUtils.hasText(seed.getPassword())) {
            log.warn("APP_ADMIN_SEED_ENABLED is true but email/password are not provided; skipping admin bootstrap.");
            return;
        }

        String normalizedEmail = seed.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }

        Role adminRole = roleRepository.findByName(Role.ROLE_ADMIN)
                .orElseThrow(() -> new IllegalStateException("System role ROLE_ADMIN is missing"));

        User admin = new User();
        admin.setEmail(normalizedEmail);
        admin.setFullName("Platform Administrator");
        admin.setPasswordHash(passwordEncoder.encode(seed.getPassword()));
        admin.setActive(true);
        admin.setEmailVerified(true);
        admin = userRepository.save(admin);

        UserRole userRole = new UserRole();
        userRole.setUser(admin);
        userRole.setRole(adminRole);
        userRoleRepository.save(userRole);

        log.info("Bootstrapped admin account userId={}", admin.getId());
    }
}
