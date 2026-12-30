package ai.focusflow.goal;

import ai.focusflow.common.ResourceNotFoundException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoalService implements GoalOwnershipPort {
    private final GoalRepository repository;
    private final GoalMilestoneRepository milestones;
    private final Clock clock;

    public GoalService(GoalRepository repository, GoalMilestoneRepository milestones, Clock clock) {
        this.repository = repository;
        this.milestones = milestones;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Goal> listForOwner(String ownerId) {
        return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional
    public Goal create(String ownerId, String title, String outcome, LocalDate targetDate) {
        return repository.save(new Goal(title.trim(), outcome, targetDate, ownerId));
    }

    @Transactional
    public Goal updateProgress(String id, String ownerId, int progressPercent) {
        Goal goal = requireOwnedGoal(id, ownerId);
        goal.updateProgress(progressPercent);
        return repository.save(goal);
    }

    @Transactional
    public void delete(String id, String ownerId) {
        Goal goal = requireOwnedGoal(id, ownerId);
        milestones.deleteAllByGoalIdAndOwnerId(id, ownerId);
        repository.delete(goal);
    }

    @Transactional(readOnly = true)
    public List<GoalMilestone> listMilestones(String goalId, String ownerId) {
        requireOwnedGoal(goalId, ownerId);
        return milestones.findAllByGoalIdAndOwnerIdOrderByCreatedAtAsc(goalId, ownerId);
    }

    @Transactional
    public GoalMilestone addMilestone(String goalId, String ownerId, String title) {
        requireOwnedGoal(goalId, ownerId);
        return milestones.save(new GoalMilestone(goalId, ownerId, title.trim(), clock.instant()));
    }

    @Transactional
    public GoalMilestone toggleMilestone(String goalId, String milestoneId, String ownerId) {
        requireOwnedGoal(goalId, ownerId);
        GoalMilestone milestone = milestones.findByIdAndGoalIdAndOwnerId(milestoneId, goalId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Milestone not found."));
        milestone.toggleCompleted();
        return milestones.save(milestone);
    }

    @Transactional
    public void deleteMilestone(String goalId, String milestoneId, String ownerId) {
        requireOwnedGoal(goalId, ownerId);
        GoalMilestone milestone = milestones.findByIdAndGoalIdAndOwnerId(milestoneId, goalId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Milestone not found."));
        milestones.delete(milestone);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsForOwner(String goalId, String ownerId) {
        return repository.findByIdAndOwnerId(goalId, ownerId).isPresent();
    }

    private Goal requireOwnedGoal(String id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Goal not found."));
    }
}
