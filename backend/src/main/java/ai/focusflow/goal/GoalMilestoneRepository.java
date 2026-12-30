package ai.focusflow.goal;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalMilestoneRepository extends JpaRepository<GoalMilestone, String> {
    List<GoalMilestone> findAllByGoalIdAndOwnerIdOrderByCreatedAtAsc(String goalId, String ownerId);
    Optional<GoalMilestone> findByIdAndGoalIdAndOwnerId(String id, String goalId, String ownerId);
    void deleteAllByGoalIdAndOwnerId(String goalId, String ownerId);
}
