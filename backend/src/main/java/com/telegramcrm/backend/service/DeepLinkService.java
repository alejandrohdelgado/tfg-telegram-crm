package com.telegramcrm.backend.service;

import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class DeepLinkService {

    private static final Pattern VALID_PAYLOAD =
            Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    public Optional<String> parseStartPayload(String text) {
        if (text == null) return Optional.empty();
        String[] parts = text.trim().split("\\s+", 2);
        if (parts.length < 2 || !"/start".equals(parts[0].split("@")[0])) {
            return Optional.empty();
        }
        String payload = parts[1].trim();
        return VALID_PAYLOAD.matcher(payload).matches()
                ? Optional.of(payload)
                : Optional.empty();
    }
}
