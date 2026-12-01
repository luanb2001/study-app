package com.studyapp.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.ReviewScheduleResponse;
import com.studyapp.backend.api.ApiModels.ScheduledStudyRequest;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.service.AccountEmailSender;
import com.studyapp.backend.service.SyncService.SyncChange;
import com.studyapp.backend.service.SyncService.SyncEntityType;
import com.studyapp.backend.service.SyncService.SyncOperation;
import com.studyapp.backend.service.SyncService.SyncRequest;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc
class ScheduledStudySyncPostgresIT {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtTokenService jwtTokenService;
    @MockitoBean
    private AccountEmailSender accountEmailSender;

    @Test
    void commitsDelayedScheduleTogetherWithStudyAndReviewAndAcceptsReplay() throws Exception {
        String token = this.newAccountToken();
        LocalDate scheduledDate = LocalDate.now().minusDays(1);
        String studyId = UUID.randomUUID().toString();
        String scheduleId = UUID.randomUUID().toString();
        String reviewId = UUID.randomUUID().toString();
        var batch = new SyncRequest(0, List.of(
                this.upsert(SyncEntityType.STUDY, studyId, new StudyRequest(scheduledDate, "Física", "", 25, 1)),
                this.upsert(SyncEntityType.SCHEDULED_STUDY, scheduleId,
                        new ScheduledStudyRequest(scheduledDate, "Física", 2, 25, 5)),
                this.upsert(SyncEntityType.REVIEW, reviewId, new ReviewScheduleResponse(reviewId, "Física",
                        scheduledDate.plusDays(1), 0))
        ));

        this.sync(token, batch).andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(3));
        this.sync(token, batch).andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(3))
                .andExpect(jsonPath("$.changes.length()").value(3));
        this.sync(token, new SyncRequest(0, List.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(3))
                .andExpect(jsonPath("$.changes[0].entityId").value(studyId))
                .andExpect(jsonPath("$.changes[1].entityId").value(scheduleId))
                .andExpect(jsonPath("$.changes[1].version").value(1))
                .andExpect(jsonPath("$.changes[1].payload.date").value(scheduledDate.toString()))
                .andExpect(jsonPath("$.changes[2].entityId").value(reviewId));
        this.mockMvc.perform(get("/api/studies/scheduled").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(scheduleId))
                .andExpect(jsonPath("$[0].date").value(scheduledDate.toString()))
                .andExpect(jsonPath("$[0].sessionCount").value(2))
                .andExpect(jsonPath("$[0].studyMinutes").value(25))
                .andExpect(jsonPath("$[0].breakMinutes").value(5));
        this.mockMvc.perform(get("/api/studies").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(studyId));
        this.mockMvc.perform(get("/api/reviews").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(reviewId));
    }

    @Test
    void directCreationRejectsPastMissingAndMalformedDatesAndAcceptsFutureDate() throws Exception {
        String token = this.newAccountToken();
        this.schedule(token, new ScheduledStudyRequest(LocalDate.now().minusDays(1), "Física", 2, 25, 5))
                .andExpect(status().isBadRequest());
        this.schedule(token, new ScheduledStudyRequest(null, "Física", 2, 25, 5))
                .andExpect(status().isBadRequest());
        this.schedule(token, Map.of("date", "2024-02-30", "subject", "Física", "sessionCount", 2,
                        "studyMinutes", 25, "breakMinutes", 5))
                .andExpect(status().isBadRequest());
        this.sync(token, new SyncRequest(0, List.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(0));
        this.schedule(token, new ScheduledStudyRequest(LocalDate.now().plusDays(1), "Física", 2, 25, 5))
                .andExpect(status().isCreated());
    }

    @Test
    void syncRejectsSchedulesWithoutDateOrWithInvalidDurations() throws Exception {
        String token = this.newAccountToken();
        var undated = new ScheduledStudyRequest(null, "Física", 2, 25, 5);
        var invalidDuration = new ScheduledStudyRequest(LocalDate.now().minusDays(1), "Física", 2, 25, 0);
        this.sync(token, new SyncRequest(0, List.of(
                        this.upsert(SyncEntityType.SCHEDULED_STUDY, UUID.randomUUID().toString(), undated))))
                .andExpect(status().isBadRequest());
        this.sync(token, new SyncRequest(0, List.of(
                        this.upsert(SyncEntityType.SCHEDULED_STUDY, UUID.randomUUID().toString(), invalidDuration))))
                .andExpect(status().isBadRequest());
        this.sync(token, new SyncRequest(0, List.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(0));
    }

    private String newAccountToken() {
        return PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());
    }

    private SyncChange upsert(SyncEntityType type, String id, Object payload) {
        return new SyncChange(UUID.randomUUID().toString(), type, id, SyncOperation.UPSERT, 0,
                this.objectMapper.valueToTree(payload));
    }

    private ResultActions sync(String token, SyncRequest request) throws Exception {
        return this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(request)));
    }

    private ResultActions schedule(String token, Object request) throws Exception {
        return this.mockMvc.perform(post("/api/studies/scheduled").header("Authorization", token)
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(request)));
    }
}
