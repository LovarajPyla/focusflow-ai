package ai.focusflow.task;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.Optional;
public interface TaskRepository extends JpaRepository<Task,String>{List<Task> findAllByOwnerId(String ownerId);Optional<Task> findByIdAndOwnerId(String id,String ownerId);}
