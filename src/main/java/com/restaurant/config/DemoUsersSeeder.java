package com.restaurant.config;

import com.restaurant.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Unlocks the synthetic demo accounts created by Flyway (V13/V15) with a password from the environment.
 * Migrations ship these accounts without a usable password hash, so no credential is stored in the repository.
 * Off by default and available only with a development profile, see {@link DevOnlyFeatures}.
 */
@Component
@Profile(DevOnlyFeatures.PROFILE_EXPRESSION)
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoUsersSeeder implements ApplicationRunner {

    static final List<String> DEMO_USERNAMES = List.of(
            "headadmin-primary@local.test",
            "admin@demo.test",
            "worker@demo.test");
    static final int MIN_PASSWORD_LENGTH = 12;

    private static final Logger log = LoggerFactory.getLogger(DemoUsersSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String password;

    public DemoUsersSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${SEED_DEMO_USERS_ENABLED:false}") boolean enabled,
            @Value("${SEED_DEMO_USERS_PASSWORD:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            log.warn("SEED_DEMO_USERS_ENABLED is true but SEED_DEMO_USERS_PASSWORD is shorter than {} characters; skip.",
                    MIN_PASSWORD_LENGTH);
            return;
        }
        for (String username : DEMO_USERNAMES) {
            userRepository.findByUsername(username).ifPresent(user -> {
                user.setPasswordHash(passwordEncoder.encode(password));
                user.setIsActive(true);
                userRepository.save(user);
                log.info("Demo account unlocked: {}", username);
            });
        }
    }
}
