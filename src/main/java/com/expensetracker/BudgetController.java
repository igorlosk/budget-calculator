package com.expensetracker;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
public class BudgetController {

    private final BudgetCalculator budgetCalculator;
    private final ExpenseStore expenseStore;
    private final MonthlyBudgetStore monthlyBudgetStore;
    private final BudgetPlanService budgetPlanService;
    private final ExpenseService expenseService;


    public BudgetController(
            BudgetCalculator budgetCalculator,
            ExpenseStore expenseStore,
            MonthlyBudgetStore monthlyBudgetStore,
            BudgetPlanService budgetPlanService,
            ExpenseService expenseService) {
        this.budgetCalculator = budgetCalculator;
        this.expenseStore = expenseStore;
        this.monthlyBudgetStore = monthlyBudgetStore;
        this.budgetPlanService = budgetPlanService;
        this.expenseService = expenseService;
    }

    @GetMapping("/api/budget/daily-summary")
    public DailyBudgetSummary dailySummary(
            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        BigDecimal budget = monthlyBudgetStore.find(YearMonth.from(date))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Бюджет на этот месяц ещё не задан"));
        return budgetCalculator.dailySummary(budget, expenseStore.findAll(), date);

    }

    @PostMapping("/api/expenses")
    public ResponseEntity<Void> addExpense(@RequestBody Expense expense) {

        ExpenseSaveResult expenseSaveResult = expenseService.addExpense(expense);

        return switch (expenseSaveResult) {
            case CREATED -> ResponseEntity.status(HttpStatus.CREATED).build();
            case PAST_MONTH -> ResponseEntity.status(HttpStatus.CONFLICT).build();
        };
    }

    @GetMapping("/api/expenses")
    public List<ExpenseResponse> listExpenses(
            @RequestParam("month")
            @DateTimeFormat(pattern = "uuuu-MM") YearMonth month,

            @RequestParam(name = "category", required = false)
            String category,

            @RequestParam(name = "mandatory", required = false)
            Boolean mandatory
    ) {
        return expenseStore.findAllWithIds()
                .entrySet()
                .stream()
                .map(entry -> ExpenseResponse.from(
                        entry.getKey(),
                        entry.getValue()
                ))
                .filter(expense ->
                        YearMonth.from(expense.date()).equals(month))
                .filter(expense ->
                        category == null || category.equals(expense.category()))
                .filter(expense ->
                        mandatory == null || expense.mandatory() == mandatory)
                .sorted(Comparator.comparing(ExpenseResponse::date).reversed())
                .toList();
    }

    @PutMapping("/api/budgets/{month}")
    public ResponseEntity<Void> saveMonthlyBudget(
            @PathVariable("month")
            @DateTimeFormat(pattern = "uuuu-MM")
            YearMonth month,

            @RequestBody MonthlyBudgetRequest request) {

        BudgetSaveResult result = budgetPlanService.saveBudget(month, request.amount());

        return switch (result) {
            case CREATED -> ResponseEntity.status(HttpStatus.CREATED).build();

            case UNCHANGED -> ResponseEntity.noContent().build();

            case CONFLICT, PAST_MONTH -> ResponseEntity.status(HttpStatus.CONFLICT).build();
        };
    }

    @GetMapping("/api/budget/category-report")
    public Map<String, BigDecimal> ByCategoryThroughDate(
            @RequestParam("month") @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
        List<Expense> all = expenseStore.findAll();
        return budgetCalculator.totalByCategoryThroughDate(all, month.atEndOfMonth());
    }

    @GetMapping("/api/budget/monthly-report")
    public MonthlyExpenseReport monthlyExpenseReport(
            @RequestParam("month") @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
        return budgetCalculator.monthlyExpenseReport(expenseStore.findAll(), month);
    }

    @DeleteMapping("/api/expenses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExpense(@PathVariable("id") long id) {
        if (!expenseStore.deleteById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Расход не найден"
            );
        }
    }

    @PutMapping("/api/expenses/{id}")
    public ResponseEntity<Void> updateExpense(
            @PathVariable("id") long id,
            @RequestBody Expense expense) {

        ExpenseUpdateResult result = expenseService.updateExpense(id, expense);

        return switch (result) {
            case UPDATED -> ResponseEntity.status(HttpStatus.NO_CONTENT).build();

            case NOT_FOUND -> ResponseEntity.status(HttpStatus.NOT_FOUND).build();

            case PAST_MONTH -> ResponseEntity.status(HttpStatus.CONFLICT).build();
        };
    }

    @GetMapping("/api/budgets/{month}")
    public MonthlyBudgetResponse getMonthlyBudget(
            @PathVariable("month")
            @DateTimeFormat(pattern = "uuuu-MM")
            YearMonth month) {

        BigDecimal amount = budgetPlanService.findBudget(month).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Бюджет не установлен")
        );
        return new MonthlyBudgetResponse(month, amount);
    }
}
