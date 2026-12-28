package ai.focusflow.task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
@RestController @RequestMapping("/tasks") @CrossOrigin(origins="*")
public class TaskController {
 private final TaskRepository repo; public TaskController(TaskRepository repo){this.repo=repo;}
 public record CreateTask(@NotBlank String title,String description,Priority priority,LocalDate dueDate,@Min(1) Integer estimatedMinutes){}
 public record StatusChange(TaskStatus status){}
 @GetMapping public List<Task> list(){return repo.findAll();}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public Task create(@Valid @RequestBody CreateTask r){return repo.save(new Task(r.title(),r.description(),r.priority()==null?Priority.MEDIUM:r.priority(),r.dueDate(),r.estimatedMinutes()==null?25:r.estimatedMinutes()));}
 @PatchMapping("/{id}/status") public Task status(@PathVariable String id,@RequestBody StatusChange r){Task t=repo.findById(id).orElseThrow();t.setStatus(r.status());return repo.save(t);}
}
