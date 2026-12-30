package ai.focusflow.task;

import ai.focusflow.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tasks")
public class TaskController {
    public record CreateTask(
            @NotBlank @Size(max = 180) String title,
            @Size(max = 2000) String description,
            Priority priority,
            LocalDate dueDate,
            @Min(1) @Max(1440) Integer estimatedMinutes,
            String goalId) {}

    public record UpdateTask(
            @Size(max = 180) String title,
            @Size(max = 2000) String description,
            Priority priority,
            LocalDate dueDate,
            @Min(1) @Max(1440) Integer estimatedMinutes,
            String goalId) {}

    public record StatusChange(@NotNull TaskStatus status) {}

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping
    public List<Task> list(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) String goalId,
            Authentication authentication) {
        return service.listForOwner(authentication.getName(), status, priority, goalId);
    }

    @GetMapping("/page")
    public PageResponse<Task> page(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) String goalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return service.pageForOwner(authentication.getName(), status, priority, goalId, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task create(@Valid @RequestBody CreateTask request, Authentication authentication) {
        return service.create(
                authentication.getName(),
                request.title(),
                request.description(),
                request.priority(),
                request.dueDate(),
                request.estimatedMinutes(),
                request.goalId());
    }

    @PutMapping("/{id}")
    public Task update(
            @PathVariable String id,
            @Valid @RequestBody UpdateTask request,
            Authentication authentication) {
        return service.update(
                id,
                authentication.getName(),
                request.title(),
                request.description(),
                request.priority(),
                request.dueDate(),
                request.estimatedMinutes(),
                request.goalId());
    }

    @PatchMapping("/{id}/status")
    public Task status(
            @PathVariable String id,
            @Valid @RequestBody StatusChange request,
            Authentication authentication) {
        return service.updateStatus(id, authentication.getName(), request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id, Authentication authentication) {
        service.delete(id, authentication.getName());
    }
}
