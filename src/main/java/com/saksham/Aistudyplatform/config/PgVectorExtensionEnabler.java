package com.saksham.Aistudyplatform.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sql.DataSource;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

@Component
public class PgVectorExtensionEnabler implements BeanPostProcessor {

    private final AtomicBoolean enabled = new AtomicBoolean(false);

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName)
            throws BeansException {
        if (bean instanceof DataSource dataSource && enabled.compareAndSet(false, true)) {
            enableVectorExtension(dataSource);
        }
        return bean;
    }

    private void enableVectorExtension(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
        } catch (SQLException createFailed) {
            if (!vectorExtensionPresent(dataSource)) {
                throw new IllegalStateException(
                        "PostgreSQL pgvector extension is required. Run CREATE EXTENSION vector;",
                        createFailed);
            }
        }
    }

    private boolean vectorExtensionPresent(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet resultSet = statement.executeQuery(
                        "SELECT 1 FROM pg_extension WHERE extname = 'vector'")) {
            return resultSet.next();
        } catch (SQLException ignored) {
            return false;
        }
    }
}
