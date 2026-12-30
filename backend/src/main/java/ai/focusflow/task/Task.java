package ai.focusflow.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "tasks")
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.TODO;

    private LocalDate dueDate;
    private Integer estimatedMinutes = 25;
    private Instant createdAt = Instant.now();

    @Column(name = "goal_id")
    private String goalId;

    @Column(nullable = false)
    private String ownerId;

    protected Task() {}

    public Task(
            String title,
            String description,
            Priority priority,
            LocalDate dueDate,
            Integer estimatedMinutes,
            String goalId,
            String ownerId) {
        this.title = title;
        this.description = description;
        this.priority = priority;
        this.dueDate = dueDate;
        this.estimatedMinutes = estimatedMinutes;
        this.goalId = goalId;
        this.ownerId = ownerId;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Priority getPriority() { return priority; }
    public TaskStatus getStatus() { return status; }
    public LocalDate getDueDate() { return dueDate; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public Instant getCreatedAt() { return createdAt; }
    public String getGoalId() { return goalId; }
    public String getOwnerId() { return ownerId; }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public void updateDetails(
            String title,
            String description,
            Priority priority,
            LocalDate dueDate,
            Integer estimatedMinutes,
            String goalId) {
        if (title != null && !title.isBlank()) {
            this.title = title.trim();
        }
        if (description != null) {
            this.description = description;
        }
        if (priority != null) {
            this.priority = priority;
        }
        this.dueDate = dueDate;
        if (estimatedMinutes != null) {
            this.estimatedMinutes = estimatedMinutes;
        }
        this.goalId = goalId;
    }
}
