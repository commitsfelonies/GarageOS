package com.garageos.reminders.internal;

import com.garageos.reminders.ReminderStatus;
import com.garageos.reminders.ReminderType;
import com.garageos.reminders.TriggerMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "maintenance_reminders")
class MaintenanceReminderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(nullable = false, length = 150)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", nullable = false, length = 40)
    private ReminderType reminderType;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_mode", nullable = false, length = 20)
    private TriggerMode triggerMode;

    @Column(name = "interval_distance")
    private Long intervalDistance;

    @Column(name = "interval_days")
    private Integer intervalDays;

    @Column(name = "due_odometer")
    private Long dueOdometer;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReminderStatus status = ReminderStatus.ACTIVE;

    @Column(name = "last_notified_at")
    private Instant lastNotifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected MaintenanceReminderEntity() {
    }

    MaintenanceReminderEntity(
        UUID vehicleId,
        String title,
        ReminderType reminderType,
        TriggerMode triggerMode,
        Long intervalDistance,
        Integer intervalDays,
        Long dueOdometer,
        LocalDate dueDate,
        ReminderStatus status
    ) {
        this.vehicleId = vehicleId;
        this.title = title.trim();
        this.reminderType = reminderType;
        this.triggerMode = triggerMode;
        this.intervalDistance = intervalDistance;
        this.intervalDays = intervalDays;
        this.dueOdometer = dueOdometer;
        this.dueDate = dueDate;
        this.status = status != null ? status : ReminderStatus.ACTIVE;
    }

    void setStatus(ReminderStatus status) {
        this.status = status;
    }

    void updateDueSchedule(String title, LocalDate dueDate, ReminderStatus status) {
        this.title = title.trim();
        this.dueDate = dueDate;
        this.status = status;
    }

    void snooze(LocalDate nextDueDate, Long nextDueOdometer) {
        if (nextDueDate != null) {
            this.dueDate = nextDueDate;
        }
        if (nextDueOdometer != null) {
            this.dueOdometer = nextDueOdometer;
        }
        this.status = ReminderStatus.SNOOZED;
    }

    void markNotified(Instant at) {
        this.lastNotifiedAt = at;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    String getTitle() {
        return title;
    }

    ReminderType getReminderType() {
        return reminderType;
    }

    TriggerMode getTriggerMode() {
        return triggerMode;
    }

    Long getIntervalDistance() {
        return intervalDistance;
    }

    Integer getIntervalDays() {
        return intervalDays;
    }

    Long getDueOdometer() {
        return dueOdometer;
    }

    LocalDate getDueDate() {
        return dueDate;
    }

    ReminderStatus getStatus() {
        return status;
    }

    Instant getLastNotifiedAt() {
        return lastNotifiedAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
