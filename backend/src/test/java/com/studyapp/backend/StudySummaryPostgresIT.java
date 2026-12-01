package com.studyapp.backend;

import com.studyapp.backend.repository.StudyDataRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.service.AccountEmailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}",
        "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc
@Transactional
class StudySummaryPostgresIT {
    private final String accountId = UUID.randomUUID().toString();
    private final String otherAccountId = UUID.randomUUID().toString();

    @Autowired
    private StudyDataRepository studyDataRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private AccountEmailSender accountEmailSender;

    @BeforeEach
    void insertStudiesAroundCalendarBoundaries() {
        PostgresTestAccount.create(this.jdbcTemplate, this.accountId);
        PostgresTestAccount.create(this.jdbcTemplate, this.otherAccountId);
        this.insertStudy(this.accountId, "2023-12-31", 120);
        this.insertStudy(this.accountId, "2024-01-01", 45);
        this.insertStudy(this.accountId, "2024-01-31", 50);
        this.insertStudy(this.accountId, "2024-02-01", 60);
        this.insertStudy(this.accountId, "2024-02-29", 120);
        this.insertStudy(this.accountId, "2024-03-01", 240);
        this.insertStudy(this.accountId, "2025-01-01", 480);
        this.insertStudy(this.otherAccountId, "2024-01-01", 600);
        this.insertStudy(this.otherAccountId, "2024-04-01", 720);
    }

    @ParameterizedTest
    @CsvSource({
            "2023-12-31, 2",
            "2024-01-15, 1",
            "2024-02-29, 3",
            "2024-03-01, 4",
            "2024-04-15, 0",
            "2025-01-01, 8"
    })
    void totalsWholeHoursOnlyForRequestedMonthAndOwner(LocalDate date, int expectedHours) {
        assertThat(this.studyDataRepository.monthlyHours(date, this.accountId)).isEqualTo(expectedHours);
    }

    @Test
    void servesSummaryForAuthenticatedAccount() throws Exception {
        String owner = UUID.randomUUID().toString();
        String token = PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, owner);
        LocalDate today = LocalDate.now();
        this.insertStudy(owner, today.withDayOfMonth(1).toString(), 150);
        this.insertStudy(this.otherAccountId, today.toString(), 600);

        this.mockMvc.perform(get("/api/studies/summary")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyStudyHours").value(2));
    }

    private void insertStudy(String ownerId, String date, int minutes) {
        this.studyDataRepository.insertStudy(UUID.randomUUID().toString(), ownerId,
                LocalDate.parse(date), "Matemática", "", minutes, 1);
    }
}
