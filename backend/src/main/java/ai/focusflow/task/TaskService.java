package ai.focusflow.task;

import ai.focusflow.common.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService implements TaskSummaryPort {
    private static final int DEFAULT_ESTIMATED_MINUTES = 25;

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Task> listForOwner(String ownerId) {
        return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional
    public Task create(
            String ownerId,
            String title,
            String description,
            Priority priority,
            LocalDate dueDate,
            Integer estimatedMinutes) {
        Task task = new Task(
                title.trim(),
                description,
                priority == null ? Priority.MEDIUM : priority,
                dueDate,
                estimatedMinutes == null ? DEFAULT_ESTIMATED_MINUTES : estimatedMinutes,
                ownerId);
        return repository.save(task);
    }

    @Transactional
    public Task update(
            String id,
            String ownerId,
            String title,
            String description,
            Priority priority,
            LocalDate dueDate,
            Integer estimatedMinutes) {
        Task task = requireOwnedTask(id, ownerId);
        task.updateDetails(title, description, priority, dueDate, estimatedMinutes);
        return repository.save(task);
    }

    @Transactional
    public Task updateStatus(String id, String ownerId, TaskStatus status) {
        Task task = requireOwnedTask(id, ownerId);
        task.setStatus(status);
        return repository.save(task);
    }

    @Transactional
    public void delete(String id, String ownerId) {
        Task task = requireOwnedTask(id, ownerId);
        repository.delete(task);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findByOwner(String ownerId) {
        return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findOpenTasksDueBy(LocalDate cutoffDate) {
        return repository.findByDueDateNotNullAndDueDateLessThanEqualAndStatusNot(cutoffDate, TaskStatus.DONE).stream()
                .map(this::toSummary)
                .toList();
    }

    private Task requireOwnedTask(String id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    private TaskSummary toSummary(Task task) {
        int estimate = task.getEstimatedMinutes() == null ? DEFAULT_ESTIMATED_MINUTES : task.getEstimatedMinutes();
        return new TaskSummary(
                task.getId(),
                task.getOwnerId(),
                task.getTitle(),
                task.getPriority(),
                task.getStatus(),
                task.getDueDate(),
                estimate);
    }
}
