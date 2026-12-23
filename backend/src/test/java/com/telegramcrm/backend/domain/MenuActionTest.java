package com.telegramcrm.backend.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MenuActionTest {

    @Test
    void resolvesKnownCode() {
        assertThat(MenuAction.fromCode("menu:consulta"))
                .contains(MenuAction.CONSULTA);
    }

    @Test
    void ignoresUnknownCode() {
        assertThat(MenuAction.fromCode("menu:otro")).isEmpty();
    }
}
