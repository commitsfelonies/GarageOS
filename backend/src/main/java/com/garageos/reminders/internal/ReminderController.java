package com.garageos.reminders.internal;

import com.garageos.reminders.ReminderType;
import com.garageos.reminders.TriggerMode;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class ReminderController {

    private final ReminderService reminderService;

    ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping("/vehicles/{vehicleId}/reminders")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<ReminderService.ReminderResponse> listVehicleReminders(@PathVariable UUID vehicleId) {
        return reminderService.listVehicleReminders(vehicleId);
    }

    @PostMapping("/vehicles/{vehicleId}/reminders")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<ReminderService.ReminderResponse> createReminder(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody CreateReminderRequest request
    ) {
        ReminderService.ReminderResponse created = reminderService.createReminder(
            vehicleId,
            new ReminderService.CreateReminderCommand(
                request.title(),
                request.reminderType(),
                request.triggerMode(),
                request.intervalDistance(),
                request.intervalDays(),
                request.dueOdometer(),
                request.dueDate()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/reminders/{reminderId}")
    ReminderService.ReminderResponse updateReminderStatus(
        @PathVariable UUID reminderId,
        @Valid @RequestBody UpdateReminderRequest request
    ) {
        return reminderService.updateReminderStatus(
            SecurityUtils.requireCurrentUserId(),
            reminderId,
            new ReminderService.UpdateReminderActionCommand(
                request.action(),
                request.snoozeDays(),
                request.snoozeDistance()
            )
        );
    }

    @GetMapping("/accounts/{accountId}/reminders/upcoming")
    List<ReminderService.ReminderResponse> listUpcomingAccountReminders(@PathVariable UUID accountId) {
        return reminderService.listUpcomingAccountReminders(SecurityUtils.requireCurrentUserId(), accountId);
    }

    record CreateReminderRequest(
        @NotBlank @Size(max = 150) String title,
        @NotNull ReminderType reminderType,
        @NotNull TriggerMode triggerMode,
        @Min(1) Long intervalDistance,
        @Min(1) Integer intervalDays,
        @Min(0) Long dueOdometer,
        LocalDate dueDate
    ) {
    }

    record UpdateReminderRequest(
        @NotNull ReminderService.ReminderAction action,
        @Min(1) Integer snoozeDays,
        @Min(1) Long snoozeDistance
    ) {
    }
}
