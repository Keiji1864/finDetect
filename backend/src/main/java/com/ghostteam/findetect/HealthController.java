package com.ghostteam.findetect;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HealthController {
    private final JdbcTemplate db;

    HealthController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/healthz")
    ResponseEntity<Void> ready() {
        try {
            db.execute("SELECT 1", (PreparedStatementCallback<Void>) statement -> {
                statement.setQueryTimeout(2);
                try (var result = statement.executeQuery()) {
                    result.next();
                }
                return null;
            });
            return ResponseEntity.ok().header("Cache-Control", "no-store").build();
        } catch (DataAccessException failure) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Cache-Control", "no-store").build();
        }
    }
}
