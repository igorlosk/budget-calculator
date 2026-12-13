package com.expensetracker;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@SessionScope
public class MonthlyBudgetStore {

    private final Map<YearMonth, BigDecimal> budgets =
            new ConcurrentHashMap<>();

    public MonthlyBudgetStore() {
        save(
                YearMonth.of(2026, Month.NOVEMBER),
                new BigDecimal("30000")
        );
    }

    public boolean save(YearMonth month, BigDecimal amount) {
        return saveIfAbsent(month, amount).isEmpty();
    }

    public Optional<BigDecimal> saveIfAbsent(
            YearMonth month,
            BigDecimal amount) {

        Objects.requireNonNull(month, "month is required");
        Objects.requireNonNull(amount, "amount is required");

        return Optional.ofNullable(
                budgets.putIfAbsent(month, amount)
        );
    }

    public Optional<BigDecimal> find(YearMonth month) {
        Objects.requireNonNull(month, "month is required");

        return Optional.ofNullable(budgets.get(month));
    }
}
