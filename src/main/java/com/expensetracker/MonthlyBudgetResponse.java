package com.expensetracker;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyBudgetResponse(
        YearMonth month,
        BigDecimal amount
) {
}
