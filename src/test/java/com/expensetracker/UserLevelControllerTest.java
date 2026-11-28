package com.expensetracker;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.contains;

class UserLevelControllerTest {

    @Test
    void returnsAllLevelsInAscendingOrder() throws Exception {
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new UserLevelController())
                .build();

        mockMvc.perform(get("/api/levels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[*].code", contains(
                        "NOVICE", "AMATEUR", "PRACTITIONER",
                        "EXPERT", "GURU", "ORACLE"
                )))
                .andExpect(jsonPath("$[0].displayName").value("Профан"))
                .andExpect(jsonPath("$[5].displayName").value("Оракул"));
    }

    @Test
    void returnsEmptyHistoryForNewSession() throws Exception {

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new UserLevelController())
                .build();

        mockMvc.perform(get("/api/levels/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsClosedMonthHistoryFromSession() throws Exception {
        YearMonth february = YearMonth.of(2027, 2);
        MonthlyBudgetStore budgetStore = new MonthlyBudgetStore();
        ExpenseStore expenseStore = new ExpenseStore();

        budgetStore.save(february, new BigDecimal("250.00"));
        expenseStore.add(new Expense(
                february.atDay(1), new BigDecimal("250"), "Транспорт", true
        ));

        MonthlyLevelService service = new MonthlyLevelService(
                budgetStore, expenseStore, new BudgetCalculator(), new UserLevelCalculator()
        );
        UserLevelProgress progress = UserLevelProgress.forNewUser(service);
        progress.closeMonth(february, february.plusMonths(1));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new UserLevelController())
                .build();

        mockMvc.perform(get("/api/levels/history")
                        .sessionAttr("userLevelProgress", progress))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].month").value("2027-02"))
                .andExpect(jsonPath("$[0].level.code").value("AMATEUR"))
                .andExpect(jsonPath("$[0].level.displayName").value("Любитель"));
    }
}
