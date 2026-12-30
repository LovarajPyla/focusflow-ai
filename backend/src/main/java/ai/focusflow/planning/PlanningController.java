package ai.focusflow.planning;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/planning")
public class PlanningController {
    public record PlanCommand(
            @Min(1) @Max(1440) int availableMinutes,
            @Size(max = 500) String userGoal) {}

    private final PlanningService planningService;

    public PlanningController(PlanningService planningService) {
        this.planningService = planningService;
    }

    @PostMapping("/plan")
    public PlanningPort.PlanResponse createPlan(
            @Valid @RequestBody PlanCommand command,
            Authentication authentication) {
        return planningService.planForUser(authentication.getName(), command.availableMinutes(), command.userGoal());
    }
}
