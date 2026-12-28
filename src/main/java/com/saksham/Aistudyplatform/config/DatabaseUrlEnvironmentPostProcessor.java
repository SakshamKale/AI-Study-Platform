package com.saksham.Aistudyplatform.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String PROPERTY_SOURCE_NAME = "convertedDatabaseUrl";

    @Override
    public void postProcessEnvironment(
            ConfigurableEnvironment environment,
            SpringApplication application) {

        String rawUrl = firstNonBlank(
                environment.getProperty("DB_URL"),
                environment.getProperty("DATABASE_URL"),
                environment.getProperty("spring.datasource.url"));

        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert(rawUrl);

        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.datasource.url", converted.jdbcUrl());

        if (isBlank(environment.getProperty("DB_USERNAME"))
                && isBlank(environment.getProperty("spring.datasource.username"))
                && !isBlank(converted.username())) {
            properties.put("spring.datasource.username", converted.username());
        }
        if (isBlank(environment.getProperty("DB_PASSWORD"))
                && isBlank(environment.getProperty("spring.datasource.password"))
                && converted.password() != null) {
            properties.put("spring.datasource.password", converted.password());
        }

        environment.getPropertySources()
                .addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, properties));
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
