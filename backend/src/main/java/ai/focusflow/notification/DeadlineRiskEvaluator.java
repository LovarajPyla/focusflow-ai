package ai.focusflow.notification;

import ai.focusflow.task.TaskStatus;
import ai.focusflow.task.TaskSummaryPort.TaskSummary;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class DeadlineRiskEvaluator {
    public static final int LOOKAHEAD_DAYS = 2;

    public record EvaluatedAlert(String severity, String message) {}

    public Optional<EvaluatedAlert> evaluate(TaskSummary task, LocalDate today) {
        if (task.status() == TaskStatus.DONE || task.dueDate() == null) {
            return Optional.empty();
        }
        long daysUntilDue = ChronoUnit.DAYS.between(today, task.dueDate());
        if (daysUntilDue < 0) {
            return Optional.of(new EvaluatedAlert("OVERDUE", "Task is overdue: " + task.title()));
        }
        if (daysUntilDue <= 1) {
            return Optional.of(new EvaluatedAlert("URGENT", "Deadline approaching in " + daysUntilDue + " day(s): " + task.title()));
        }
        if (daysUntilDue <= LOOKAHEAD_DAYS) {
            return Optional.of(new EvaluatedAlert("UPCOMING", "Deadline approaching in " + daysUntilDue + " day(s): " + task.title()));
        }
        return Optional.empty();
    }
}
