package ai.focusflow.goal;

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
@Table(name = "goals")
public class Goal {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(length = 2000)
    private String outcome;

    private LocalDate targetDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GoalStatus status = GoalStatus.ACTIVE;

    @Column(nullable = false)
    private Integer progressPercent = 0;

    @Column(nullable = false)
    private String ownerId;

    private Instant createdAt = Instant.now();

    protected Goal() {}

    public Goal(String title, String outcome, LocalDate targetDate, String ownerId) {
        this.title = title;
        this.outcome = outcome;
        this.targetDate = targetDate;
        this.ownerId = ownerId;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getOutcome() { return outcome; }
    public LocalDate getTargetDate() { return targetDate; }
    public GoalStatus getStatus() { return status; }
    public Integer getProgressPercent() { return progressPercent; }
    public String getOwnerId() { return ownerId; }
    public Instant getCreatedAt() { return createdAt; }

    public void updateProgress(int percent) {
        if (percent < 0 || percent > 100) {
            throw new IllegalArgumentException("Progress must be between 0 and 100.");
        }
        this.progressPercent = percent;
        this.status = percent == 100 ? GoalStatus.COMPLETED : GoalStatus.ACTIVE;
    }
}
