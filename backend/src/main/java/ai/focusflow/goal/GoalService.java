package ai.focusflow.goal;

import ai.focusflow.common.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoalService {
    private final GoalRepository repository;

    public GoalService(GoalRepository repository) {
        this.repository = repository;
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
        repository.delete(requireOwnedGoal(id, ownerId));
    }

    private Goal requireOwnedGoal(String id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Goal not found."));
    }
}
