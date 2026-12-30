package ai.focusflow.notification;

import ai.focusflow.auth.UserPreferencePort;
import ai.focusflow.task.TaskSummaryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class DeadlineGuardian {
    private final TaskSummaryPort taskPort;
    private final DeadlineAlertRepository alerts;
    private final DeadlineRiskEvaluator evaluator;
    private final UserPreferencePort userPreferences;
    private final Clock clock;

    public DeadlineGuardian(
            TaskSummaryPort taskPort,
            DeadlineAlertRepository alerts,
            DeadlineRiskEvaluator evaluator,
            UserPreferencePort userPreferences,
            Clock clock) {
        this.taskPort = taskPort;
        this.alerts = alerts;
        this.evaluator = evaluator;
        this.userPreferences = userPreferences;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT30M")
    public int scan() {
        Instant now = clock.instant();
        // Add +1 day buffer so zones up to UTC+14 are included in the candidate window.
        LocalDate cutoff = LocalDate.now(clock).plusDays(DeadlineRiskEvaluator.LOOKAHEAD_DAYS + 1);
        Map<String, ZoneId> zoneCache = new HashMap<>();
        int created = 0;

        for (TaskSummaryPort.TaskSummary task : taskPort.findOpenTasksDueBy(cutoff)) {
            ZoneId zone = zoneCache.computeIfAbsent(task.ownerId(), userPreferences::timezoneForUser);
            LocalDate userToday = LocalDate.now(clock.withZone(zone));
            var evaluated = evaluator.evaluate(task, userToday);
            if (evaluated.isEmpty()) {
                continue;
            }
            String severity = evaluated.get().severity();
            if (alerts.existsByTaskIdAndSeverity(task.id(), severity)) {
                continue;
            }
            try {
                alerts.save(new DeadlineAlert(task.ownerId(), task.id(), evaluated.get().message(), severity, now));
                created++;
            } catch (DataIntegrityViolationException ignored) {
                // Another replica already persisted this (task_id, severity) alert.
            }
        }
        return created;
    }
}
