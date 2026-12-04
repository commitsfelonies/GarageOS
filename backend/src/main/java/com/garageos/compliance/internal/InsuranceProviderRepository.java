package com.garageos.compliance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InsuranceProviderRepository extends JpaRepository<InsuranceProviderEntity, UUID> {

    List<InsuranceProviderEntity> findAllByActiveTrueOrderByDisplayOrderAscDisplayNameAsc();

    Optional<InsuranceProviderEntity> findByCodeIgnoreCase(String code);
}
