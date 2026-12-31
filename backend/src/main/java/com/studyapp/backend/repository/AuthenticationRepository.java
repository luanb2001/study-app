package com.studyapp.backend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

@Repository
public class AuthenticationRepository {
    private final JdbcTemplate jdbcTemplate;

    public AuthenticationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertUser(String id, String email, String passwordHash) {
        this.jdbcTemplate.update("""
                INSERT INTO app_users (id, email, password_hash, email_verified)
                VALUES (?, ?, ?, FALSE)
                """, id, email, passwordHash);
    }

    public Optional<UserAccount> userByEmailForUpdate(String email) {
        return this.jdbcTemplate.query("""
                SELECT id, email, password_hash, email_verified
                FROM app_users WHERE email = ? FOR UPDATE
                """, (rs, row) -> new UserAccount(
                rs.getString("id"), rs.getString("email"), rs.getString("password_hash"),
                rs.getBoolean("email_verified")), email).stream().findFirst();

    }

    public boolean accountExists(String userId) {
        return Boolean.TRUE.equals(this.jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM app_users WHERE id = ?)", Boolean.class, userId));
    }

    public void saveDeletionReceipt(String receiptHash) {
        this.jdbcTemplate.update("INSERT INTO account_deletion_receipts (receipt_hash) VALUES (?)", receiptHash);
    }

    public boolean hasDeletionReceipt(String receiptHash) {
        return Boolean.TRUE.equals(this.jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM account_deletion_receipts WHERE receipt_hash = ?)",
                Boolean.class, receiptHash));
    }

    public void deleteAccount(String userId) {
        // Remove the sync receipts before their events, and events before their versions.
        this.jdbcTemplate.update("DELETE FROM applied_sync_changes WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM sync_change_log WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM sync_entity_versions WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM study_entries WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM scheduled_studies WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM review_schedules WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM subject_notion_sources WHERE user_id = ?", userId);
        this.jdbcTemplate.update("DELETE FROM refresh_tokens WHERE user_id = ?", userId);
        this.deleteActionCodesForUser(userId);
        this.jdbcTemplate.update("DELETE FROM app_users WHERE id = ?", userId);
    }

    public Optional<ActionCodeOwner> actionCodeOwnerForUpdate(String email) {

        return this.jdbcTemplate.query("""
                SELECT id, email_verified FROM app_users WHERE email = ? FOR UPDATE
                """, (rs, row) -> new ActionCodeOwner(rs.getString("id"), rs.getBoolean("email_verified")),
                email).stream().findFirst();

    }

    public void markEmailVerified(String userId) {
        this.jdbcTemplate.update("UPDATE app_users SET email_verified = TRUE WHERE id = ?", userId);
    }

    public void updatePassword(String userId, String passwordHash) {
        this.jdbcTemplate.update("UPDATE app_users SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }

    public void revokeRefreshTokensForUser(String userId) {
        this.jdbcTemplate.update("UPDATE refresh_tokens SET revoked = TRUE WHERE user_id = ?", userId);
    }

    public void deleteActionCodesForUser(String userId) {
        this.jdbcTemplate.update("DELETE FROM auth_action_tokens WHERE user_id = ?", userId);
    }

    public void deleteActionCodesForUserAndPurpose(String userId, String purpose) {
        this.jdbcTemplate.update("DELETE FROM auth_action_tokens WHERE user_id = ? AND purpose = ?",
                userId, purpose);
    }

    public void deleteActionCode(String id) {
        this.jdbcTemplate.update("DELETE FROM auth_action_tokens WHERE id = ?", id);
    }

    public void deleteOtherActionCodes(String userId, String purpose, String keptId) {
        this.jdbcTemplate.update("DELETE FROM auth_action_tokens WHERE user_id = ? AND purpose = ? AND id <> ?",
                userId, purpose, keptId);
    }

    public void deleteUnverifiedAccount(String userId) {
        // Lock the owner first, so the code cannot be confirmed between the two deletions.
        boolean unverified = this.jdbcTemplate.queryForList(
                "SELECT email_verified FROM app_users WHERE id = ? FOR UPDATE", Boolean.class, userId).contains(false);

        if (unverified) {
            this.deleteActionCodesForUser(userId);
            this.jdbcTemplate.update("DELETE FROM app_users WHERE id = ?", userId);
        }

    }

    public Optional<RefreshAccount> refreshAccountForUpdate(String tokenHash) {
        // Lock the same owner before either rotation or logout reads the token family.
        this.jdbcTemplate.queryForList("""
                SELECT id FROM app_users WHERE id = (SELECT user_id FROM refresh_tokens WHERE token_hash = ?) FOR UPDATE
                """, String.class, tokenHash);


        return this.jdbcTemplate.query("""
                SELECT t.user_id, t.expires_at, t.revoked, u.email, u.email_verified, COALESCE(t.session_id, t.token_hash) AS session_id
                FROM refresh_tokens t JOIN app_users u ON u.id = t.user_id
                WHERE t.token_hash = ?
                """, (rs, row) -> new RefreshAccount(
                rs.getString("user_id"), rs.getTimestamp("expires_at").toInstant(),
                rs.getBoolean("revoked"), rs.getString("email"),
                rs.getBoolean("email_verified"), rs.getString("session_id")), tokenHash).stream().findFirst();

    }

    public void revokeRefreshToken(String tokenHash) {
        this.jdbcTemplate.update("UPDATE refresh_tokens SET revoked = TRUE WHERE token_hash = ?", tokenHash);
    }

    public void revokeSession(String userId, String sessionId) {
        this.jdbcTemplate.update("""
                UPDATE refresh_tokens SET revoked = TRUE
                WHERE user_id = ? AND COALESCE(session_id, token_hash) = ?
                """, userId, sessionId);
    }

    public void deleteExpiredRefreshTokens(String userId, Instant now) {
        this.jdbcTemplate.update("""
                DELETE FROM refresh_tokens old WHERE old.user_id = ? AND old.expires_at <= ?
                  AND NOT EXISTS (
                    SELECT 1 FROM refresh_tokens live
                    WHERE live.user_id = old.user_id AND live.revoked = FALSE AND live.expires_at > ?
                      AND COALESCE(live.session_id, live.token_hash) = COALESCE(old.session_id, old.token_hash)
                  )
                """, userId, Timestamp.from(now), Timestamp.from(now));
    }

    public void insertRefreshToken(String tokenHash, String userId, Instant expiresAt, String sessionId) {
        this.jdbcTemplate.update("""
                INSERT INTO refresh_tokens (token_hash, user_id, expires_at, session_id)
                VALUES (?, ?, ?, ?)
                """, tokenHash, userId, Timestamp.from(expiresAt), sessionId);
    }

    public void deleteExpiredActionCodes(Instant now) {
        this.jdbcTemplate.update("DELETE FROM auth_action_tokens WHERE expires_at <= ?", Timestamp.from(now));
    }

    public boolean hasRecentlyIssuedActionCode(
            String userId, String purpose, Instant createdAfter) {
        Integer count = this.jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM auth_action_tokens
                WHERE user_id = ? AND purpose = ? AND created_at > ?
                """, Integer.class, userId, purpose, Timestamp.from(createdAfter));
        return count != null && count > 0;
    }

    public void insertActionCode(
            String id, String userId, String purpose, String tokenHash, Instant expiresAt) {
        this.jdbcTemplate.update("""
                INSERT INTO auth_action_tokens (id, user_id, purpose, token_hash, expires_at)
                VALUES (?, ?, ?, ?, ?)
                """, id, userId, purpose, tokenHash, Timestamp.from(expiresAt));
    }

    public Optional<ActionCode> actionCodeForUpdate(String userId, String purpose) {
        return this.jdbcTemplate.query("""
                SELECT id, token_hash, attempts, expires_at
                FROM auth_action_tokens
                WHERE user_id = ? AND purpose = ?
                ORDER BY created_at DESC LIMIT 1 FOR UPDATE
                """, (rs, row) -> new ActionCode(
                rs.getString("id"), rs.getString("token_hash"), rs.getInt("attempts"),
                rs.getTimestamp("expires_at").toInstant()), userId, purpose).stream().findFirst();

    }

    public void updateActionCodeAttempts(String id, int attempts) {
        this.jdbcTemplate.update("UPDATE auth_action_tokens SET attempts = ? WHERE id = ?", attempts, id);
    }

    public record UserAccount(String id, String email, String passwordHash, boolean emailVerified) {}

    public record ActionCodeOwner(String id, boolean emailVerified) {}

    public record RefreshAccount(
            String userId, Instant expiresAt, boolean revoked, String email, boolean emailVerified, String sessionId) {}

    public record ActionCode(String id, String tokenHash, int attempts, Instant expiresAt) {}
}
