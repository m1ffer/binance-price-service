package io.github.m1ffer.prices.configuration;

import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.util.Normalizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.filter.CommonsRequestLoggingFilter;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.time.Instant;
import java.util.Locale;

@Configuration
public class WebConfiguration implements WebMvcConfigurer {
    @Bean
    public CommonsRequestLoggingFilter requestLoggingFilter() {
        CommonsRequestLoggingFilter filter = new CommonsRequestLoggingFilter();
        filter.setIncludeQueryString(true);
        filter.setIncludePayload(false);
        filter.setIncludeHeaders(false);
        filter.setAfterMessagePrefix("REQUEST: ");
        return filter;
    }

    @Bean
    public LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.ENGLISH);
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(
                String.class,
                Instant.class,
                source -> Normalizer.normalizeDate(Instant.parse(source))
        );
        registry.addConverter(
                String.class,
                SortDirection.class,
                source -> SortDirection.valueOf(Normalizer.normalizeUpper(source))
        );
    }
}
