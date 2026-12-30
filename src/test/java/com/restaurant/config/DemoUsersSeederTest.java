package com.restaurant.config;

import com.restaurant.model.User;
import com.restaurant.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DemoUsersSeederTest {

    private static final String PASSWORD = "fictional-demo-pass";

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void lockedMigrationMarkerNeverMatchesAPassword() {
        assertThat(encoder.matches("!locked", "!locked")).isFalse();
        assertThat(encoder.matches("", "!locked")).isFalse();
    }

    @Test
    void doesNothingWhenDisabled() {
        new DemoUsersSeeder(users, encoder, false, PASSWORD).run(null);
        verifyNoInteractions(users);
    }

    @Test
    void refusesShortPassword() {
        new DemoUsersSeeder(users, encoder, true, "short").run(null);
        verifyNoInteractions(users);
    }

    @Test
    void unlocksOnlyExistingDemoAccounts() {
        User worker = new User();
        worker.setUsername("worker@demo.test");
        worker.setPasswordHash("!locked");
        worker.setIsActive(false);
        when(users.findByUsername(anyString())).thenReturn(Optional.empty());
        when(users.findByUsername("worker@demo.test")).thenReturn(Optional.of(worker));

        new DemoUsersSeeder(users, encoder, true, PASSWORD).run(null);

        assertThat(encoder.matches(PASSWORD, worker.getPasswordHash())).isTrue();
        assertThat(worker.getIsActive()).isTrue();
        verify(users).save(worker);
    }

    @Test
    void neverCreatesAccounts() {
        when(users.findByUsername(anyString())).thenReturn(Optional.empty());
        new DemoUsersSeeder(users, encoder, true, PASSWORD).run(null);
        verify(users, never()).save(any());
    }
}
