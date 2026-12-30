package ai.focusflow.approval;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalAuditRepository extends JpaRepository<ApprovalAuditEvent, String> {
    List<ApprovalAuditEvent> findAllByApprovalIdAndOwnerIdOrderByCreatedAtAsc(String approvalId, String ownerId);
}
