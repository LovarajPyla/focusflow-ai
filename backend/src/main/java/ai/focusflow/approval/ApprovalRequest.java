package ai.focusflow.approval;

import ai.focusflow.common.BusinessRuleException;
import ai.focusflow.common.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

@Entity
@Table(name = "approval_requests")
public class ApprovalRequest {
    public static final Duration DEFAULT_TTL = Duration.ofHours(1);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Version
    private Long version;

    @Column(nullable = false, length = 80)
    private String actionType;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 10000)
    private String payloadPreview;

    @Column(name = "payload_hash", length = 64)
    private String payloadHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApprovalStatus status = ApprovalStatus.PENDING_APPROVAL;

    @Column(nullable = false)
    private String ownerId;

    private Instant createdAt;
    private Instant expiresAt;
    private Instant decidedAt;

    protected ApprovalRequest() {}

    public ApprovalRequest(String actionType, String title, String payloadPreview, String ownerId) {
        this(actionType, title, payloadPreview, ownerId, Instant.now());
    }

    public ApprovalRequest(String actionType, String title, String payloadPreview, String ownerId, Instant now) {
        this.actionType = actionType;
        this.title = title;
        this.payloadPreview = payloadPreview;
        this.payloadHash = sha256(actionType + "\n" + title + "\n" + payloadPreview);
        this.ownerId = ownerId;
        this.createdAt = now;
        this.expiresAt = now.plus(DEFAULT_TTL);
    }

    public String getId() { return id; }
    public String getActionType() { return actionType; }
    public String getTitle() { return title; }
    public String getPayloadPreview() { return payloadPreview; }
    public String getPayloadHash() { return payloadHash; }
    public ApprovalStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getDecidedAt() { return decidedAt; }

    public boolean expireIfNeeded(Instant now) {
        if (status == ApprovalStatus.PENDING_APPROVAL && expiresAt != null && expiresAt.isBefore(now)) {
            this.status = ApprovalStatus.EXPIRED;
            this.decidedAt = now;
            return true;
        }
        return false;
    }

    public void decide(ApprovalStatus decision, Instant now) {
        if (status != ApprovalStatus.PENDING_APPROVAL) {
            throw new ConflictException("Approval request is no longer pending.");
        }
        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new BusinessRuleException("Decision must be APPROVED or REJECTED.");
        }
        this.status = decision;
        this.decidedAt = now;
    }

    public void cancel(Instant now) {
        if (status != ApprovalStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only pending approval requests can be cancelled.");
        }
        this.status = ApprovalStatus.CANCELLED;
        this.decidedAt = now;
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }
}
