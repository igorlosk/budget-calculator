package com.expensetracker;


import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;


@SpringBootTest
@AutoConfigureMockMvc
public class BudgetControllerTest {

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
                        Instant.parse("2026-12-16T09:00:00Z")
                );
    }


    @Test
    void rejectsNegativeExpenseAndPreservesDailySummary() throws Exception {
        /*
        @SpringBootTest загружает приложение с твоими BudgetController, ExpenseStore и BudgetCalculator.
        @AutoConfigureMockMvc подготавливает MockMvc, а @Autowired передаёт его в поле теста. Поэтому запускать
        BudgetApplication отдельно не требуется.

        Цепочку удобно читать слева направо: perform выполняет запрос, andExpect проверяет результат,
        andReturn даёт доступ к ответу. В первом GET нужен andReturn(), потому что тело ответа пригодится в
        третьем шаге. В POST достаточно проверить статус 400.

        Последняя строка сравнивает два ответа как JSON. JsonCompareMode.STRICT проверяет состав и значения
        полей, при этом порядок полей объекта может различаться. Если сервер вернёт 400, но всё же учтёт
        отрицательную сумму, проверка статуса пройдёт, а сравнение сводок обнаружит ошибку.
         */

        String summaryUrl = "/api/budget/daily-summary";
        String date = "2026-11-03";

        // 1. Запрашиваем сводку и запоминаем ответ.
        String summaryBefore = mockMvc.perform(get(summaryUrl).param("date", date))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 2. Отправляем расход с отрицательной суммой.
        String invalidExpense = """
                {
                  "date": "2026-11-03",
                  "amount": -250,
                  "category": "Транспорт",
                  "mandatory": true
                }
                """;

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidExpense))
                .andExpect(status().isBadRequest());

        // 3. Запрашиваем сводку ещё раз и сравниваем с первым ответом.
        mockMvc.perform(get(summaryUrl).param("date", date))
                .andExpect(status().isOk())
                .andExpect(content().json(summaryBefore, JsonCompareMode.STRICT));
    }

    @Test
    void addsExpenseAndUpdatesDailySummary() throws Exception {

        when(clock.instant())
                .thenReturn(
                        Instant.parse("2026-11-16T09:00:00Z")
                );

        String summaryUrl = "/api/budget/daily-summary";
        String date = "2026-11-04";

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get(summaryUrl).param("date", date)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spentToday").value(0));

        String newExpenseRequest = """
                {
                  "date": "2026-11-04",
                  "amount": 250,
                  "category": "Транспорт",
                  "mandatory": true
                }
                """;

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newExpenseRequest))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spentToday").value(250))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(27700));
    }

    @Test
    void carriesOverspendingIntoNextDayAvailableAmount() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String summaryUrl = "/api/budget/daily-summary";

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 30000}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-01",
                                  "amount": 1250,
                                  "category": "Еда",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get(summaryUrl)
                        .session(session)
                        .param("date", "2027-04-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000))
                .andExpect(jsonPath("$.spentToday").value(1250))
                .andExpect(jsonPath("$.balanceThroughDate").value(-250))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(28750));

        mockMvc.perform(get(summaryUrl)
                        .session(session)
                        .param("date", "2027-04-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(750))
                .andExpect(jsonPath("$.spentToday").value(0))
                .andExpect(jsonPath("$.balanceThroughDate").value(750))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(28750));
    }

    @Test
    void startsNewMonthWithItsOwnBudgetAfterPreviousMonthOverspending() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String summaryUrl = "/api/budget/daily-summary";

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 30000}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/budgets/2027-05")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 62000}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-30",
                                  "amount": 30500,
                                  "category": "Покупки",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get(summaryUrl)
                        .session(session)
                        .param("date", "2027-04-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(30000))
                .andExpect(jsonPath("$.spentToday").value(30500))
                .andExpect(jsonPath("$.balanceThroughDate").value(-500))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(-500));

        mockMvc.perform(get(summaryUrl)
                        .session(session)
                        .param("date", "2027-05-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(2000))
                .andExpect(jsonPath("$.spentToday").value(0))
                .andExpect(jsonPath("$.balanceThroughDate").value(2000))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(62000));
    }

    @Test
    void dailySummaryIncludesRoundingCentOnSecondDay() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String summaryUrl = "/api/budget/daily-summary";

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 1000}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-01",
                                  "amount": 33.33,
                                  "category": "Еда",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-02",
                                  "amount": 10.01,
                                  "category": "Транспорт",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get(summaryUrl)
                        .session(session)
                        .param("date", "2027-04-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(33.34))
                .andExpect(jsonPath("$.spentToday").value(10.01))
                .andExpect(jsonPath("$.balanceThroughDate").value(23.33))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(956.66));
    }

    @Test
    void listsIndividualExpensesForRequestedMonthNewestFirst() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-01",
                                  "amount": 100,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-05-01",
                                  "amount": 700,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-02",
                                  "amount": 50,
                                  "category": "Еда",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].date").value("2027-04-02"))
                .andExpect(jsonPath("$[0].amount").value(50))
                .andExpect(jsonPath("$[0].category").value("Еда"))
                .andExpect(jsonPath("$[0].mandatory").value(false))
                .andExpect(jsonPath("$[1].date").value("2027-04-01"))
                .andExpect(jsonPath("$[1].amount").value(100))
                .andExpect(jsonPath("$[1].category").value("Еда"))
                .andExpect(jsonPath("$[1].mandatory").value(true));

    }

    @Test
    void listsOnlyRequestedCategoryWithinMonth() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-02",
                                  "amount": 500,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-03",
                                  "amount": 350,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-01-01",
                                  "amount": 900,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-05",
                                  "amount": 500,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12")
                        .param("category", "Транспорт"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].date").value("2026-12-05"))
                .andExpect(jsonPath("$[0].category").value("Транспорт"))
                .andExpect(jsonPath("$[1].date").value("2026-12-02"))
                .andExpect(jsonPath("$[1].category").value("Транспорт"));

    }

    @ParameterizedTest
    @CsvSource({
            "true,  2026-12-01, 500",
            "false, 2026-12-03, 150"
    })
    void filtersMonthlyExpensesByCategoryAndMandatoryFlag(
            boolean mandatory,
            String expectedDate,
            int expectedAmount) throws Exception {

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-01",
                                  "amount": 500,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-03",
                                  "amount": 150,
                                  "category": "Еда",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-05",
                                  "amount": 700,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-01-01",
                                  "amount": 900,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12")
                        .param("category", "Еда")
                        .param("mandatory", Boolean.toString(mandatory)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].date").value(expectedDate))
                .andExpect(jsonPath("$[0].amount").value(expectedAmount))
                .andExpect(jsonPath("$[0].category").value("Еда"))
                .andExpect(jsonPath("$[0].mandatory").value(mandatory));
    }

    @Test
    void repeatedPutKeepsSameMonthlyBudget() throws Exception {
        String date = "2027-02-01";
        String budgetUrl = "/api/budgets/2027-02";
        String body = """
                {"amount": 28000}
                """;

        MockHttpSession session = new MockHttpSession();


        mockMvc.perform(put(budgetUrl)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(put(budgetUrl)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000.0))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(28000));
    }

    @Test
    void rejectsNegativeBudgetAndPreservesExistingPlan() throws Exception {
        String date = "2027-04-01";
        String budgetUrl = "/api/budgets/2027-04";
        String body = """
                {"amount": 30000}
                """;

        String invalidBudget = """
                {"amount": -500}
                """;

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put(budgetUrl)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(put(budgetUrl)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBudget))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000.0))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(30000));

    }

    @Test
    void acceptsZeroMonthlyBudget() throws Exception {
        String date = "2027-05-01";
        String budgetUrl = "/api/budgets/2027-05";

        String body = """
                        {"amount": 0}
                """;

        MockHttpSession session = new MockHttpSession();


        mockMvc.perform(put(budgetUrl)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(0.0))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(0));
    }

    @Test
    void returnsEmptyMonthlyReportWhenMonthHasNoExpenses() throws Exception {
        mockMvc.perform(get("/api/budget/monthly-report")
                        .param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(0))
                .andExpect(jsonPath("$.mandatorySpent").value(0))
                .andExpect(jsonPath("$.unmarkedSpent").value(0))
                .andExpect(jsonPath("$.byCategory").isMap())
                .andExpect(jsonPath("$.byCategory").isEmpty());
    }

    @Test
    void assignsDifferentIdsToIdenticalExpenses() throws Exception {

        MockHttpSession session = new MockHttpSession();

        String expense = """
                {
                  "date": "2027-04-05",
                  "amount": 350,
                  "category": "Кофе",
                  "mandatory": false
                }
                """;

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expense))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expense))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[1].id").isNumber())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number firstId = JsonPath.read(response, "$[0].id");
        Number secondId = JsonPath.read(response, "$[1].id");

        assertNotEquals(firstId.longValue(), secondId.longValue());
    }

    @Test
    void deletesExpenseByIdAndUpdatesDailySummary() throws Exception {

        MockHttpSession session = new MockHttpSession();

        LocalDate date = LocalDate.of(2027, 4, 1);

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 30000}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-01",
                                  "amount": 700,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-04-01",
                                  "amount": 300,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-04")
                        .param("category", "Кофе"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(300))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        mockMvc.perform(delete("/api/expenses/{id}", expenseId.longValue())
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].date").value("2027-04-01"))
                .andExpect(jsonPath("$[0].amount").value(700))
                .andExpect(jsonPath("$[0].category").value("Еда"))
                .andExpect(jsonPath("$[0].mandatory").value(true));

        mockMvc.perform(get("/api/budget/daily-summary").param("date", date.toString())
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000))
                .andExpect(jsonPath("$.spentToday").value(700))
                .andExpect(jsonPath("$.balanceThroughDate").value(300))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(29300));
    }

    @Test
    void returnsNotFoundWhenDeletingSameExpenseTwice() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-05-10",
                                  "amount": 450,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-05")
                        .param("category", "Кофе"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(450))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        mockMvc.perform(delete("/api/expenses/{id}", expenseId.longValue())
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/expenses/{id}", expenseId.longValue())
                        .session(session))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deletingExpenseDoesNotAffectAnotherSession() throws Exception {

        MockHttpSession firstSession = new MockHttpSession();
        MockHttpSession secondSession = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(firstSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-06-10",
                                  "amount": 500,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(secondSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-06-10",
                                  "amount": 900,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        String firstResponse = mockMvc.perform(get("/api/expenses")
                        .session(firstSession)
                        .param("month", "2027-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String secondResponse = mockMvc.perform(get("/api/expenses")
                        .session(secondSession)
                        .param("month", "2027-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(900))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number firstId = JsonPath.read(firstResponse, "$[0].id");
        Number secondId = JsonPath.read(secondResponse, "$[0].id");

        assertEquals(firstId.longValue(), secondId.longValue());

        mockMvc.perform(delete("/api/expenses/{id}",
                        firstId.longValue())
                        .session(firstSession))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/expenses")
                        .session(firstSession)
                        .param("month", "2027-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/expenses")
                        .session(secondSession)
                        .param("month", "2027-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(900))
                .andExpect(jsonPath("$[0].category").value("Транспорт"))
                .andExpect(jsonPath("$[0].mandatory").value(true))
                .andExpect(jsonPath("$[0].id").value(secondId.longValue()));
    }

    @Test
    void updatesExistingExpenseAndPreservesId() throws Exception {

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-07-01",
                                  "amount": 500,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Кофе"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        mockMvc.perform(put("/api/expenses/{id}", expenseId.longValue())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-07-02",
                                  "amount": 750,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(750))
                .andExpect(jsonPath("$[0].category").value("Еда"))
                .andExpect(jsonPath("$[0].mandatory").value(true))
                .andExpect(jsonPath("$[0].date").value("2027-07-02"))
                .andExpect(jsonPath("$[0].id").value(expenseId.longValue()));

    }

    @Test
    void movingExpenseToAnotherMonthUpdatesBothMonthlyReports() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-07-15",
                                  "amount": 500,
                                  "category": "Кофе",
                                  "mandatory": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-07-31",
                                  "amount": 1200,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budget/monthly-report")
                        .session(session)
                        .param("month", "2027-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(1700))
                .andExpect(jsonPath("$.mandatorySpent").value(1200))
                .andExpect(jsonPath("$.unmarkedSpent").value(500))
                .andExpect(jsonPath("$.byCategory['Кофе']").value(500))
                .andExpect(jsonPath("$.byCategory['Транспорт']").value(1200));

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-07")
                        .param("category", "Транспорт"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        mockMvc.perform(put("/api/expenses/{id}", expenseId.longValue())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-08-01",
                                  "amount": 1200,
                                  "category": "Транспорт",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/budget/monthly-report")
                        .session(session)
                        .param("month", "2027-07"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(500))
                .andExpect(jsonPath("$.mandatorySpent").value(0))
                .andExpect(jsonPath("$.unmarkedSpent").value(500))
                .andExpect(jsonPath("$.byCategory['Кофе']").value(500))
                .andExpect(jsonPath("$.byCategory['Транспорт']").doesNotExist());

        mockMvc.perform(get("/api/budget/monthly-report")
                        .session(session)
                        .param("month", "2027-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSpent").value(1200))
                .andExpect(jsonPath("$.mandatorySpent").value(1200))
                .andExpect(jsonPath("$.unmarkedSpent").value(0))
                .andExpect(jsonPath("$.byCategory['Транспорт']").value(1200))
                .andExpect(jsonPath("$.byCategory['Кофе']").doesNotExist());


        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2027-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(1200))
                .andExpect(jsonPath("$[0].category").value("Транспорт"))
                .andExpect(jsonPath("$[0].mandatory").value(true))
                .andExpect(jsonPath("$[0].date").value("2027-08-01"))
                .andExpect(jsonPath("$[0].id").value(expenseId.longValue()));
    }

    @Test
    void rejectsChangingAlreadyEstablishedMonthlyBudget() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 30000
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/budgets/2027-04")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 40000
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", "2027-04-01")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000))
                .andExpect(jsonPath("$.spentToday").value(0))
                .andExpect(jsonPath("$.balanceThroughDate").value(1000))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(30000));
    }

    @Test
    void acceptsRepeatedBudgetWithDifferentDecimalScale() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/budgets/2027-05")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 31000
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/budgets/2027-05")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 31000.00
                                }
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/budget/daily-summary").param("date", "2027-05-01")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAtStartOfDay").value(1000))
                .andExpect(jsonPath("$.spentToday").value(0))
                .andExpect(jsonPath("$.balanceThroughDate").value(1000))
                .andExpect(jsonPath("$.remainingMonthlyBudget").value(31000));
    }

    @Test
    void returnsEstablishedMonthlyBudget() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/budgets/2027-06")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 45000
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2027-06-01",
                                  "amount": 1500,
                                  "category": "Еда",
                                  "mandatory": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budgets/2027-06")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2027-06"))
                .andExpect(jsonPath("$.amount").value(45000));
    }

    @Test
    void returnsNotFoundWhenMonthlyBudgetIsMissing() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/api/budgets/2027-08")
                        .session(session))
                .andExpect(status().isNotFound());

    }

    @Test
    void returnsZeroBudgetWhenExplicitlyEstablished() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(put("/api/budgets/2027-09")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 0
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/budgets/2027-09")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2027-09"))
                .andExpect(jsonPath("$.amount").value(0));
    }

    @Test
    void rejectsExpenseForPastMonth() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                   "date": "2026-11-30",
                                   "amount": 500,
                                   "category": "Транспорт",
                                   "mandatory": true
                                 }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-11")
                        .param("category", "Транспорт"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void acceptsExpenseForEarlierDayOfCurrentMonth() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "date": "2026-12-01",
                                    "amount": 500,
                                    "category": "Транспорт",
                                    "mandatory": true
                                  }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Транспорт"))
                .andExpect(jsonPath("$[0].mandatory").value(true))
                .andExpect(jsonPath("$[0].date").value("2026-12-01"));
    }

    @Test
    void rejectsMovingExpenseToPastMonth() throws Exception {

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                   "date": "2026-12-10",
                                   "amount": 500,
                                   "category": "Кофе",
                                   "mandatory": false
                                 }
                                """))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Кофе"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        mockMvc.perform(put("/api/expenses/{id}", expenseId.longValue())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                   "date": "2026-10-15",
                                   "amount": 750,
                                   "category": "Еда",
                                   "mandatory": true
                                 }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Кофе"))
                .andExpect(jsonPath("$[0].mandatory").value(false))
                .andExpect(jsonPath("$[0].date").value("2026-12-10"))
                .andExpect(jsonPath("$[0].id").value(expenseId.longValue()));

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsUpdatingExpenseFromPastMonth() throws Exception {
        MockHttpSession session = new MockHttpSession();

        when(clock.instant()).thenReturn(Instant.parse("2026-10-16T09:00:00Z"));

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "date": "2026-10-10",
                                    "amount": 500,
                                    "category": "Кофе",
                                    "mandatory": false
                                  }
                                """))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Кофе"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number expenseId = JsonPath.read(response, "$[0].id");

        when(clock.instant()).thenReturn(Instant.parse("2026-12-16T09:00:00Z"));

        mockMvc.perform(put("/api/expenses/{id}", expenseId.longValue())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "date": "2026-12-10",
                                    "amount": 900,
                                    "category": "Транспорт",
                                    "mandatory": true
                                  }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(500))
                .andExpect(jsonPath("$[0].category").value("Кофе"))
                .andExpect(jsonPath("$[0].mandatory").value(false))
                .andExpect(jsonPath("$[0].date").value("2026-10-10"))
                .andExpect(jsonPath("$[0].id").value(expenseId.longValue()));

        mockMvc.perform(get("/api/expenses")
                        .session(session)
                        .param("month", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
