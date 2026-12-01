package com.studyapp.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc
class InvalidSyncChangePostgresIT {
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
    private final LocalDate date = LocalDate.of(2024, 2, 29);

    @Test
    void directAndSyncAcceptLimitsAndRejectOverLimitFields() throws Exception {
        String token = this.token();
        String subject = "s".repeat(120);
        String description = "d".repeat(2000);
        var valid = new StudyRequest(this.date, subject, description, 1440, 2);

        this.postStudy(token, valid).andExpect(status().isCreated());
        this.sync(token, this.change(valid)).andExpect(status().isOk());

        this.assertBothReject(token, new StudyRequest(this.date, subject + "s", description, 1440, 2), "subject");
        this.assertBothReject(token, new StudyRequest(this.date, subject, description + "d", 1440, 2), "description");
        this.assertBothReject(token, new StudyRequest(this.date, subject, description, 1441, 2), "durationMinutes");
        this.assertBothReject(token, new StudyRequest(this.date, subject, "", 0, 2), "durationMinutes");
    }

    @Test
    void identifiesTheOperationAndDrainsValidNeighborsAfterCorrectionAndDiscard() throws Exception {
        String token = this.token();
        var valid = new StudyRequest(this.date, "Física", "", 25, 1);
        var first = this.change(valid);
        var badDuration = this.change(new StudyRequest(this.date, "Física", "", 1441, 2));
        var badSubject = this.change(new StudyRequest(this.date, "a".repeat(121), "", 25, 1));
        var last = this.change(valid);

        this.sync(token, first, badDuration, badSubject, last).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.changeId").value(badDuration.changeId()));
        this.assertStudyCount(token, 0);

        var corrected = new SyncChange(UUID.randomUUID().toString(), badDuration.entityType(), badDuration.entityId(),
                badDuration.operation(), badDuration.baseVersion(),
                this.objectMapper.valueToTree(new StudyRequest(this.date, "Física", "", 1440, 2)));
        this.sync(token, first, corrected, badSubject, last).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.changeId").value(badSubject.changeId()));
        this.assertStudyCount(token, 0);

        this.sync(token, first, corrected, last).andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted.length()").value(3))
                .andExpect(jsonPath("$.changes.length()").value(3))
                .andExpect(jsonPath("$.changes[1].entityId").value(corrected.entityId()))
                .andExpect(jsonPath("$.changes[1].payload.durationMinutes").value(1440));
        this.assertStudyCount(token, 3);
    }

    private void assertBothReject(String token, StudyRequest request, String field) throws Exception {
        var change = this.change(request);
        this.postStudy(token, request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString(field)));
        this.sync(token, change).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.changeId").value(change.changeId()))
                .andExpect(jsonPath("$.detail").value(containsString(field)));
    }

    private void assertStudyCount(String token, int count) throws Exception {
        this.mockMvc.perform(get("/api/studies").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(count));
    }

    private String token() {
        return PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());
    }

    private SyncChange change(StudyRequest request) {
        return new SyncChange(UUID.randomUUID().toString(), SyncEntityType.STUDY, UUID.randomUUID().toString(),
                SyncOperation.UPSERT, 0, this.objectMapper.valueToTree(request));
    }

    private ResultActions postStudy(String token, StudyRequest request) throws Exception {
        return this.mockMvc.perform(post("/api/studies").header("Authorization", token)
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(request)));
    }

    private ResultActions sync(String token, SyncChange... changes) throws Exception {
        return this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                .contentType("application/json")
                .content(this.objectMapper.writeValueAsBytes(new SyncRequest(0, List.of(changes)))));
    }
}
