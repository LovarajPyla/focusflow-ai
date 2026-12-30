package ai.focusflow.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ai.focusflow.auth.UserPreferencePort;
import ai.focusflow.task.Priority;
import ai.focusflow.task.TaskStatus;
import ai.focusflow.task.TaskSummaryPort;
import ai.focusflow.task.TaskSummaryPort.TaskSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class DeadlineRiskEvaluatorAndGuardianTest {
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-30T20:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @Test
    void evaluatesSeverityBandsCorrectly() {
        DeadlineRiskEvaluator evaluator = new DeadlineRiskEvaluator();

        assertThat(evaluator.evaluate(task("1", TaskStatus.TODO, TODAY.minusDays(1)), TODAY))
                .get().extracting(DeadlineRiskEvaluator.EvaluatedAlert::severity).isEqualTo("OVERDUE");
        assertThat(evaluator.evaluate(task("2", TaskStatus.IN_PROGRESS, TODAY), TODAY))
                .get().extracting(DeadlineRiskEvaluator.EvaluatedAlert::severity).isEqualTo("URGENT");
        assertThat(evaluator.evaluate(task("3", TaskStatus.TODO, TODAY.plusDays(1)), TODAY))
                .get().extracting(DeadlineRiskEvaluator.EvaluatedAlert::severity).isEqualTo("URGENT");
        assertThat(evaluator.evaluate(task("4", TaskStatus.TODO, TODAY.plusDays(2)), TODAY))
                .get().extracting(DeadlineRiskEvaluator.EvaluatedAlert::severity).isEqualTo("UPCOMING");
        assertThat(evaluator.evaluate(task("5", TaskStatus.TODO, TODAY.plusDays(3)), TODAY)).isEmpty();
        assertThat(evaluator.evaluate(task("6", TaskStatus.DONE, TODAY.minusDays(1)), TODAY)).isEmpty();
        assertThat(evaluator.evaluate(task("7", TaskStatus.TODO, null), TODAY)).isEmpty();
    }

    @Test
    void guardianUsesPortSkipsDuplicatesHandlesReplicaRaceAndRespectsUserTimezone() {
        TaskSummaryPort port = mock(TaskSummaryPort.class);
        DeadlineAlertRepository repo = mock(DeadlineAlertRepository.class);
        UserPreferencePort prefs = mock(UserPreferencePort.class);
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        DeadlineGuardian guardian = new DeadlineGuardian(port, repo, new DeadlineRiskEvaluator(), prefs, clock);

        // At 2026-12-30T20:00Z, Asia/Kolkata (UTC+5:30) is already 2026-12-31.
        when(prefs.timezoneForUser("owner-ist")).thenReturn(ZoneId.of("Asia/Kolkata"));
        when(prefs.timezoneForUser("owner-utc")).thenReturn(ZoneOffset.UTC);

        TaskSummary istOverdue = new TaskSummary("t-ist", "owner-ist", "IST task", Priority.HIGH, TaskStatus.TODO, TODAY, 30);
        TaskSummary existing = new TaskSummary("t2", "owner-utc", "Existing", Priority.HIGH, TaskStatus.TODO, TODAY, 30);
        TaskSummary raced = new TaskSummary("t3", "owner-utc", "Raced", Priority.HIGH, TaskStatus.TODO, TODAY.plusDays(2), 30);

        when(port.findOpenTasksDueBy(TODAY.plusDays(3))).thenReturn(List.of(istOverdue, existing, raced));
        when(repo.existsByTaskIdAndSeverity("t-ist", "OVERDUE")).thenReturn(false);
        when(repo.existsByTaskIdAndSeverity("t2", "URGENT")).thenReturn(true);
        when(repo.existsByTaskIdAndSeverity("t3", "UPCOMING")).thenReturn(false);
        when(repo.save(any(DeadlineAlert.class)))
                .thenAnswer(inv -> inv.getArgument(0))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        int created = guardian.scan();

        assertThat(created).isEqualTo(1);
        verify(port).findOpenTasksDueBy(TODAY.plusDays(3));
        verify(repo).existsByTaskIdAndSeverity("t-ist", "OVERDUE");
        verify(repo, never()).findAll();
    }

    private TaskSummary task(String id, TaskStatus status, LocalDate dueDate) {
        return new TaskSummary(id, "owner-1", "Task " + id, Priority.HIGH, status, dueDate, 30);
    }
}
