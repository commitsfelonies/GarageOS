package com.garageos.reminders.internal;

import com.garageos.garage.VehicleAccessApi;
import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.reminders.ReminderReadApi;
import com.garageos.reminders.ReminderStatus;
import com.garageos.reminders.ReminderType;
import com.garageos.reminders.TriggerMode;
import com.garageos.shared.web.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ReminderService implements ReminderReadApi {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final int COMPLIANCE_ALERT_WINDOW_DAYS = 15;
    private static final List<ReminderStatus> OPEN_STATUSES = List.of(
        ReminderStatus.ACTIVE,
        ReminderStatus.DUE,
        ReminderStatus.SNOOZED
    );

    private final MaintenanceReminderRepository reminderRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final AccountAccessApi accountAccessApi;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    ReminderService(
        MaintenanceReminderRepository reminderRepository,
        VehicleAccessApi vehicleAccessApi,
        AccountAccessApi accountAccessApi,
        ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.reminderRepository = reminderRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.accountAccessApi = accountAccessApi;
        this.mailSenderProvider = mailSenderProvider;
    }

    @Override
    public ReminderCounts countOpenRemindersForAccount(UUID accountId) {
        List<VehicleAccessApi.VehicleSummary> vehicles = vehicleAccessApi.findActiveVehiclesByAccount(accountId);
        if (vehicles.isEmpty()) {
            return new ReminderCounts(0, 0, 0);
        }
        List<UUID> vehicleIds = vehicles.stream().map(VehicleAccessApi.VehicleSummary::id).toList();
        List<MaintenanceReminderEntity> open = reminderRepository
            .findAllByVehicleIdInAndStatusInOrderByDueDateAsc(vehicleIds, OPEN_STATUSES);

        int dueCount = 0;
        int expiringCompliance = 0;
        LocalDate cutoff = LocalDate.now().plusDays(COMPLIANCE_ALERT_WINDOW_DAYS);
        for (MaintenanceReminderEntity r : open) {
            if (r.getStatus() == ReminderStatus.DUE) {
                dueCount++;
            }
            if (isComplianceType(r.getReminderType()) && r.getDueDate() != null && !r.getDueDate().isAfter(cutoff)) {
                expiringCompliance++;
            }
        }
        return new ReminderCounts(open.size(), dueCount, expiringCompliance);
    }

    @Override
    public VehicleReminderSummary summarizeVehicleReminders(UUID vehicleId) {
        List<MaintenanceReminderEntity> open = reminderRepository.findAllByVehicleIdOrderByCreatedAtDesc(vehicleId)
            .stream()
            .filter(r -> OPEN_STATUSES.contains(r.getStatus()))
            .toList();
        int active = 0;
        int due = 0;
        int dueMaintenance = 0;
        for (MaintenanceReminderEntity r : open) {
            if (r.getStatus() == ReminderStatus.DUE) {
                due++;
                if (r.getReminderType() == ReminderType.MAINTENANCE) {
                    dueMaintenance++;
                }
            } else {
                active++;
            }
        }
        return new VehicleReminderSummary(active, due, dueMaintenance);
    }

    @Override
    public List<ReminderExportRecord> listRemindersForExport(UUID vehicleId) {
        return reminderRepository.findAllByVehicleIdOrderByCreatedAtDesc(vehicleId)
            .stream()
            .map(r -> new ReminderExportRecord(
                r.getId(),
                r.getVehicleId(),
                r.getTitle(),
                r.getReminderType(),
                r.getTriggerMode(),
                r.getDueOdometer(),
                r.getDueDate(),
                r.getStatus()
            ))
            .toList();
    }

    List<ReminderResponse> listVehicleReminders(UUID vehicleId) {
        VehicleAccessApi.VehicleSummary vehicle = vehicleAccessApi.findVehicleSummary(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        Double dailyKm = estimateDailyDistance(vehicleId);

        return reminderRepository.findAllByVehicleIdOrderByCreatedAtDesc(vehicleId)
            .stream()
            .map(r -> ReminderResponse.from(r, vehicle, dailyKm))
            .toList();
    }

    List<ReminderResponse> listUpcomingAccountReminders(UUID userId, UUID accountId) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }

        List<VehicleAccessApi.VehicleSummary> vehicles = vehicleAccessApi.findActiveVehiclesByAccount(accountId);
        if (vehicles.isEmpty()) {
            return List.of();
        }

        Map<UUID, VehicleAccessApi.VehicleSummary> byVehicleId = new HashMap<>();
        Map<UUID, Double> dailyKmByVehicle = new HashMap<>();
        for (VehicleAccessApi.VehicleSummary v : vehicles) {
            byVehicleId.put(v.id(), v);
            dailyKmByVehicle.put(v.id(), estimateDailyDistance(v.id()));
        }

        return reminderRepository
            .findAllByVehicleIdInAndStatusInOrderByDueDateAsc(byVehicleId.keySet(), OPEN_STATUSES)
            .stream()
            .map(r -> ReminderResponse.from(r, byVehicleId.get(r.getVehicleId()), dailyKmByVehicle.get(r.getVehicleId())))
            .toList();
    }

    @Transactional
    ReminderResponse createReminder(UUID vehicleId, CreateReminderCommand cmd) {
        VehicleAccessApi.VehicleSummary vehicle = vehicleAccessApi.findVehicleSummary(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        validateTriggerFields(cmd.triggerMode(), cmd.dueOdometer(), cmd.dueDate());

        ReminderStatus initialStatus = isReminderDue(
            cmd.reminderType(),
            cmd.triggerMode(),
            cmd.dueOdometer(),
            cmd.dueDate(),
            vehicle.currentOdometer(),
            LocalDate.now()
        ) ? ReminderStatus.DUE : ReminderStatus.ACTIVE;

        MaintenanceReminderEntity saved = reminderRepository.save(new MaintenanceReminderEntity(
            vehicleId,
            cmd.title(),
            cmd.reminderType(),
            cmd.triggerMode(),
            cmd.intervalDistance(),
            cmd.intervalDays(),
            cmd.dueOdometer(),
            cmd.dueDate(),
            initialStatus
        ));

        return ReminderResponse.from(saved, vehicle, estimateDailyDistance(vehicleId));
    }

    @Transactional
    ReminderResponse updateReminderStatus(UUID userId, UUID reminderId, UpdateReminderActionCommand cmd) {
        MaintenanceReminderEntity reminder = reminderRepository.findById(reminderId)
            .orElseThrow(() -> DomainException.notFound("Reminder not found"));

        if (!vehicleAccessApi.hasVehicleAccess(userId, reminder.getVehicleId(), AccessLevel.WRITE)) {
            throw DomainException.forbidden("You do not have permission to update this reminder");
        }

        VehicleAccessApi.VehicleSummary vehicle = vehicleAccessApi.findVehicleSummary(reminder.getVehicleId())
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        switch (cmd.action()) {
            case COMPLETE -> {
                reminder.setStatus(ReminderStatus.COMPLETED);
                reminderRepository.save(reminder);
                scheduleNextRecurringReminder(reminder, vehicle.currentOdometer());
            }
            case SNOOZE -> {
                int snoozeDays = cmd.snoozeDays() != null ? cmd.snoozeDays() : 7;
                long snoozeDistance = cmd.snoozeDistance() != null ? cmd.snoozeDistance() : 500L;
                LocalDate nextDate = reminder.getDueDate() != null
                    ? LocalDate.now().plusDays(snoozeDays)
                    : null;
                Long nextOdometer = reminder.getDueOdometer() != null
                    ? Math.max(vehicle.currentOdometer(), reminder.getDueOdometer()) + snoozeDistance
                    : null;
                reminder.snooze(nextDate, nextOdometer);
                reminderRepository.save(reminder);
            }
            case DISMISS -> {
                reminder.setStatus(ReminderStatus.DISMISSED);
                reminderRepository.save(reminder);
            }
        }

        return ReminderResponse.from(reminder, vehicle);
    }

    @Transactional
    public void evaluateForVehicleOdometer(UUID vehicleId, long currentOdometer) {
        List<MaintenanceReminderEntity> open = reminderRepository.findAllByVehicleIdAndStatusIn(
            vehicleId,
            List.of(ReminderStatus.ACTIVE, ReminderStatus.SNOOZED)
        );
        LocalDate today = LocalDate.now();
        for (MaintenanceReminderEntity reminder : open) {
            if (isReminderDue(
                reminder.getReminderType(),
                reminder.getTriggerMode(),
                reminder.getDueOdometer(),
                reminder.getDueDate(),
                currentOdometer,
                today
            )) {
                reminder.setStatus(ReminderStatus.DUE);
                reminderRepository.save(reminder);
            }
        }
    }

    @Transactional
    public void syncComplianceExpiryReminder(
        UUID vehicleId,
        ReminderType reminderType,
        String title,
        LocalDate expiryDate
    ) {
        List<MaintenanceReminderEntity> existing = reminderRepository
            .findAllByVehicleIdAndReminderTypeAndStatusIn(vehicleId, reminderType, OPEN_STATUSES);

        ReminderStatus status = isReminderDue(
            reminderType,
            TriggerMode.DATE,
            null,
            expiryDate,
            0L,
            LocalDate.now()
        ) ? ReminderStatus.DUE : ReminderStatus.ACTIVE;

        if (existing.isEmpty()) {
            reminderRepository.save(new MaintenanceReminderEntity(
                vehicleId,
                title,
                reminderType,
                TriggerMode.DATE,
                null,
                null,
                null,
                expiryDate,
                status
            ));
        } else {
            MaintenanceReminderEntity latest = existing.getFirst();
            latest.updateDueSchedule(title, expiryDate, status);
            reminderRepository.save(latest);
        }
    }

    @Transactional
    public int evaluateDueReminders(LocalDate today) {
        List<MaintenanceReminderEntity> candidates = reminderRepository.findAllByStatusIn(OPEN_STATUSES);
        Map<UUID, Optional<VehicleAccessApi.VehicleSummary>> vehicleCache = new HashMap<>();
        Map<UUID, List<String>> accountAlertLines = new HashMap<>();
        List<MaintenanceReminderEntity> remindersToMarkNotified = new ArrayList<>();
        Instant now = Instant.now();
        Instant cooldownThreshold = now.minus(24, ChronoUnit.HOURS);

        int dueCount = 0;
        for (MaintenanceReminderEntity reminder : candidates) {
            Optional<VehicleAccessApi.VehicleSummary> vehicleOpt = vehicleCache.computeIfAbsent(
                reminder.getVehicleId(),
                vehicleAccessApi::findVehicleSummary
            );
            if (vehicleOpt.isEmpty()) {
                continue;
            }
            VehicleAccessApi.VehicleSummary vehicle = vehicleOpt.get();

            boolean due = reminder.getStatus() == ReminderStatus.DUE || isReminderDue(
                reminder.getReminderType(),
                reminder.getTriggerMode(),
                reminder.getDueOdometer(),
                reminder.getDueDate(),
                vehicle.currentOdometer(),
                today
            );

            if (due) {
                dueCount++;
                if (reminder.getStatus() != ReminderStatus.DUE) {
                    reminder.setStatus(ReminderStatus.DUE);
                    reminderRepository.save(reminder);
                }

                if (reminder.getLastNotifiedAt() == null || reminder.getLastNotifiedAt().isBefore(cooldownThreshold)) {
                    String line = String.format(
                        "- [%s] %s (%s): %s (due %s%s)",
                        reminder.getReminderType(),
                        vehicle.displayName(),
                        vehicle.registrationNumber(),
                        reminder.getTitle(),
                        reminder.getDueDate() != null ? reminder.getDueDate().toString() : "odometer",
                        reminder.getDueOdometer() != null ? " / " + reminder.getDueOdometer() + " km" : ""
                    );
                    accountAlertLines.computeIfAbsent(vehicle.accountId(), ignored -> new ArrayList<>()).add(line);
                    remindersToMarkNotified.add(reminder);
                }
            }
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender != null && !accountAlertLines.isEmpty()) {
            for (Map.Entry<UUID, List<String>> entry : accountAlertLines.entrySet()) {
                List<String> recipients = accountAccessApi.listAdminEmailsForAccount(entry.getKey());
                if (!recipients.isEmpty()) {
                    sendDigestEmail(mailSender, recipients, entry.getValue());
                }
            }
            for (MaintenanceReminderEntity notified : remindersToMarkNotified) {
                notified.markNotified(now);
            }
            reminderRepository.saveAll(remindersToMarkNotified);
        }

        return dueCount;
    }

    private void sendDigestEmail(JavaMailSender mailSender, List<String> recipients, List<String> lines) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom("noreply@garageos.local");
            message.setTo(recipients.toArray(String[]::new));
            message.setSubject("GarageOS: Upcoming Maintenance & Compliance Alerts");
            message.setText(
                "The following reminders require your attention:\n\n"
                    + String.join("\n", lines)
                    + "\n\nSign in to GarageOS to review, snooze, or mark them completed."
            );
            mailSender.send(message);
        } catch (Exception ex) {
            log.warn("Failed to dispatch GarageOS reminder email digest: {}", ex.getMessage());
        }
    }

    private void scheduleNextRecurringReminder(MaintenanceReminderEntity completed, long currentOdometer) {
        boolean hasDateInterval = completed.getIntervalDays() != null && completed.getIntervalDays() > 0;
        boolean hasDistInterval = completed.getIntervalDistance() != null && completed.getIntervalDistance() > 0;
        if (!hasDateInterval && !hasDistInterval) {
            return;
        }

        LocalDate nextDate = hasDateInterval ? LocalDate.now().plusDays(completed.getIntervalDays()) : null;
        Long nextOdometer = hasDistInterval ? currentOdometer + completed.getIntervalDistance() : null;

        reminderRepository.save(new MaintenanceReminderEntity(
            completed.getVehicleId(),
            completed.getTitle(),
            completed.getReminderType(),
            completed.getTriggerMode(),
            completed.getIntervalDistance(),
            completed.getIntervalDays(),
            nextOdometer,
            nextDate,
            ReminderStatus.ACTIVE
        ));
    }

    private static void validateTriggerFields(TriggerMode mode, Long dueOdometer, LocalDate dueDate) {
        if ((mode == TriggerMode.ODOMETER || mode == TriggerMode.BOTH) && dueOdometer == null) {
            throw DomainException.badRequest("dueOdometer is required for ODOMETER or BOTH trigger mode");
        }
        if ((mode == TriggerMode.DATE || mode == TriggerMode.BOTH) && dueDate == null) {
            throw DomainException.badRequest("dueDate is required for DATE or BOTH trigger mode");
        }
    }

    static boolean isReminderDue(
        ReminderType type,
        TriggerMode mode,
        Long dueOdometer,
        LocalDate dueDate,
        long currentOdometer,
        LocalDate today
    ) {
        boolean odometerDue = (mode == TriggerMode.ODOMETER || mode == TriggerMode.BOTH)
            && dueOdometer != null
            && currentOdometer >= dueOdometer;

        boolean dateDue = false;
        if ((mode == TriggerMode.DATE || mode == TriggerMode.BOTH) && dueDate != null) {
            LocalDate alertCutoff = isComplianceType(type)
                ? today.plusDays(COMPLIANCE_ALERT_WINDOW_DAYS)
                : today;
            dateDue = !dueDate.isAfter(alertCutoff);
        }

        return odometerDue || dateDue;
    }

    private Double estimateDailyDistance(UUID vehicleId) {
        List<VehicleAccessApi.OdometerPoint> points = vehicleAccessApi.listOdometerTimeline(vehicleId);
        if (points == null || points.size() < 2) {
            return null;
        }
        VehicleAccessApi.OdometerPoint first = points.getFirst();
        VehicleAccessApi.OdometerPoint last = points.getLast();
        long days = Duration.between(first.recordedAt(), last.recordedAt()).toDays();
        long delta = last.readingValue() - first.readingValue();
        if (days < 7 || delta <= 0) {
            return null;
        }
        return Math.round((delta / (double) days) * 10.0) / 10.0;
    }

    private static boolean isComplianceType(ReminderType type) {
        return type == ReminderType.INSURANCE_EXPIRY
            || type == ReminderType.PUC_EXPIRY
            || type == ReminderType.REGISTRATION_EXPIRY;
    }

    enum ReminderAction {
        COMPLETE,
        SNOOZE,
        DISMISS
    }

    record CreateReminderCommand(
        String title,
        ReminderType reminderType,
        TriggerMode triggerMode,
        Long intervalDistance,
        Integer intervalDays,
        Long dueOdometer,
        LocalDate dueDate
    ) {
    }

    record UpdateReminderActionCommand(
        ReminderAction action,
        Integer snoozeDays,
        Long snoozeDistance
    ) {
    }

    record ReminderResponse(
        UUID id,
        UUID vehicleId,
        String vehicleDisplayName,
        String registrationNumber,
        long vehicleCurrentOdometer,
        String title,
        ReminderType reminderType,
        TriggerMode triggerMode,
        Long intervalDistance,
        Integer intervalDays,
        Long dueOdometer,
        LocalDate dueDate,
        ReminderStatus status,
        Instant lastNotifiedAt,
        Instant createdAt,
        Double estimatedDailyKm,
        LocalDate predictedDueDateByUsage
    ) {
        static ReminderResponse from(MaintenanceReminderEntity entity, VehicleAccessApi.VehicleSummary vehicle) {
            return from(entity, vehicle, null);
        }

        static ReminderResponse from(
            MaintenanceReminderEntity entity,
            VehicleAccessApi.VehicleSummary vehicle,
            Double estimatedDailyKm
        ) {
            long currentOdo = vehicle != null ? vehicle.currentOdometer() : 0L;
            LocalDate predictedDate = null;
            if (entity.getDueOdometer() != null
                && entity.getDueOdometer() > currentOdo
                && estimatedDailyKm != null
                && estimatedDailyKm > 0.1) {
                long remainingKm = entity.getDueOdometer() - currentOdo;
                long daysRemaining = Math.min(3650L, Math.round(remainingKm / estimatedDailyKm));
                predictedDate = LocalDate.now().plusDays(daysRemaining);
            }
            return new ReminderResponse(
                entity.getId(),
                entity.getVehicleId(),
                vehicle != null ? vehicle.displayName() : null,
                vehicle != null ? vehicle.registrationNumber() : null,
                currentOdo,
                entity.getTitle(),
                entity.getReminderType(),
                entity.getTriggerMode(),
                entity.getIntervalDistance(),
                entity.getIntervalDays(),
                entity.getDueOdometer(),
                entity.getDueDate(),
                entity.getStatus(),
                entity.getLastNotifiedAt(),
                entity.getCreatedAt(),
                estimatedDailyKm,
                predictedDate
            );
        }
    }
}
