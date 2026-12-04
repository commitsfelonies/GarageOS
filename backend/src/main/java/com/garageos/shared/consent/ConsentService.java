package com.garageos.shared.consent;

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
 * Records explicit DPDP / user consent grants before external data imports or third-party lookups.
 */
@Service
public class ConsentService {

    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;
    private final ObjectProvider<EntityManager> entityManagerProvider;

    public ConsentService(
        ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
        ObjectProvider<EntityManager> entityManagerProvider
    ) {
        this.jdbcTemplateProvider = jdbcTemplateProvider;
        this.entityManagerProvider = entityManagerProvider;
    }

    public UUID recordConsent(
        UUID accountId,
        UUID userId,
        UUID vehicleId,
        String consentType,
        String purpose,
        String sourceMetadata
    ) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            EntityManager em = entityManagerProvider.getIfAvailable();
            if (em != null) {
                em.flush();
            }
        }

        UUID id = UUID.randomUUID();
        JdbcTemplate jdbc = jdbcTemplateProvider.getIfAvailable();
        if (jdbc == null) {
            return id;
        }

        jdbc.update(
            """
            INSERT INTO consent_grants (id, account_id, user_id, vehicle_id, consent_type, purpose, source_metadata)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            id,
            accountId,
            userId,
            vehicleId,
            consentType,
            purpose,
            sourceMetadata
        );
        return id;
    }

    public List<ConsentGrantRecord> listForAccount(UUID accountId, int limit) {
        JdbcTemplate jdbc = jdbcTemplateProvider.getIfAvailable();
        if (jdbc == null) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return jdbc.query(
            """
            SELECT id, account_id, user_id, vehicle_id, consent_type, purpose, source_metadata, granted_at
            FROM consent_grants
            WHERE account_id = ?
            ORDER BY granted_at DESC
            LIMIT ?
            """,
            (rs, rowNum) -> {
                Timestamp ts = rs.getTimestamp("granted_at");
                return new ConsentGrantRecord(
                    UUID.fromString(rs.getString("id")),
                    UUID.fromString(rs.getString("account_id")),
                    rs.getObject("user_id") != null ? UUID.fromString(rs.getString("user_id")) : null,
                    rs.getObject("vehicle_id") != null ? UUID.fromString(rs.getString("vehicle_id")) : null,
                    rs.getString("consent_type"),
                    rs.getString("purpose"),
                    rs.getString("source_metadata"),
                    ts != null ? ts.toInstant() : Instant.now()
                );
            },
            accountId,
            safeLimit
        );
    }

    public record ConsentGrantRecord(
        UUID id,
        UUID accountId,
        UUID userId,
        UUID vehicleId,
        String consentType,
        String purpose,
        String sourceMetadata,
        Instant grantedAt
    ) {
    }
}
