package ai.focusflow.planning;

import ai.focusflow.task.TaskSummaryPort;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanningService {
    private final TaskSummaryPort taskPort;
    private final PlanningPort planningPort;

    public PlanningService(TaskSummaryPort taskPort, PlanningPort planningPort) {
        this.taskPort = taskPort;
        this.planningPort = planningPort;
    }

    @Transactional(readOnly = true)
    public PlanningPort.PlanResponse planForUser(String ownerId, int availableMinutes, String userGoal) {
        List<PlanningPort.TaskContext> contexts = taskPort.findByOwner(ownerId).stream()
                .map(task -> new PlanningPort.TaskContext(
                        task.title(),
                        task.priority().name(),
                        task.dueDate(),
                        task.estimatedMinutes(),
                        task.status().name()))
                .toList();
        return planningPort.createPlan(new PlanningPort.PlanRequest(availableMinutes, contexts, userGoal));
    }
}
