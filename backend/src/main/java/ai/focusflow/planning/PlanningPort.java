package ai.focusflow.planning;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;

public interface PlanningPort {
    record TaskContext(
            String title,
            String priority,
            @JsonProperty("due_date") LocalDate dueDate,
            @JsonProperty("estimated_minutes") int estimatedMinutes,
            String status) {}

    record PlanRequest(
            @JsonProperty("available_minutes") int availableMinutes,
            List<TaskContext> tasks,
            @JsonProperty("user_goal") String userGoal,
            @JsonProperty("today_date") LocalDate todayDate) {}

    record PlanSuggestion(
            @JsonProperty("task_index") int taskIndex,
            String title,
            int minutes) {}

    record PlanResponse(
            String summary,
            List<PlanSuggestion> suggestions,
            List<String> warnings,
            @JsonProperty("requires_approval") boolean requiresApproval,
            String provider) {}

    PlanResponse createPlan(PlanRequest request);
}
