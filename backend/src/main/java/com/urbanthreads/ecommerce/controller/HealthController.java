package com.urbanthreads.ecommerce.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    public static final String DB_FAILURE_MESSAGE =
            "Database connection failed. Check PostgreSQL is running and .env values are correct.";

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/db")
    public ResponseEntity<Map<String, Object>> checkDatabaseHealth() {
        Map<String, Object> body = new LinkedHashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            boolean ok = rs.next();
            String productName = conn.getMetaData().getDatabaseProductName();
            body.put("connected", ok);
            body.put("status", ok ? "UP" : "DOWN");
            body.put("database", productName != null ? productName : "PostgreSQL");
            body.put("message", ok ? "Database connected" : DB_FAILURE_MESSAGE);
            return ResponseEntity.status(ok ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
        } catch (Exception ex) {
            log.warn("DB health check failed without exposing credentials: {}", ex.getClass().getSimpleName());
            body.put("connected", false);
            body.put("status", "DOWN");
            body.put("message", DB_FAILURE_MESSAGE);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
        }
    }
}
