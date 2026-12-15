package com.expensetracker;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

@Service
public class BudgetPlanService {

    private final MonthlyBudgetStore monthlyBudgetStore;

    public BudgetPlanService(
            MonthlyBudgetStore monthlyBudgetStore) {

        this.monthlyBudgetStore = monthlyBudgetStore;
    }

    public BudgetSaveResult saveBudget(
            YearMonth month,
            BigDecimal amount) {

        Optional<BigDecimal> existingBudget = monthlyBudgetStore.saveIfAbsent(month, amount);

        if (existingBudget.isEmpty()) {
            return BudgetSaveResult.CREATED;
        }

        BigDecimal budget = existingBudget.orElseThrow();

        if (budget.compareTo(amount) == 0) {
            return BudgetSaveResult.UNCHANGED;
        }
        return BudgetSaveResult.CONFLICT;
    }

    public Optional<BigDecimal> findBudget(YearMonth month) {
        return monthlyBudgetStore.find(month);
    }
}
