package ai.focusflow.task;

import java.time.LocalDate;
import java.util.List;

/**
 * Narrow read-only port exposed by the task slice so other features (notifications, planning)
 * do not couple directly to TaskRepository or the JPA entity.
 */
public interface TaskSummaryPort {
    record TaskSummary(
            String id,
            String ownerId,
            String title,
            Priority priority,
            TaskStatus status,
            LocalDate dueDate,
            int estimatedMinutes) {}

    List<TaskSummary> findByOwner(String ownerId);

    List<TaskSummary> findOpenTasksDueBy(LocalDate cutoffDate);
}
