package ai.focusflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.focusflow.approval.ApprovalRepository;
import ai.focusflow.approval.ApprovalRequest;
import ai.focusflow.approval.ApprovalStatus;
import ai.focusflow.auth.AuthEmailSender;
import ai.focusflow.notification.DeadlineGuardian;
import ai.focusflow.planning.PlanningPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FocusFlowApiIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private ApprovalRepository approvalRepository;
    @Autowired private DeadlineGuardian deadlineGuardian;
    @Autowired private ai.focusflow.auth.UserRepository userRepository;
    @Autowired private ai.focusflow.auth.OAuthCodeExchangeService oauthCodeExchangeService;

    @MockitoBean private AuthEmailSender emailSender;
    @MockitoBean private PlanningPort planningPort;

    @Test
    void authConfigReportsGoogleDisabledAndProtectedEndpointReturnsJson401() throws Exception {
        mvc.perform(get("/auth/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(false));

        mvc.perform(get("/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication required."));
    }

    @Test
    void taskGoalApprovalNotificationAndPlanningFlowsEnforceOwnershipAndValidation() throws Exception {
        String aliceToken = registerAndLogin("alice_flow", "alice_flow@example.com", "StrongPass123!");
        String bobToken = registerAndLogin("bob_flow", "bob_flow@example.com", "StrongPass123!");

        // Create task due yesterday so DeadlineGuardian picks it up
        MvcResult createTask = mvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Ship report","priority":"HIGH","dueDate":"%s","estimatedMinutes":45}
                                """.formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andReturn();
        String taskId = mapper.readTree(createTask.getResponse().getContentAsString()).get("id").asText();

        // Missing status fails with 400 instead of writing null
        mvc.perform(patch("/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // Cross-user access returns 404 (not 500 or leak)
        mvc.perform(put("/tasks/" + taskId)
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Tampered","estimatedMinutes":10}
                                """))
                .andExpect(status().isNotFound());

        // Update task details works for owner
        mvc.perform(put("/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Ship final report","priority":"CRITICAL","dueDate":"%s","estimatedMinutes":60}
                                """.formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ship final report"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"));

        // DeadlineGuardian creates alert and user can dismiss it
        assertThat(deadlineGuardian.scan()).isGreaterThanOrEqualTo(1);
        MvcResult alertsResult = mvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode alerts = mapper.readTree(alertsResult.getResponse().getContentAsString());
        assertThat(alerts.size()).isGreaterThanOrEqualTo(1);
        String alertId = alerts.get(0).get("id").asText();

        mvc.perform(patch("/notifications/" + alertId + "/dismiss")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dismissed").value(true));

        mvc.perform(get("/notifications")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        // Planning proxy calls PlanningPort with the authenticated user's task list
        when(planningPort.createPlan(any())).thenReturn(new PlanningPort.PlanResponse(
                "Plan ready",
                List.of(new PlanningPort.PlanSuggestion(0, "Ship final report", 60)),
                List.of(),
                true,
                "rules"));

        mvc.perform(post("/planning/plan")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"availableMinutes":90,"userGoal":"Finish urgent work"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("rules"))
                .andExpect(jsonPath("$.suggestions[0].title").value("Ship final report"));

        // Goal progress completes and reopens cleanly
        MvcResult goalRes = mvc.perform(post("/goals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Launch v1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String goalId = mapper.readTree(goalRes.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(patch("/goals/" + goalId + "/progress")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"progressPercent\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mvc.perform(patch("/goals/" + goalId + "/progress")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"progressPercent\":50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Approval lifecycle + persisted EXPIRED status
        MvcResult propRes = mvc.perform(post("/approvals")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"actionType":"EMAIL_SEND","title":"Send update","payloadPreview":"Hello team"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payloadHash").isNotEmpty())
                .andReturn();
        String approvalId = mapper.readTree(propRes.getResponse().getContentAsString()).get("id").asText();

        ApprovalRequest stored = approvalRepository.findById(approvalId).orElseThrow();
        ReflectionTestUtils.setField(stored, "expiresAt", Instant.now().minusSeconds(60));
        approvalRepository.saveAndFlush(stored);

        mvc.perform(post("/approvals/" + approvalId + "/decision")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isConflict());

        assertThat(approvalRepository.findById(approvalId).orElseThrow().getStatus())
                .isEqualTo(ApprovalStatus.EXPIRED);

        // Audit trail records immutable PROPOSED -> EXPIRED transitions and enforces ownership
        mvc.perform(get("/approvals/" + approvalId + "/audit")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].eventType").value("PROPOSED"))
                .andExpect(jsonPath("$[1].eventType").value("EXPIRED"));

        mvc.perform(get("/approvals/" + approvalId + "/audit")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());

        // Delete task cleans up cleanly
        mvc.perform(delete("/tasks/" + taskId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void forgotPasswordDoesNotLeakErrorsAndResetRevokesOldTokens() throws Exception {
        String oldToken = registerAndLogin("reset_user", "reset_user@example.com", "OldPassword123!");

        // Simulate SMTP failure — must STILL return 200 to prevent email enumeration
        doThrow(new RuntimeException("SMTP down"))
                .when(emailSender).sendPasswordResetOtp(eq("reset_user@example.com"), any());

        mvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset_user@example.com\"}"))
                .andExpect(status().isOk());

        // Capture OTP when SMTP succeeds
        AtomicReference<String> capturedOtp = new AtomicReference<>();
        doAnswer(inv -> {
            capturedOtp.set(inv.getArgument(1));
            return null;
        }).when(emailSender).sendPasswordResetOtp(eq("reset_user@example.com"), any());

        mvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset_user@example.com\"}"))
                .andExpect(status().isOk());

        assertThat(capturedOtp.get()).matches("^[0-9]{6}$");

        // Reset password using OTP
        mvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset_user@example.com","otp":"%s","newPassword":"NewPassword123!","confirmPassword":"NewPassword123!"}
                                """.formatted(capturedOtp.get())))
                .andExpect(status().isOk());

        // Old JWT is immediately revoked by tokenVersion bump
        mvc.perform(get("/tasks")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());

        // New password works
        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"reset_user","password":"NewPassword123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void refreshTokenRotationDetectsReuseLogoutRevokesAndOAuthCodeIsSingleUse() throws Exception {
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"session_user","email":"session_user@example.com","password":"StrongPass123!","confirmPassword":"StrongPass123!"}
                                """))
                .andExpect(status().isCreated());

        // Login returns HttpOnly refresh cookie
        MvcResult loginResult = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"session_user","password":"StrongPass123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String setCookie1 = loginResult.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie1).contains("ff_refresh=").contains("HttpOnly").contains("SameSite=Lax");
        jakarta.servlet.http.Cookie cookie1 = loginResult.getResponse().getCookie("ff_refresh");
        assertThat(cookie1).isNotNull();

        // Rotate refresh token -> receives a different token
        MvcResult rotateResult = mvc.perform(post("/auth/refresh").cookie(cookie1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        jakarta.servlet.http.Cookie cookie2 = rotateResult.getResponse().getCookie("ff_refresh");
        assertThat(cookie2).isNotNull();
        assertThat(cookie2.getValue()).isNotEqualTo(cookie1.getValue());

        // Reusing old cookie1 fails with 401 AND revokes cookie2's entire family
        mvc.perform(post("/auth/refresh").cookie(cookie1))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh").cookie(cookie2))
                .andExpect(status().isUnauthorized());

        // OAuth one-time code exchange returns accessToken + refresh cookie and rejects replay
        String userId = userRepository.findByUsernameIgnoreCase("session_user").orElseThrow().getId();
        String code = oauthCodeExchangeService.createCode(userId);
        MvcResult exchangeResult = mvc.perform(post("/auth/oauth/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        jakarta.servlet.http.Cookie oauthCookie = exchangeResult.getResponse().getCookie("ff_refresh");
        assertThat(oauthCookie).isNotNull();

        // Replay of the same OAuth code fails
        mvc.perform(post("/auth/oauth/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isUnauthorized());

        // Logout revokes the cookie and clears it
        mvc.perform(post("/auth/logout").cookie(oauthCookie))
                .andExpect(status().isNoContent());
        mvc.perform(post("/auth/refresh").cookie(oauthCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void standaloneEmailVerificationAndTimezoneWorkEndToEnd() throws Exception {
        // Protected profile endpoints must reject unauthenticated calls
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/verify-email/request")).andExpect(status().isUnauthorized());

        String token = registerAndLogin("verify_user", "verify_user@example.com", "StrongPass123!");

        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.timezone").value("UTC"));

        // Invalid timezone returns 400
        mvc.perform(patch("/auth/me/timezone")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"Mars/Olympus\"}"))
                .andExpect(status().isBadRequest());

        // Valid IANA timezone persists
        mvc.perform(patch("/auth/me/timezone")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"Asia/Kolkata\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));

        // Capture verification OTP and confirm
        AtomicReference<String> verifyOtp = new AtomicReference<>();
        doAnswer(inv -> {
            verifyOtp.set(inv.getArgument(1));
            return null;
        }).when(emailSender).sendEmailVerificationOtp(eq("verify_user@example.com"), any());

        mvc.perform(post("/auth/verify-email/request")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(verifyOtp.get()).matches("^[0-9]{6}$");

        mvc.perform(post("/auth/verify-email/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + verifyOtp.get() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void taskGoalLinkingFilteringPaginationAndMilestonesWork() throws Exception {
        String alice = registerAndLogin("slice2_alice", "slice2_alice@example.com", "StrongPass123!");
        String bob = registerAndLogin("slice2_bob", "slice2_bob@example.com", "StrongPass123!");

        MvcResult goalRes = mvc.perform(post("/goals")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ship beta\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String goalId = mapper.readTree(goalRes.getResponse().getContentAsString()).get("id").asText();

        // Bob cannot link his task to Alice's goal
        mvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + bob)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Sneaky","priority":"LOW","estimatedMinutes":10,"goalId":"%s"}
                                """.formatted(goalId)))
                .andExpect(status().isNotFound());

        // Alice creates two tasks linked to goalId and one unlinked task
        mvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"API docs","priority":"HIGH","estimatedMinutes":30,"goalId":"%s"}
                                """.formatted(goalId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.goalId").value(goalId));

        mvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Release notes","priority":"MEDIUM","estimatedMinutes":20,"goalId":"%s"}
                                """.formatted(goalId)))
                .andExpect(status().isCreated());

        mvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Groceries","priority":"LOW","estimatedMinutes":15}
                                """))
                .andExpect(status().isCreated());

        // Filtering by goalId returns only the 2 linked tasks
        mvc.perform(get("/tasks").param("goalId", goalId)
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Pagination endpoint returns page envelope
        mvc.perform(get("/tasks/page").param("page", "0").param("size", "2")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Milestone CRUD
        MvcResult msRes = mvc.perform(post("/goals/" + goalId + "/milestones")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Write tests\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.completed").value(false))
                .andReturn();
        String msId = mapper.readTree(msRes.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(patch("/goals/" + goalId + "/milestones/" + msId + "/toggle")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        mvc.perform(get("/goals/" + goalId + "/milestones")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(delete("/goals/" + goalId + "/milestones/" + msId)
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isNoContent());
    }

    private String registerAndLogin(String username, String email, String password) throws Exception {
        mvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","email":"%s","password":"%s","confirmPassword":"%s"}
                                """.formatted(username, email, password, password)))
                .andExpect(status().isCreated());

        MvcResult result = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
