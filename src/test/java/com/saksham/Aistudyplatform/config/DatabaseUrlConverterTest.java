package com.saksham.Aistudyplatform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DatabaseUrlConverterTest {

    @Test
    void blankUrlKeepsTheLocalDefault() {
        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert("  ");

        assertEquals(DatabaseUrlConverter.LOCAL_JDBC_URL, converted.jdbcUrl());
        assertNull(converted.username());
        assertNull(converted.password());
    }

    @Test
    void localJdbcUrlStaysUnchanged() {
        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert(DatabaseUrlConverter.LOCAL_JDBC_URL);

        assertEquals(DatabaseUrlConverter.LOCAL_JDBC_URL, converted.jdbcUrl());
    }

    @Test
    void renderConnectionStringBecomesJdbcWithSsl() {
        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert(
                        "postgresql://study_user:p%40ss@dpg-example-a:5432/ai_study_platform");

        assertEquals(
                "jdbc:postgresql://dpg-example-a:5432/ai_study_platform?sslmode=require",
                converted.jdbcUrl());
        assertEquals("study_user", converted.username());
        assertEquals("p@ss", converted.password());
    }

    @Test
    void postgresSchemeIsAccepted() {
        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert(
                        "postgres://study_user:secret@db.example.com/ai_study_platform");

        assertEquals(
                "jdbc:postgresql://db.example.com:5432/ai_study_platform?sslmode=require",
                converted.jdbcUrl());
    }

    @Test
    void existingSslModeIsKept() {
        DatabaseUrlConverter.ConvertedDatabaseUrl converted =
                DatabaseUrlConverter.convert(
                        "postgresql://study_user:secret@db.example.com:5432/ai_study_platform?sslmode=require");

        assertEquals(
                "jdbc:postgresql://db.example.com:5432/ai_study_platform?sslmode=require",
                converted.jdbcUrl());
    }

    @Test
    void unsupportedUrlIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> DatabaseUrlConverter.convert("mysql://localhost/ai_study_platform"));
    }
}
