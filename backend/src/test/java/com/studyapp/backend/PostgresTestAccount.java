package com.studyapp.backend;

import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.security.JwtTokenService;
import org.springframework.jdbc.core.JdbcTemplate;

final class PostgresTestAccount {
    private PostgresTestAccount() {}

    static String createToken(JdbcTemplate jdbcTemplate, JwtTokenService jwtTokenService, String id) {
        return "Bearer " + jwtTokenService.createToken(create(jdbcTemplate, id));
    }

    static AccountPrincipal create(JdbcTemplate jdbcTemplate, String id) {
        String email = id + "@example.test";
        jdbcTemplate.update("""
                INSERT INTO app_users (id, email, password_hash, email_verified) VALUES (?, ?, 'test', TRUE)
                """, id, email);
        return new AccountPrincipal(id, email);
    }
}
