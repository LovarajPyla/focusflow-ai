package ai.focusflow.task;

import ai.focusflow.common.PageResponse;
import ai.focusflow.common.ResourceNotFoundException;
import ai.focusflow.goal.GoalOwnershipPort;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService implements TaskSummaryPort {
    private static final int DEFAULT_ESTIMATED_MINUTES = 25;
    private static final int MAX_PAGE_SIZE = 100;

    private final TaskRepository repository;
    private final GoalOwnershipPort goalOwnership;

    public TaskService(TaskRepository repository, GoalOwnershipPort goalOwnership) {
        this.repository = repository;
        this.goalOwnership = goalOwnership;
    }

    @Transactional(readOnly = true)
    public List<Task> listForOwner(String ownerId, TaskStatus status, Priority priority, String goalId) {
        Specification<Task> spec = buildSpec(ownerId, status, priority, goalId);
        return repository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Transactional(readOnly = true)
    public PageResponse<Task> pageForOwner(
            String ownerId,
            TaskStatus status,
            Priority priority,
            String goalId,
            int page,
            int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(MAX_PAGE_SIZE, size));
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(repository.findAll(buildSpec(ownerId, status, priority, goalId), pageable));
    }

    @Transactional
    public Task create(
            String ownerId,
            String title,
            String description,
            Priority priority,
            LocalDate dueDate,
            Integer estimatedMinutes,
            String goalId) {
        String normalizedGoalId = normalizeAndValidateGoal(goalId, ownerId);
        Task task = new Task(
                title.trim(),
                description,
                priority == null ? Priority.MEDIUM : priority,
                dueDate,
                estimatedMinutes == null ? DEFAULT_ESTIMATED_MINUTES : estimatedMinutes,
                normalizedGoalId,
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
            Integer estimatedMinutes,
            String goalId) {
        Task task = requireOwnedTask(id, ownerId);
        String normalizedGoalId = normalizeAndValidateGoal(goalId, ownerId);
        task.updateDetails(title, description, priority, dueDate, estimatedMinutes, normalizedGoalId);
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
        repository.delete(requireOwnedTask(id, ownerId));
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

    private Specification<Task> buildSpec(String ownerId, TaskStatus status, Priority priority, String goalId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("ownerId"), ownerId));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (goalId != null && !goalId.isBlank()) {
                predicates.add(cb.equal(root.get("goalId"), goalId.trim()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String normalizeAndValidateGoal(String goalId, String ownerId) {
        if (goalId == null || goalId.isBlank()) {
            return null;
        }
        String trimmed = goalId.trim();
        if (!goalOwnership.existsForOwner(trimmed, ownerId)) {
            throw new ResourceNotFoundException("Linked goal not found.");
        }
        return trimmed;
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
