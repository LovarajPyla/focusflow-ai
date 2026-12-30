package ai.focusflow.notification;

import ai.focusflow.common.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final DeadlineAlertRepository repository;

    public NotificationService(DeadlineAlertRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<DeadlineAlert> listActive(String ownerId) {
        return repository.findAllByOwnerIdAndDismissedFalseOrderByCreatedAtDesc(ownerId);
    }

    @Transactional
    public DeadlineAlert dismiss(String id, String ownerId) {
        DeadlineAlert alert = repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found."));
        alert.dismiss();
        return repository.save(alert);
    }
}
