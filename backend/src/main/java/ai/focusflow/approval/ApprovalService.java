package ai.focusflow.approval;

import ai.focusflow.common.ConflictException;
import ai.focusflow.common.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApprovalService {
    private final ApprovalRepository repository;
    private final ApprovalAuditService auditService;
    private final Clock clock;

    public ApprovalService(ApprovalRepository repository, ApprovalAuditService auditService, Clock clock) {
        this.repository = repository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ApprovalRequest> listForOwner(String ownerId) {
        return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional(readOnly = true)
    public List<ApprovalAuditEvent> auditHistory(String id, String ownerId) {
        requireOwnedRequest(id, ownerId);
        return auditService.historyFor(id, ownerId);
    }

    @Transactional
    public ApprovalRequest propose(String ownerId, String actionType, String title, String payloadPreview) {
        ApprovalRequest saved = repository.save(new ApprovalRequest(
                actionType.trim(), title.trim(), payloadPreview, ownerId, clock.instant()));
        auditService.record(saved, ownerId, ownerId, "PROPOSED", null, saved.getStatus());
        return saved;
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public ApprovalRequest decide(String id, String ownerId, ApprovalStatus decision) {
        ApprovalRequest request = requireOwnedRequest(id, ownerId);
        ApprovalStatus before = request.getStatus();
        Instant now = clock.instant();
        if (request.expireIfNeeded(now)) {
            ApprovalRequest expired = repository.saveAndFlush(request);
            auditService.record(expired, ownerId, ownerId, "EXPIRED", before, ApprovalStatus.EXPIRED);
            throw new ConflictException("Approval request expired.");
        }
        request.decide(decision, now);
        ApprovalRequest saved = repository.save(request);
        auditService.record(saved, ownerId, ownerId, decision.name(), before, saved.getStatus());
        return saved;
    }

    @Transactional
    public ApprovalRequest cancel(String id, String ownerId) {
        ApprovalRequest request = requireOwnedRequest(id, ownerId);
        ApprovalStatus before = request.getStatus();
        request.cancel(clock.instant());
        ApprovalRequest saved = repository.save(request);
        auditService.record(saved, ownerId, ownerId, "CANCELLED", before, ApprovalStatus.CANCELLED);
        return saved;
    }

    private ApprovalRequest requireOwnedRequest(String id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found."));
    }
}
