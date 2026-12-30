package ai.focusflow.notification;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<DeadlineAlert> list(Authentication authentication) {
        return service.listActive(authentication.getName());
    }

    @PatchMapping("/{id}/dismiss")
    public DeadlineAlert dismiss(@PathVariable String id, Authentication authentication) {
        return service.dismiss(id, authentication.getName());
    }
}
