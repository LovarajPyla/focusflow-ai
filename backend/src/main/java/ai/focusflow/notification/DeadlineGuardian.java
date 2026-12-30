package ai.focusflow.notification;

import ai.focusflow.task.TaskSummaryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class DeadlineGuardian {
    private final TaskSummaryPort taskPort;
    private final DeadlineAlertRepository alerts;
    private final DeadlineRiskEvaluator evaluator;
    private final Clock clock;

    public DeadlineGuardian(
            TaskSummaryPort taskPort,
            DeadlineAlertRepository alerts,
            DeadlineRiskEvaluator evaluator,
            Clock clock) {
        this.taskPort = taskPort;
        this.alerts = alerts;
        this.evaluator = evaluator;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT30M")
    public int scan() {
        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant();
        LocalDate cutoff = today.plusDays(DeadlineRiskEvaluator.LOOKAHEAD_DAYS);
        int created = 0;

        for (TaskSummaryPort.TaskSummary task : taskPort.findOpenTasksDueBy(cutoff)) {
            var evaluated = evaluator.evaluate(task, today);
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
