package ai.focusflow.goal;

/**
 * Narrow ownership check port exposed by the goal slice so tasks can link to goals
 * without coupling directly to GoalRepository.
 */
public interface GoalOwnershipPort {
    boolean existsForOwner(String goalId, String ownerId);
}
