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
    private final Clock clock;

    public ApprovalService(ApprovalRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ApprovalRequest> listForOwner(String ownerId) {
        return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    @Transactional
    public ApprovalRequest propose(String ownerId, String actionType, String title, String payloadPreview) {
        ApprovalRequest request = new ApprovalRequest(
                actionType.trim(), title.trim(), payloadPreview, ownerId, clock.instant());
        return repository.save(request);
    }

    @Transactional(noRollbackFor = ConflictException.class)
    public ApprovalRequest decide(String id, String ownerId, ApprovalStatus decision) {
        ApprovalRequest request = requireOwnedRequest(id, ownerId);
        Instant now = clock.instant();
        if (request.expireIfNeeded(now)) {
            repository.saveAndFlush(request);
            throw new ConflictException("Approval request expired.");
        }
        request.decide(decision, now);
        return repository.save(request);
    }

    @Transactional
    public ApprovalRequest cancel(String id, String ownerId) {
        ApprovalRequest request = requireOwnedRequest(id, ownerId);
        request.cancel(clock.instant());
        return repository.save(request);
    }

    private ApprovalRequest requireOwnedRequest(String id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found."));
    }
}
