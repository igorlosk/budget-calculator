package com.expensetracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;

import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.mockito.Mockito.when;


@AutoConfigureMockMvc
@SpringBootTest
public class MonthlyBudgetSessionTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setUp() {

        when(clock.getZone())
                .thenReturn(ZoneId.of("Europe/Moscow"));

        when(clock.instant())
                .thenReturn(
                        Instant.parse("2026-10-16T09:00:00Z")
                );
    }

    @Test
    void closingMonthUsesOnlyBudgetAndExpensesFromSameSession() throws Exception {

        MockHttpSession first = new MockHttpSession();
        MockHttpSession second = new MockHttpSession();

        String amount = """
                {"amount":250}
                """;

        String newExpenseRequest = """
                {
                  "date": "2026-10-15",
                  "amount": 250,
                  "category": "Транспорт",
                  "mandatory": true
                }
                """;

        mockMvc.perform(put("/api/budgets/2026-10")
                        .session(first)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(amount))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(first)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newExpenseRequest))
                .andExpect(status().isCreated());

        when(clock.instant()).thenReturn(Instant.parse("2026-11-01T09:00:00Z"));

        mockMvc.perform(get("/api/budget/monthly-report")
                        .param("month", "2026-10")
                        .session(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(0));

        mockMvc.perform(put("/api/levels/history/2026-10").session(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("NOVICE"));

        mockMvc.perform(put("/api/levels/history/2026-10").session(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));
    }

    @Test
    void keepsSeparateBudgetsForSameMonthAcrossSessions() throws Exception {
        MockHttpSession first = new MockHttpSession();
        MockHttpSession second = new MockHttpSession();
        LocalDate date = LocalDate.of(2026, 10, 1);

        mockMvc.perform(put("/api/budgets/2026-10").session(first)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":3100}"))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/budgets/2026-10").session(second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":6200}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date.toString())
                        .session(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(3100));

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date.toString())
                        .session(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(6200));
    }

    @Test
    void keepsMonthlyExpenseTotalsSeparateAcrossSessions() throws Exception {
        MockHttpSession first = new MockHttpSession();
        MockHttpSession second = new MockHttpSession();

        String expense1 = """
                 {
                  "date": "2026-10-15",
                  "amount": 250,
                  "category": "Транспорт",
                  "mandatory": true
                }
                """;

        String expense2 = """
                {
                  "date": "2026-10-15",
                  "amount": 90,
                  "category": "Транспорт",
                  "mandatory": false
                }
                """;

        mockMvc.perform(post("/api/expenses").session(first)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expense1))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses").session(second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expense2))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budget/monthly-report").param("month", "2026-10")
                        .session(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(250))
                .andExpect(jsonPath("$.mandatorySpent").value(250))
                .andExpect(jsonPath("$.unmarkedSpent").value(0))
                .andExpect(jsonPath("$.byCategory['Транспорт']").value(250));

        mockMvc.perform(get("/api/budget/monthly-report").param("month", "2026-10")
                        .session(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(90))
                .andExpect(jsonPath("$.mandatorySpent").value(0))
                .andExpect(jsonPath("$.unmarkedSpent").value(90))
                .andExpect(jsonPath("$.byCategory['Транспорт']").value(90));
    }

    @Test
    void rejectsClosingCurrentMonthUsingInjectedClock() throws Exception {

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/levels/history/2026-10")
                        .session(session))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/levels/history")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/levels/current")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("NOVICE"));
    }

    @Test
    void allowsClosingMonthOnlyAfterNextMonthStarts() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/budgets/2026-10")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 31000
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-10-15",
                                  "amount": 1000,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/levels/history/2026-10")
                        .session(session))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/levels/history")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        when(clock.instant()).thenReturn(Instant.parse("2026-11-01T09:00:00Z"));

        mockMvc.perform(put("/api/levels/history/2026-10")
                        .session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/levels/current")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/history")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
