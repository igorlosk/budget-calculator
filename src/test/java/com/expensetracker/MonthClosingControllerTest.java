package com.expensetracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class MonthClosingControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        YearMonth october = YearMonth.of(2026, 10);
        MonthlyBudgetStore budgetStore = new MonthlyBudgetStore();
        ExpenseStore expenseStore = new ExpenseStore();

        budgetStore.save(october, new BigDecimal("250.00"));
        expenseStore.add(new Expense(
                october.atDay(1), new BigDecimal("250"), "Транспорт", true
        ));

        MonthlyLevelService service = new MonthlyLevelService(
                budgetStore, expenseStore, new BudgetCalculator(), new UserLevelCalculator()
        );

        Clock clock = Clock.fixed(
                Instant.parse("2026-11-15T09:00:00Z"),
                ZoneId.of("Europe/Moscow")
        );

        GamePeriodService gamePeriodService =
                new GamePeriodService(clock);

        mockMvc = MockMvcBuilders.standaloneSetup(
                new MonthClosingController(service, gamePeriodService),
                new UserLevelController()
        ).build();
    }

    @Test
    void closingSameMonthTwiceReturnsSameLevelAndOneHistoryEntry() throws Exception {

        MockHttpSession session = new MockHttpSession();

        String url = "/api/levels/history/2026-10";

        mockMvc.perform(put(url).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(put(url).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/history").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].month").value("2026-10"))
                .andExpect(jsonPath("$[0].level.code").value("AMATEUR"));
    }

    @Test
    void rejectsFutureMonthAndPreservesHistory() throws Exception {
        MockHttpSession session = new MockHttpSession();
        YearMonth futureMonth = YearMonth.of(2026, 12);

        mockMvc.perform(put("/api/levels/history/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(put("/api/levels/history/{month}", futureMonth).session(session))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/levels/history").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].month").value("2026-10"))
                .andExpect(jsonPath("$[0].level.code").value("AMATEUR"));
    }

    @Test
    void returnsCurrentLevelBeforeAndAfterClosingMonth() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/api/levels/current").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("NOVICE"))
                .andExpect(jsonPath("$.displayName").value("Профан"));

        mockMvc.perform(put("/api/levels/history/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/current").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("AMATEUR"))
                .andExpect(jsonPath("$.displayName").value("Любитель"));
    }

    @Test
    void closingMonthInOneSessionKeepsOtherSessionAtNovice() throws Exception {

        MockHttpSession firstSession = new MockHttpSession();
        MockHttpSession secondSession = new MockHttpSession();

        mockMvc.perform(put("/api/levels/history/2026-10").session(firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/current").session(secondSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("NOVICE"));

        mockMvc.perform(get("/api/levels/history").session(secondSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/api/levels/current").session(firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("AMATEUR"));
    }

    @Test
    void returnsHistoricalLevelOnlyAfterMonthIsClosed() throws Exception {

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/api/levels/history/2026-10").session(session))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/levels/history/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/history/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-10"))
                .andExpect(jsonPath("$.level.code").value("AMATEUR"))
                .andExpect(jsonPath("$.level.displayName").value("Любитель"));
    }

    @Test
    void returnsNotFoundForMissingMonthWhenHistoryExists() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/levels/history/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.code").value("AMATEUR"));

        mockMvc.perform(get("/api/levels/history/2026-09").session(session))
                .andExpect(status().isNotFound());
    }
}
