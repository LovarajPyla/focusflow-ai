package ai.focusflow.approval;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRepository extends JpaRepository<ApprovalRequest, String> {
    List<ApprovalRequest> findAllByOwnerIdOrderByCreatedAtDesc(String ownerId);
    Optional<ApprovalRequest> findByIdAndOwnerId(String id, String ownerId);
}
