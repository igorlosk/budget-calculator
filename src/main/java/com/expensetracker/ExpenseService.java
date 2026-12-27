package com.expensetracker;

import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.Optional;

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

        YearMonth expenseMonth = YearMonth.from(expense.date());
        YearMonth currentMonth = gamePeriodService.currentMonth();

        if (expenseMonth.isBefore(currentMonth)) {
            return ExpenseSaveResult.PAST_MONTH;
        }

        expenseStore.add(expense);

        return ExpenseSaveResult.CREATED;
    }

    public ExpenseUpdateResult updateExpense(long id, Expense expense) {

        Optional<Expense> expenseById = expenseStore.findById(id);

        if (expenseById.isEmpty()) {
            return ExpenseUpdateResult.NOT_FOUND;
        }

        Expense existingExpense = expenseById.get();

        YearMonth currentMonth = gamePeriodService.currentMonth();
        YearMonth expenseMonth = YearMonth.from(existingExpense.date());
        YearMonth newMonth = YearMonth.from(expense.date());

        if (expenseMonth.isBefore(currentMonth) || newMonth.isBefore(expenseMonth)) {
            return ExpenseUpdateResult.PAST_MONTH;
        }

        boolean updated = expenseStore.updateById(id, expense);

        if (updated) {
            return ExpenseUpdateResult.UPDATED;
        }

        return ExpenseUpdateResult.NOT_FOUND;
    }
}
