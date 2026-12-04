package com.garageos.reminders.internal;

import com.garageos.reminders.ReminderStatus;
import com.garageos.reminders.ReminderType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface MaintenanceReminderRepository extends JpaRepository<MaintenanceReminderEntity, UUID> {

    List<MaintenanceReminderEntity> findAllByVehicleIdOrderByCreatedAtDesc(UUID vehicleId);

    List<MaintenanceReminderEntity> findAllByVehicleIdAndStatusIn(UUID vehicleId, Collection<ReminderStatus> statuses);

    List<MaintenanceReminderEntity> findAllByVehicleIdInAndStatusInOrderByDueDateAsc(
        Collection<UUID> vehicleIds,
        Collection<ReminderStatus> statuses
    );

    List<MaintenanceReminderEntity> findAllByStatusIn(Collection<ReminderStatus> statuses);

    List<MaintenanceReminderEntity> findAllByVehicleIdAndReminderTypeAndStatusIn(
        UUID vehicleId,
        ReminderType reminderType,
        Collection<ReminderStatus> statuses
    );
}
