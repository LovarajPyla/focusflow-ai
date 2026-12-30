package ai.focusflow.task;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TaskRepository extends JpaRepository<Task, String>, JpaSpecificationExecutor<Task> {
    List<Task> findAllByOwnerIdOrderByCreatedAtDesc(String ownerId);
    Optional<Task> findByIdAndOwnerId(String id, String ownerId);
    List<Task> findByDueDateNotNullAndDueDateLessThanEqualAndStatusNot(LocalDate cutoffDate, TaskStatus excludedStatus);
}
