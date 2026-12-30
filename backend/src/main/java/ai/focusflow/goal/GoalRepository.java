package ai.focusflow.goal;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalRepository extends JpaRepository<Goal, String> {
    List<Goal> findAllByOwnerIdOrderByCreatedAtDesc(String ownerId);
    Optional<Goal> findByIdAndOwnerId(String id, String ownerId);
}
