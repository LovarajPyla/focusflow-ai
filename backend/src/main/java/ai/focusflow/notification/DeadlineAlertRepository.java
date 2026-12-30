package ai.focusflow.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeadlineAlertRepository extends JpaRepository<DeadlineAlert, String> {
    boolean existsByTaskIdAndSeverity(String taskId, String severity);
    List<DeadlineAlert> findAllByOwnerIdAndDismissedFalseOrderByCreatedAtDesc(String ownerId);
    Optional<DeadlineAlert> findByIdAndOwnerId(String id, String ownerId);
}
