package com.placementcopilot.phase7;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase7ApplicationsNotificationsAnalyticsIntegrationTest {

    private static final String DOMAIN_COMMON_ID = "20000000-0000-0000-0000-000000000001";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String registerStudent(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", name,
                                "email", email,
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void applicationsKanbanNotificationsPreferencesAndAnalyticsShouldWorkEndToEnd() throws Exception {
        // 1. Unauthenticated access rejected with 401
        mockMvc.perform(get("/api/v1/applications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/student/overview")).andExpect(status().isUnauthorized());

        String studentAToken = registerStudent("Tracker Alpha", "tracker.alpha@example.com");
        String studentBToken = registerStudent("Tracker Beta", "tracker.beta@example.com");

        // 2. Empty analytics baseline for fresh student (zero hardcoded figures)
        mockMvc.perform(get("/api/v1/analytics/student/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(0))
                .andExpect(jsonPath("$.applicationFunnel.WISHLIST").value(0))
                .andExpect(jsonPath("$.weeklyStudyMinutes").value(0))
                .andExpect(jsonPath("$.todayCoreGoalsTotal").value(3));

        // 3. Input validation (400 on invalid stage or invalid jobUrl scheme)
        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Acme Corp",
                                "roleTitle", "SDE-1",
                                "stage", "INVALID_STAGE"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Acme Corp",
                                "roleTitle", "SDE-1",
                                "stage", "WISHLIST",
                                "jobUrl", "javascript:alert(1)"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_URL"));

        // 4. Create first job application in WISHLIST -> records CREATED event
        MvcResult createRes = mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Atlassian",
                                "roleTitle", "Backend Engineer",
                                "stage", "WISHLIST",
                                "domainId", DOMAIN_COMMON_ID,
                                "jobUrl", "https://careers.example.com/jobs/101",
                                "location", "Bengaluru"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.companyName").value("Atlassian"))
                .andExpect(jsonPath("$.stage").value("WISHLIST"))
                .andReturn();
        String app1Id = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        // 5. Move stage through APPLIED -> INTERVIEW -> OFFER
        mockMvc.perform(patch("/api/v1/applications/" + app1Id + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "stage", "APPLIED",
                                "note", "Submitted referral application"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("APPLIED"));

        mockMvc.perform(patch("/api/v1/applications/" + app1Id + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "stage", "INTERVIEW",
                                "note", "Scheduled system design round"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("INTERVIEW"));

        mockMvc.perform(patch("/api/v1/applications/" + app1Id + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "stage", "OFFER",
                                "note", "Final offer extended"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("OFFER"));

        // Verify immutable event timeline in exact chronological sequence
        MvcResult detailRes = mockMvc.perform(get("/api/v1/applications/" + app1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events.length()").value(4))
                .andExpect(jsonPath("$.events[0].toStage").value("WISHLIST"))
                .andExpect(jsonPath("$.events[1].fromStage").value("WISHLIST"))
                .andExpect(jsonPath("$.events[1].toStage").value("APPLIED"))
                .andExpect(jsonPath("$.events[2].fromStage").value("APPLIED"))
                .andExpect(jsonPath("$.events[2].toStage").value("INTERVIEW"))
                .andExpect(jsonPath("$.events[3].fromStage").value("INTERVIEW"))
                .andExpect(jsonPath("$.events[3].toStage").value("OFFER"))
                .andReturn();
        assertThat(objectMapper.readTree(detailRes.getResponse().getContentAsString())
                .get("events").get(0).get("note").asText()).startsWith("CREATED:");

        // 6. Create second application in REJECTED & verify filters
        MvcResult create2Res = mockMvc.perform(post("/api/v1/applications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyName", "Contoso Systems",
                                "roleTitle", "Platform Intern",
                                "stage", "REJECTED"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String app2Id = objectMapper.readTree(create2Res.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/applications?stage=OFFER&search=atlas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(app1Id));

        // 7. Notifications generated by INTERVIEW & OFFER transitions (2 unread)
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2));

        MvcResult notifFeed = mockMvc.perform(get("/api/v1/notifications?unreadOnly=true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2))
                .andExpect(jsonPath("$.page.content.length()").value(2))
                .andReturn();
        String firstNotifId = objectMapper.readTree(notifFeed.getResponse().getContentAsString())
                .get("page").get("content").get(0).get("id").asText();

        // Cross-user IDOR checks -> 404 everywhere for Student B
        mockMvc.perform(get("/api/v1/applications/" + app1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/applications/" + app1Id + "/stage")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("stage", "REJECTED"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/applications/" + app1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // Student A marks one notification read, then marks all read
        mockMvc.perform(patch("/api/v1/notifications/" + firstNotifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));

        // 8. Notification preferences update disables future application milestone notifications
        mockMvc.perform(patch("/api/v1/notifications/preferences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "inAppEnabled", true,
                                "streakRemindersEnabled", true,
                                "milestoneAlertsEnabled", true,
                                "applicationRemindersEnabled", false,
                                "syllabusUpdatesEnabled", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationRemindersEnabled").value(false));

        // 9. Log manual study session & verify Analytics reflects real study minutes + 2-app funnel
        mockMvc.perform(post("/api/v1/productivity/sessions/manual")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "durationMinutes", 45,
                                "notes", "System design prep for Atlassian"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/analytics/student/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(2))
                .andExpect(jsonPath("$.applicationFunnel.OFFER").value(1))
                .andExpect(jsonPath("$.applicationFunnel.REJECTED").value(1))
                .andExpect(jsonPath("$.weeklyStudyMinutes").value(45))
                .andExpect(jsonPath("$.currentStreak").value(1));

        MvcResult trendRes = mockMvc.perform(get("/api/v1/analytics/student/trend?days=7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(7))
                .andExpect(jsonPath("$.points.length()").value(7))
                .andReturn();
        JsonNode points = objectMapper.readTree(trendRes.getResponse().getContentAsString()).get("points");
        JsonNode todayPoint = points.get(6);
        assertThat(todayPoint.get("studyMinutes").asInt()).isEqualTo(45);
        assertThat(todayPoint.get("applicationsCreated").asInt()).isEqualTo(2);

        // Delete second application cleanly
        mockMvc.perform(delete("/api/v1/applications/" + app2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());
    }
}
