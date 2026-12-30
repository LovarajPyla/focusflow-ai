package ai.focusflow.approval;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApprovalAuditService {
    private final ApprovalAuditRepository repository;
    private final Clock clock;

    public ApprovalAuditService(ApprovalAuditRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void record(
            ApprovalRequest request,
            String ownerId,
            String actorId,
            String eventType,
            ApprovalStatus before,
            ApprovalStatus after) {
        repository.save(new ApprovalAuditEvent(
                request.getId(),
                ownerId,
                actorId,
                eventType,
                before,
                after,
                request.getPayloadHash(),
                clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<ApprovalAuditEvent> historyFor(String approvalId, String ownerId) {
        return repository.findAllByApprovalIdAndOwnerIdOrderByCreatedAtAsc(approvalId, ownerId);
    }
}
