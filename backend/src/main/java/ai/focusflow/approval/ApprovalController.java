package ai.focusflow.approval;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/approvals")
public class ApprovalController {
    public record Proposal(
            @NotBlank @Size(max = 80) String actionType,
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 10000) String payloadPreview) {}

    public record Decision(@NotNull ApprovalStatus decision) {}

    private final ApprovalService service;

    public ApprovalController(ApprovalService service) {
        this.service = service;
    }

    @GetMapping
    public List<ApprovalRequest> list(Authentication authentication) {
        return service.listForOwner(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApprovalRequest propose(@Valid @RequestBody Proposal proposal, Authentication authentication) {
        return service.propose(
                authentication.getName(),
                proposal.actionType(),
                proposal.title(),
                proposal.payloadPreview());
    }

    @PostMapping("/{id}/decision")
    public ApprovalRequest decide(
            @PathVariable String id,
            @Valid @RequestBody Decision decision,
            Authentication authentication) {
        return service.decide(id, authentication.getName(), decision.decision());
    }

    @PostMapping("/{id}/cancel")
    public ApprovalRequest cancel(@PathVariable String id, Authentication authentication) {
        return service.cancel(id, authentication.getName());
    }

    @GetMapping("/{id}/audit")
    public List<ApprovalAuditEvent> audit(@PathVariable String id, Authentication authentication) {
        return service.auditHistory(id, authentication.getName());
    }
}
