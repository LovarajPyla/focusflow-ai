package ai.focusflow.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "deadline_alerts",
        uniqueConstraints = @UniqueConstraint(name = "uk_deadline_alert_task_severity", columnNames = {"task_id", "severity"}))
public class DeadlineAlert {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String ownerId;

    @Column(name = "task_id", nullable = false)
    private String taskId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 32)
    private String severity;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean dismissed = false;

    private Instant createdAt;

    protected DeadlineAlert() {}

    public DeadlineAlert(String ownerId, String taskId, String title, String severity) {
        this(ownerId, taskId, title, severity, Instant.now());
    }

    public DeadlineAlert(String ownerId, String taskId, String title, String severity, Instant createdAt) {
        this.ownerId = ownerId;
        this.taskId = taskId;
        this.title = title;
        this.severity = severity;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getTaskId() { return taskId; }
    public String getTitle() { return title; }
    public String getSeverity() { return severity; }
    public boolean isDismissed() { return dismissed; }
    public Instant getCreatedAt() { return createdAt; }

    public void dismiss() {
        this.dismissed = true;
    }
}
