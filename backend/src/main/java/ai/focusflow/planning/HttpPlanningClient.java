package ai.focusflow.planning;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class HttpPlanningClient implements PlanningPort {
    private static final Logger log = LoggerFactory.getLogger(HttpPlanningClient.class);

    private final RestClient restClient;
    private final String serviceToken;

    public HttpPlanningClient(
            @Value("${app.ai-service.url:http://localhost:8000}") String baseUrl,
            @Value("${app.ai-service.token:}") String serviceToken,
            @Value("${app.ai-service.timeout-seconds:15}") int timeoutSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
        this.serviceToken = serviceToken == null ? "" : serviceToken.trim();
    }

    @Override
    public PlanResponse createPlan(PlanRequest request) {
        try {
            var spec = restClient.post()
                    .uri("/plan")
                    .contentType(MediaType.APPLICATION_JSON);
            if (!serviceToken.isEmpty()) {
                spec.header("X-Service-Token", serviceToken);
            }
            PlanResponse response = spec.body(request)
                    .retrieve()
                    .body(PlanResponse.class);
            if (response != null) {
                return response;
            }
        } catch (RuntimeException exception) {
            log.warn("AI planning service request failed: {}", exception.getMessage());
        }
        return new PlanResponse(
                "AI planning service is temporarily unavailable.",
                java.util.List.of(),
                java.util.List.of("Agent service unavailable. Please try again later."),
                true,
                "unavailable");
    }
}
