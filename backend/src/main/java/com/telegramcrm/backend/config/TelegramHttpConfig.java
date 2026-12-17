package com.telegramcrm.backend.config;

import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

@Configuration
public class TelegramHttpConfig {

    @Bean
    RestClientCustomizer telegramTimeoutCustomizer(TelegramProperties properties) {
        return builder -> {
            SimpleClientHttpRequestFactory requestFactory =
                    new SimpleClientHttpRequestFactory();
            requestFactory.setConnectTimeout(
                    (int) Math.min(properties.connectTimeoutMs(), Integer.MAX_VALUE));
            requestFactory.setReadTimeout(
                    (int) Math.min(properties.readTimeoutMs(), Integer.MAX_VALUE));
            builder.requestFactory(requestFactory);
        };
    }
}
