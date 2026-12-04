package com.garageos.assistant.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface AssistantConsultationRepository extends JpaRepository<AssistantConsultationEntity, UUID> {

    List<AssistantConsultationEntity> findAllByVehicleIdOrderByCreatedAtDesc(UUID vehicleId);
}
