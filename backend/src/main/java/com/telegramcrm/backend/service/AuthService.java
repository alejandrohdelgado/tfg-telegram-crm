package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.AuthProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthProperties properties;

    public AuthService(AuthProperties properties) {
        this.properties = properties;
    }

    public boolean isValid(String username, String password) {
        String expectedUser = properties.username();
        String expectedPassword = properties.password();
        if (expectedUser == null || expectedUser.isBlank()
                || expectedPassword == null || expectedPassword.isBlank()
                || username == null || password == null) {
            return false;
        }
        return MessageDigest.isEqual(
                        expectedUser.getBytes(StandardCharsets.UTF_8),
                        username.getBytes(StandardCharsets.UTF_8))
                && MessageDigest.isEqual(
                        expectedPassword.getBytes(StandardCharsets.UTF_8),
                        password.getBytes(StandardCharsets.UTF_8));
    }
}
