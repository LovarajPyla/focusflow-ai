package ai.focusflow.planning;

import ai.focusflow.auth.UserPreferencePort;
import ai.focusflow.task.TaskSummaryPort;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanningService {
    private final TaskSummaryPort taskPort;
    private final PlanningPort planningPort;
    private final UserPreferencePort userPreferences;
    private final Clock clock;

    public PlanningService(
            TaskSummaryPort taskPort,
            PlanningPort planningPort,
            UserPreferencePort userPreferences,
            Clock clock) {
        this.taskPort = taskPort;
        this.planningPort = planningPort;
        this.userPreferences = userPreferences;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PlanningPort.PlanResponse planForUser(String ownerId, int availableMinutes, String userGoal) {
        ZoneId userZone = userPreferences.timezoneForUser(ownerId);
        LocalDate userToday = LocalDate.now(clock.withZone(userZone));
        List<PlanningPort.TaskContext> contexts = taskPort.findByOwner(ownerId).stream()
                .map(task -> new PlanningPort.TaskContext(
                        task.title(),
                        task.priority().name(),
                        task.dueDate(),
                        task.estimatedMinutes(),
                        task.status().name()))
                .toList();
        return planningPort.createPlan(new PlanningPort.PlanRequest(availableMinutes, contexts, userGoal, userToday));
    }
}
