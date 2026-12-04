package com.garageos.shared.audit;

import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Append-only security and domain audit logger backed by the audit_logs table.
 */
@Service
public class AuditService {

    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;
    private final ObjectProvider<EntityManager> entityManagerProvider;

    public AuditService(
        ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
        ObjectProvider<EntityManager> entityManagerProvider
    ) {
        this.jdbcTemplateProvider = jdbcTemplateProvider;
        this.entityManagerProvider = entityManagerProvider;
    }

    public void record(
        UUID accountId,
        UUID actorUserId,
        String entityType,
        UUID entityId,
        String action,
        String metadataJson
    ) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            EntityManager em = entityManagerProvider.getIfAvailable();
            if (em != null) {
                // Flush pending JPA inserts (e.g. newly created accounts/users/vehicles) before JDBC FK insert.
                em.flush();
            }
        }

        JdbcTemplate jdbc = jdbcTemplateProvider.getIfAvailable();
        if (jdbc == null) {
            return;
        }
        jdbc.update(
            """
            INSERT INTO audit_logs (account_id, actor_user_id, entity_type, entity_id, action, metadata_json)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            accountId,
            actorUserId,
            entityType,
            entityId,
            action,
            metadataJson
        );
    }

    public List<AuditEntry> listRecentForAccount(UUID accountId, int limit) {
        JdbcTemplate jdbc = jdbcTemplateProvider.getIfAvailable();
        if (jdbc == null) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return jdbc.query(
            """
            SELECT a.id,
                   a.account_id,
                   a.actor_user_id,
                   u.full_name AS actor_name,
                   u.email AS actor_email,
                   a.entity_type,
                   a.entity_id,
                   a.action,
                   a.metadata_json,
                   a.created_at
            FROM audit_logs a
            LEFT JOIN users u ON u.id = a.actor_user_id
            WHERE a.account_id = ?
            ORDER BY a.created_at DESC
            LIMIT ?
            """,
            (rs, rowNum) -> {
                Timestamp ts = rs.getTimestamp("created_at");
                return new AuditEntry(
                    rs.getObject("id", UUID.class),
                    rs.getObject("account_id", UUID.class),
                    rs.getObject("actor_user_id", UUID.class),
                    rs.getString("actor_name"),
                    rs.getString("actor_email"),
                    rs.getString("entity_type"),
                    rs.getObject("entity_id", UUID.class),
                    rs.getString("action"),
                    rs.getString("metadata_json"),
                    ts != null ? ts.toInstant() : Instant.now()
                );
            },
            accountId,
            safeLimit
        );
    }

    public record AuditEntry(
        UUID id,
        UUID accountId,
        UUID actorUserId,
        String actorName,
        String actorEmail,
        String entityType,
        UUID entityId,
        String action,
        String metadataJson,
        Instant createdAt
    ) {
    }
}
