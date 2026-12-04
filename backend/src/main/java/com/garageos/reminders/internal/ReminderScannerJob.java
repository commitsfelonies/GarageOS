package com.garageos.reminders.internal;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Native Spring Scheduling job protected by PostgreSQL ShedLock.
 */
@Component
class ReminderScannerJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderScannerJob.class);

    private final ReminderService reminderService;

    ReminderScannerJob(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(cron = "${garageos.reminders.scan-cron:0 0 8 * * *}")
    @SchedulerLock(name = "reminderScannerJob", lockAtLeastFor = "PT30S", lockAtMostFor = "PT10M")
    void scanReminders() {
        int dueCount = reminderService.evaluateDueReminders(LocalDate.now());
        log.debug("Reminder scanner completed; active due reminders: {}", dueCount);
    }
}
