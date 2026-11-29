package com.expensetracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@AutoConfigureMockMvc
@SpringBootTest
public class MonthlyBudgetSessionTest {

    @Autowired
    private MockMvc mockMvc;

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
}
