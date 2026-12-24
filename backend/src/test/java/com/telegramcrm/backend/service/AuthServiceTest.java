package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.config.AuthProperties;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    @Test
    void acceptsMatchingCredentials() {
        AuthService service = new AuthService(new AuthProperties("user", "secret"));

        assertThat(service.isValid("user", "secret")).isTrue();
    }

    @Test
    void rejectsWrongPassword() {
        AuthService service = new AuthService(new AuthProperties("user", "secret"));

        assertThat(service.isValid("user", "otra")).isFalse();
    }

    @Test
    void failsClosedWhenNotConfigured() {
        assertThat(new AuthService(new AuthProperties(null, null))
                .isValid("user", "secret")).isFalse();
        assertThat(new AuthService(new AuthProperties("", ""))
                .isValid("", "")).isFalse();
    }
}
