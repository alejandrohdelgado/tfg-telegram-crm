package com.telegramcrm.backend.domain;

import java.util.Arrays;
import java.util.Optional;

public enum MenuAction {
    CONSULTA("menu:consulta", "Tengo una consulta",
            "Cuéntanos tu consulta y un asesor la revisará."),
    ASESOR("menu:asesor", "Quiero hablar con el asesor",
            "Un asesor se pondrá en contacto contigo.");

    private final String code;
    private final String label;
    private final String response;

    MenuAction(String code, String label, String response) {
        this.code = code;
        this.label = label;
        this.response = response;
    }

    public static Optional<MenuAction> fromCode(String code) {
        return Arrays.stream(values())
                .filter(action -> action.code.equals(code))
                .findFirst();
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public String response() {
        return response;
    }
}
