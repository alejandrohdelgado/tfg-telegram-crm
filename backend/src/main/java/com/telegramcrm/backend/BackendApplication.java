package com.telegramcrm.backend;

import com.telegramcrm.backend.config.AuthProperties;
import com.telegramcrm.backend.config.MediaProperties;
import com.telegramcrm.backend.config.SseProperties;
import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.config.TypingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties({
        SseProperties.class,
        TelegramProperties.class,
        TypingProperties.class,
        MediaProperties.class,
        AuthProperties.class})
@EnableScheduling
@EnableAsync
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
