package com.placementcopilot.phase3;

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
class Phase3ProductivityIntegrationTest {

    private static final String TOPIC_OOP_ID = "30000000-0000-0000-0000-000000000001";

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
    void dailyGoalsTimerManualSessionsStreaksAndIdorIsolationShouldWork() throws Exception {
        // 1. Unauthenticated requests rejected with 401
        mockMvc.perform(get("/api/v1/productivity/goals"))
                .andExpect(status().isUnauthorized());

        String studentAToken = registerStudent("Student Alpha", "alpha.phase3@example.com");
        String studentBToken = registerStudent("Student Beta", "beta.phase3@example.com");

        // 2. GET /goals auto-initializes exactly 3 CORE slots idempotently
        MvcResult goalsRes = mockMvc.perform(get("/api/v1/productivity/goals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coreGoals.length()").value(3))
                .andExpect(jsonPath("$.coreGoals[0].slotNumber").value(1))
                .andExpect(jsonPath("$.coreGoals[1].slotNumber").value(2))
                .andExpect(jsonPath("$.coreGoals[2].slotNumber").value(3))
                .andExpect(jsonPath("$.customGoals.length()").value(0))
                .andReturn();
        JsonNode goalsJson = objectMapper.readTree(goalsRes.getResponse().getContentAsString());
        String coreSlot1Id = goalsJson.get("coreGoals").get(0).get("id").asText();

        // Calling GET /goals again does not duplicate core slots
        mockMvc.perform(get("/api/v1/productivity/goals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coreGoals.length()").value(3));

        // 3. Reject deleting a CORE slot (400 CORE_GOAL_CANNOT_BE_DELETED)
        mockMvc.perform(delete("/api/v1/productivity/goals/" + coreSlot1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("CORE_GOAL_CANNOT_BE_DELETED"));

        // 4. Reject blank custom goal title (400 VALIDATION_ERROR)
        mockMvc.perform(post("/api/v1/productivity/goals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", " "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        // 5. Create custom goal, toggle core goal complete, verify streak updates
        MvcResult customRes = mockMvc.perform(post("/api/v1/productivity/goals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Solve 5 array sliding-window problems",
                                "topicId", TOPIC_OOP_ID,
                                "targetMinutes", 45
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slotType").value("CUSTOM"))
                .andReturn();
        String customGoalId = objectMapper.readTree(customRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/api/v1/productivity/goals/" + coreSlot1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        // 6. IDOR: Student B cannot access/update/delete Student A's goals (404)
        mockMvc.perform(patch("/api/v1/productivity/goals/" + customGoalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("completed", true))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/productivity/goals/" + customGoalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // Student A can delete own custom goal
        mockMvc.perform(delete("/api/v1/productivity/goals/" + customGoalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());

        // 7. Live Timer: 204 when none active -> start -> 409 on double start -> active returns running -> IDOR 404 -> stop -> 409 on double stop
        mockMvc.perform(get("/api/v1/productivity/sessions/timer/active")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isNoContent());

        MvcResult startRes = mockMvc.perform(post("/api/v1/productivity/sessions/timer/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "topicId", TOPIC_OOP_ID,
                                "notes", "Deep dive into polymorphism"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.mode").value("TIMER"))
                .andReturn();
        String activeSessionId = objectMapper.readTree(startRes.getResponse().getContentAsString()).get("id").asText();

        // Double start returns 409 ACTIVE_TIMER_EXISTS
        mockMvc.perform(post("/api/v1/productivity/sessions/timer/start")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ACTIVE_TIMER_EXISTS"));

        // Active endpoint returns running session for Student A
        mockMvc.perform(get("/api/v1/productivity/sessions/timer/active")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(activeSessionId));

        // IDOR: Student B cannot stop Student A's timer by ID (404)
        mockMvc.perform(post("/api/v1/productivity/sessions/timer/" + activeSessionId + "/stop")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // Stop Student A's timer -> COMPLETED with >= 1 minute
        MvcResult stopRes = mockMvc.perform(post("/api/v1/productivity/sessions/timer/stop")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("notes", "Finished OOP revision"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();
        int timerMinutes = objectMapper.readTree(stopRes.getResponse().getContentAsString())
                .get("durationMinutes").asInt();
        assertThat(timerMinutes).isGreaterThanOrEqualTo(1);

        // Stopping again when no timer active returns 409
        mockMvc.perform(post("/api/v1/productivity/sessions/timer/stop")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NO_ACTIVE_TIMER"));

        // 8. Manual session validation + logging
        mockMvc.perform(post("/api/v1/productivity/sessions/manual")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("durationMinutes", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/productivity/sessions/manual")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "durationMinutes", 50,
                                "topicId", TOPIC_OOP_ID,
                                "notes", "Solved OOP exercises"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mode").value("MANUAL"))
                .andExpect(jsonPath("$.durationMinutes").value(50));

        // 9. Sessions list, streak, heatmap, and weekly summary reflect real DB data
        mockMvc.perform(get("/api/v1/productivity/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/productivity/streak")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1))
                .andExpect(jsonPath("$.longestStreak").value(1))
                .andExpect(jsonPath("$.studiedToday").value(true))
                .andExpect(jsonPath("$.todayGoalsCompleted").value(1))
                .andExpect(jsonPath("$.todayMinutes").value(50 + timerMinutes));

        mockMvc.perform(get("/api/v1/productivity/heatmap?days=90")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(90));

        mockMvc.perform(get("/api/v1/productivity/weekly-summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMinutes").value(50 + timerMinutes))
                .andExpect(jsonPath("$.totalGoalsCompleted").value(1))
                .andExpect(jsonPath("$.activeDaysCount").value(1));

        // Student B remains isolated with 0 streak & 0 sessions
        mockMvc.perform(get("/api/v1/productivity/streak")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(0))
                .andExpect(jsonPath("$.todayMinutes").value(0));
    }
}
