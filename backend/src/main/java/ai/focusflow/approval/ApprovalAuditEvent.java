package ai.focusflow.approval;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "approval_audit_events")
public class ApprovalAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "approval_id", nullable = false, updatable = false)
    private String approvalId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private String ownerId;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private String actorId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 40)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_before", updatable = false, length = 40)
    private ApprovalStatus statusBefore;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_after", nullable = false, updatable = false, length = 40)
    private ApprovalStatus statusAfter;

    @Column(name = "payload_hash", updatable = false, length = 64)
    private String payloadHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ApprovalAuditEvent() {}

    public ApprovalAuditEvent(
            String approvalId,
            String ownerId,
            String actorId,
            String eventType,
            ApprovalStatus statusBefore,
            ApprovalStatus statusAfter,
            String payloadHash,
            Instant createdAt) {
        this.approvalId = approvalId;
        this.ownerId = ownerId;
        this.actorId = actorId;
        this.eventType = eventType;
        this.statusBefore = statusBefore;
        this.statusAfter = statusAfter;
        this.payloadHash = payloadHash;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getApprovalId() { return approvalId; }
    public String getOwnerId() { return ownerId; }
    public String getActorId() { return actorId; }
    public String getEventType() { return eventType; }
    public ApprovalStatus getStatusBefore() { return statusBefore; }
    public ApprovalStatus getStatusAfter() { return statusAfter; }
    public String getPayloadHash() { return payloadHash; }
    public Instant getCreatedAt() { return createdAt; }
}
