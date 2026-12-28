package com.saksham.Aistudyplatform.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class DatabaseUrlConverter {

    public static final String LOCAL_JDBC_URL =
            "jdbc:postgresql://localhost:5432/ai_study_platform";

    private DatabaseUrlConverter() {
    }

    public static ConvertedDatabaseUrl convert(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return new ConvertedDatabaseUrl(LOCAL_JDBC_URL, null, null);
        }

        String trimmed = rawUrl.trim();
        if (trimmed.startsWith("jdbc:postgresql:")) {
            return convertJdbcUrl(trimmed);
        }
        if (trimmed.startsWith("postgres://") || trimmed.startsWith("postgresql://")) {
            return convertPostgresUrl(trimmed);
        }

        throw new IllegalArgumentException(
                "Database URL must start with jdbc:postgresql://, postgresql://, or postgres://");
    }

    private static ConvertedDatabaseUrl convertJdbcUrl(String jdbcUrl) {
        String withoutPrefix = jdbcUrl.substring("jdbc:".length());
        ConvertedDatabaseUrl converted = convertPostgresUrl("postgresql:" + withoutPrefix.substring("postgresql:".length()));
        String jdbc = converted.jdbcUrl();
        if (isLocalHost(hostFromJdbc(jdbcUrl))) {
            jdbc = stripSslMode(jdbc);
        }
        return new ConvertedDatabaseUrl(jdbc, converted.username(), converted.password());
    }

    private static ConvertedDatabaseUrl convertPostgresUrl(String postgresUrl) {
        URI uri = URI.create(postgresUrl);
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Database URL is missing a host");
        }

        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        String database = databaseName(uri.getPath());
        String username = null;
        String password = null;
        String userInfo = uri.getUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            int separator = userInfo.indexOf(':');
            if (separator >= 0) {
                username = decode(userInfo.substring(0, separator));
                password = decode(userInfo.substring(separator + 1));
            } else {
                username = decode(userInfo);
            }
        }

        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                .append(host)
                .append(':')
                .append(port)
                .append('/')
                .append(database);

        String query = uri.getQuery();
        boolean local = isLocalHost(host);
        if (query != null && !query.isBlank()) {
            jdbc.append('?').append(query);
            if (!local && !hasSslMode(query)) {
                jdbc.append("&sslmode=require");
            }
        } else if (!local) {
            jdbc.append("?sslmode=require");
        }

        return new ConvertedDatabaseUrl(jdbc.toString(), username, password);
    }

    private static String databaseName(String path) {
        if (path == null || path.isBlank() || "/".equals(path)) {
            throw new IllegalArgumentException("Database URL is missing a database name");
        }
        String name = path.startsWith("/") ? path.substring(1) : path;
        if (name.isBlank()) {
            throw new IllegalArgumentException("Database URL is missing a database name");
        }
        return name;
    }

    private static boolean isLocalHost(String host) {
        if (host == null) {
            return false;
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        return "localhost".equals(normalized) || "127.0.0.1".equals(normalized);
    }

    private static String hostFromJdbc(String jdbcUrl) {
        try {
            URI uri = URI.create("postgresql:" + jdbcUrl.substring("jdbc:postgresql:".length()));
            return uri.getHost();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static boolean hasSslMode(String query) {
        for (String part : query.split("&")) {
            if (part.toLowerCase(Locale.ROOT).startsWith("sslmode=")) {
                return true;
            }
        }
        return false;
    }

    private static String stripSslMode(String jdbcUrl) {
        int queryStart = jdbcUrl.indexOf('?');
        if (queryStart < 0) {
            return jdbcUrl;
        }
        String base = jdbcUrl.substring(0, queryStart);
        String[] parts = jdbcUrl.substring(queryStart + 1).split("&");
        StringBuilder kept = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank() || part.toLowerCase(Locale.ROOT).startsWith("sslmode=")) {
                continue;
            }
            if (kept.length() > 0) {
                kept.append('&');
            }
            kept.append(part);
        }
        return kept.length() == 0 ? base : base + "?" + kept;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    public record ConvertedDatabaseUrl(String jdbcUrl, String username, String password) {
    }
}
