package com.telegramcrm.backend.telegram;

import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TelegramDisplayName {

    private static final int MAX_NAME_LENGTH = 200;

    private TelegramDisplayName() {
    }

    public static String of(long chatId, TelegramProfile profile) {
        String fullName = Stream.of(profile.firstName(), profile.lastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
        String name = !fullName.isBlank() ? fullName
                : profile.username() != null && !profile.username().isBlank()
                        ? profile.username().trim()
                        : "Cliente " + chatId;
        return name.length() > MAX_NAME_LENGTH
                ? name.substring(0, MAX_NAME_LENGTH)
                : name;
    }
}
