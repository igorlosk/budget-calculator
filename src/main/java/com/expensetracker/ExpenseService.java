package com.expensetracker;

import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.Objects;

@Service
public class ExpenseService {

    private final ExpenseStore expenseStore;
    private final GamePeriodService gamePeriodService;

    public ExpenseService(
            ExpenseStore expenseStore,
            GamePeriodService gamePeriodService) {

        this.expenseStore = expenseStore;
        this.gamePeriodService = gamePeriodService;
    }

    public ExpenseSaveResult addExpense(Expense expense) {

        YearMonth expenseDate = YearMonth.from(expense.date());
        YearMonth currentMonth = gamePeriodService.currentMonth();

        if (expenseDate.isBefore(currentMonth)) {
            return ExpenseSaveResult.PAST_MONTH;
        }

        expenseStore.add(expense);

        return ExpenseSaveResult.CREATED;
    }
}
