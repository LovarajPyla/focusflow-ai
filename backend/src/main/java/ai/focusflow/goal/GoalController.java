package ai.focusflow.goal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/goals")
public class GoalController {
    public record CreateGoal(
            @NotBlank @Size(max = 180) String title,
            @Size(max = 2000) String outcome,
            LocalDate targetDate) {}

    public record Progress(@Min(0) @Max(100) int progressPercent) {}
    public record CreateMilestone(@NotBlank @Size(max = 180) String title) {}

    private final GoalService service;

    public GoalController(GoalService service) {
        this.service = service;
    }

    @GetMapping
    public List<Goal> list(Authentication authentication) {
        return service.listForOwner(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Goal create(@Valid @RequestBody CreateGoal request, Authentication authentication) {
        return service.create(authentication.getName(), request.title(), request.outcome(), request.targetDate());
    }

    @PatchMapping("/{id}/progress")
    public Goal progress(
            @PathVariable String id,
            @Valid @RequestBody Progress request,
            Authentication authentication) {
        return service.updateProgress(id, authentication.getName(), request.progressPercent());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id, Authentication authentication) {
        service.delete(id, authentication.getName());
    }

    @GetMapping("/{id}/milestones")
    public List<GoalMilestone> listMilestones(@PathVariable String id, Authentication authentication) {
        return service.listMilestones(id, authentication.getName());
    }

    @PostMapping("/{id}/milestones")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalMilestone addMilestone(
            @PathVariable String id,
            @Valid @RequestBody CreateMilestone request,
            Authentication authentication) {
        return service.addMilestone(id, authentication.getName(), request.title());
    }

    @PatchMapping("/{id}/milestones/{milestoneId}/toggle")
    public GoalMilestone toggleMilestone(
            @PathVariable String id,
            @PathVariable String milestoneId,
            Authentication authentication) {
        return service.toggleMilestone(id, milestoneId, authentication.getName());
    }

    @DeleteMapping("/{id}/milestones/{milestoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMilestone(
            @PathVariable String id,
            @PathVariable String milestoneId,
            Authentication authentication) {
        service.deleteMilestone(id, milestoneId, authentication.getName());
    }
}
