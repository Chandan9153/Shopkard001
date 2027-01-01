package com.urbanthreads.ecommerce.config;

import com.urbanthreads.ecommerce.controller.HealthController;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

import java.sql.SQLException;
import java.util.Locale;

public class DatabaseFailureAnalyzer extends AbstractFailureAnalyzer<Throwable> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, Throwable cause) {
        Throwable cursor = rootFailure;
        while (cursor != null) {
            String msg = cursor.getMessage() != null ? cursor.getMessage().toLowerCase(Locale.ROOT) : "";
            String cls = cursor.getClass().getName().toLowerCase(Locale.ROOT);
            if (cursor instanceof SQLException
                    || cls.contains("communications")
                    || cls.contains("poolinitialization")
                    || cls.contains("cannotgetjdbcconnection")
                    || msg.contains("access denied")
                    || msg.contains("communications link failure")
                    || msg.contains("unable to open jdbc connection")
                    || msg.contains("connection refused")
                    || msg.contains("unknown database")) {
                return new FailureAnalysis(
                        HealthController.DB_FAILURE_MESSAGE,
                        "Ensure PostgreSQL is running and verify DB_HOST, DB_PORT, DB_NAME, DB_USER, and DB_PASSWORD in .env or environment variables.",
                        cause
                );
            }
            cursor = cursor.getCause();
        }
        return null;
    }
}
