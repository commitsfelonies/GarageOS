package com.garageos.expenses.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ExpenseEntryRepository extends JpaRepository<ExpenseEntryEntity, UUID> {

    Optional<ExpenseEntryEntity> findBySourceTypeAndSourceRefId(String sourceType, UUID sourceRefId);

    void deleteBySourceTypeAndSourceRefId(String sourceType, UUID sourceRefId);

    List<ExpenseEntryEntity> findAllByVehicleIdOrderByIncurredDateDescCreatedAtDesc(UUID vehicleId);

    List<ExpenseEntryEntity> findAllByAccountIdOrderByIncurredDateDescCreatedAtDesc(UUID accountId);

    Optional<ExpenseEntryEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);

    boolean existsByVehicleIdAndExternalTxnId(UUID vehicleId, String externalTxnId);
}
