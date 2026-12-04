package com.expensetracker;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseResponse(
        Long id,
        LocalDate date,
        BigDecimal amount,
        String category,
        boolean mandatory
) {

    public static ExpenseResponse from(Long id, Expense expense) {
        return new ExpenseResponse(
                id,
                expense.date(),
                expense.amount(),
                expense.category(),
                expense.mandatory()
        );
    }
}
