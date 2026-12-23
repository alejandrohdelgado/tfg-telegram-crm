package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TelegramOnboardingServiceTest {

    @Autowired
    private TelegramOnboardingService onboardingService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private TelegramProperties properties;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void firstContactCreatesClientAndSendsWelcome() {
        Client client = onboardingService.onboard(920001L,
                new TelegramProfile("Ana", "López", null), false);

        assertThat(client.getId()).isNotNull();
        assertThat(client.getName()).isEqualTo("Ana López");
        verify(botApiClient).sendWelcome(920001L, properties.welcomeMessage());
    }

    @Test
    void existingClientOnNormalMessageDoesNotRepeatWelcome() {
        clientService.createClient(920002L, "Existente");

        onboardingService.onboard(920002L,
                new TelegramProfile("X", null, null), false);

        verifyNoInteractions(botApiClient);
    }

    @Test
    void startCommandRepeatsWelcomeWithoutDuplicatingClient() {
        clientService.createClient(920003L, "Existente");

        onboardingService.onboard(920003L, new TelegramProfile("X", null, null), true);
        onboardingService.onboard(920003L, new TelegramProfile("X", null, null), true);

        verify(botApiClient, times(2)).sendWelcome(920003L, properties.welcomeMessage());
        assertThat(clientService.findByTelegramChatId(920003L)).isPresent();
    }

    @Test
    void fallsBackToUsernameThenChatId() {
        Client withUsername = onboardingService.onboard(920004L,
                new TelegramProfile(null, null, "ana_user"), false);
        Client withoutProfile = onboardingService.onboard(920005L,
                new TelegramProfile(null, null, null), false);

        assertThat(withUsername.getName()).isEqualTo("ana_user");
        assertThat(withoutProfile.getName()).isEqualTo("Cliente 920005");
    }

    @Test
    void storesOriginForANewClient() {
        Client client = onboardingService.onboard(
                920007L, new TelegramProfile("Ana", null, null), true, "campana_2026");

        assertThat(client.getOrigin()).isEqualTo("campana_2026");
    }

    @Test
    void fillsOriginWhenTheClientHadNone() {
        clientService.createClient(920008L, "Existente");

        Client client = onboardingService.onboard(
                920008L, new TelegramProfile("Ana", null, null), true, "origen-1");

        assertThat(client.getOrigin()).isEqualTo("origen-1");
    }

    @Test
    void keepsTheFirstOrigin() {
        clientService.createClient(920009L, "Existente", "original");

        Client client = onboardingService.onboard(
                920009L, new TelegramProfile("Ana", null, null), true, "nuevo");

        assertThat(client.getOrigin()).isEqualTo("original");
    }

    @Test
    void truncatesNameToColumnLimit() {
        String longName = "a".repeat(250);

        Client client = onboardingService.onboard(920006L,
                new TelegramProfile(longName, null, null), false);

        assertThat(client.getName()).hasSize(200);
    }
}
