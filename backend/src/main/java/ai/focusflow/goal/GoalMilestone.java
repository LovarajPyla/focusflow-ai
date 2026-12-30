package ai.focusflow.goal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "goal_milestones")
public class GoalMilestone {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "goal_id", nullable = false)
    private String goalId;

    @Column(name = "owner_id", nullable = false)
    private String ownerId;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false)
    private boolean completed = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GoalMilestone() {}

    public GoalMilestone(String goalId, String ownerId, String title, Instant createdAt) {
        this.goalId = goalId;
        this.ownerId = ownerId;
        this.title = title;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getGoalId() { return goalId; }
    public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public boolean isCompleted() { return completed; }
    public Instant getCreatedAt() { return createdAt; }

    public void toggleCompleted() {
        this.completed = !this.completed;
    }
}
