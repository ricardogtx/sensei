package dev.sensei.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

/**
 * UI language comes from {@code sensei.locale} (en by default, pt-BR available).
 *
 * @author ricardogtx
 */
@Configuration
public class WebConfig {

    @Bean
    LocaleResolver localeResolver(SenseiProperties properties) {
        return new FixedLocaleResolver(properties.locale());
    }
}
