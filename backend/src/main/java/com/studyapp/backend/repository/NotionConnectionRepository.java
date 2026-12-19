package com.studyapp.backend.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class NotionConnectionRepository {
    private static final RowMapper<NotionConnection> CONNECTION_MAPPER = (resultSet, row) -> new NotionConnection(
            resultSet.getString("id"), resultSet.getString("access_token_ciphertext"),
            resultSet.getString("refresh_token_ciphertext"), resultSet.getString("bot_id"),
            resultSet.getString("workspace_id"), resultSet.getString("workspace_name"),
            resultSet.getString("owner_name"), resultSet.getString("owner_email"));

    private final JdbcTemplate jdbcTemplate;

    public NotionConnectionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void createAuthorizationState(String stateHash, String userId, Instant now, Instant expiresAt) {
        // A new attempt supersedes links that the same account has not opened yet.
        this.jdbcTemplate.update("""
                DELETE FROM notion_oauth_states WHERE expires_at <= ? OR (user_id = ? AND status = 'PENDING')
                """, Timestamp.from(now), userId);
        this.jdbcTemplate.update("""
                INSERT INTO notion_oauth_states (state_hash, user_id, status, expires_at)
                VALUES (?, ?, 'PENDING', ?)
                """, stateHash, userId, Timestamp.from(expiresAt));
    }

    public boolean claimAuthorizationState(String stateHash, Instant now) {
        return this.jdbcTemplate.update("""
                UPDATE notion_oauth_states SET status = 'PROCESSING'
                WHERE state_hash = ? AND status = 'PENDING' AND expires_at > ?
                """, stateHash, Timestamp.from(now)) == 1;
    }

    public Optional<String> authorizationStateUser(String stateHash) {
        return this.jdbcTemplate.queryForList("SELECT user_id FROM notion_oauth_states WHERE state_hash = ?",
                String.class, stateHash).stream().findFirst();
    }

    public Optional<AuthorizationState> authorizationState(String stateHash, String userId) {
        return this.jdbcTemplate.query("""
                SELECT status, connection_id, expires_at FROM notion_oauth_states
                WHERE state_hash = ? AND user_id = ?
                """, (resultSet, row) -> new AuthorizationState(resultSet.getString("status"),
                resultSet.getString("connection_id"), resultSet.getTimestamp("expires_at").toInstant()),
                stateHash, userId).stream().findFirst();
    }

    public void finishAuthorizationState(String stateHash, String status, String connectionId) {
        this.jdbcTemplate.update("UPDATE notion_oauth_states SET status = ?, connection_id = ? WHERE state_hash = ?",
                status, connectionId, stateHash);
    }

    public List<NotionConnection> listConnections(String userId) {
        return this.jdbcTemplate.query("""
                SELECT * FROM notion_connections WHERE user_id = ? ORDER BY created_at, id
                """, CONNECTION_MAPPER, userId);
    }

    public Optional<NotionConnection> findConnection(String userId, String connectionId) {
        return this.jdbcTemplate.query("SELECT * FROM notion_connections WHERE user_id = ? AND id = ?",
                CONNECTION_MAPPER, userId, connectionId).stream().findFirst();
    }

    public Optional<NotionConnection> findConnectionForUpdate(String userId, String connectionId) {
        return this.jdbcTemplate.query("SELECT * FROM notion_connections WHERE user_id = ? AND id = ? FOR UPDATE",
                CONNECTION_MAPPER, userId, connectionId).stream().findFirst();
    }

    /** Keeps the connection ID when the same Notion authorization is renewed by this account. */
    public String saveConnection(String userId, NotionConnection connection) {
        Optional<String> existingId = this.jdbcTemplate.queryForList("""
                SELECT id FROM notion_connections WHERE user_id = ? AND bot_id = ? FOR UPDATE
                """, String.class, userId, connection.botId()).stream().findFirst();

        if (existingId.isPresent()) {
            this.jdbcTemplate.update("""
                    UPDATE notion_connections SET access_token_ciphertext = ?, refresh_token_ciphertext = ?,
                        workspace_id = ?, workspace_name = ?, owner_name = ?, owner_email = ?,
                        updated_at = CURRENT_TIMESTAMP WHERE user_id = ? AND id = ?
                    """, connection.accessTokenCiphertext(), connection.refreshTokenCiphertext(),
                    connection.workspaceId(), connection.workspaceName(), connection.ownerName(),
                    connection.ownerEmail(), userId, existingId.get());
            return existingId.get();
        }

        this.jdbcTemplate.update("""
                INSERT INTO notion_connections (id, user_id, access_token_ciphertext, refresh_token_ciphertext,
                    bot_id, workspace_id, workspace_name, owner_name, owner_email)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, connection.id(), userId, connection.accessTokenCiphertext(),
                connection.refreshTokenCiphertext(), connection.botId(), connection.workspaceId(),
                connection.workspaceName(), connection.ownerName(), connection.ownerEmail());
        return connection.id();
    }

    public void updateTokens(String userId, String connectionId, String accessTokenCiphertext,
            String refreshTokenCiphertext) {
        this.jdbcTemplate.update("""
                UPDATE notion_connections SET access_token_ciphertext = ?, refresh_token_ciphertext = ?,
                    updated_at = CURRENT_TIMESTAMP WHERE user_id = ? AND id = ?
                """, accessTokenCiphertext, refreshTokenCiphertext, userId, connectionId);
    }

    public void deleteConnection(String userId, String connectionId) {
        this.jdbcTemplate.update("DELETE FROM notion_connections WHERE user_id = ? AND id = ?", userId, connectionId);
    }

    public boolean authorizationInUse(String botId) {
        return Boolean.TRUE.equals(this.jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM notion_connections WHERE bot_id = ?)", Boolean.class, botId));
    }

    public record AuthorizationState(String status, String connectionId, Instant expiresAt) {}

    public record NotionConnection(
            String id,
            String accessTokenCiphertext,
            String refreshTokenCiphertext,
            String botId,
            String workspaceId,
            String workspaceName,
            String ownerName,
            String ownerEmail
    ) {}
}
