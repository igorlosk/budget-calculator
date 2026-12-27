package com.expensetracker;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ExpenseServiceTest {

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-16T09:00:00Z"),
            ZoneId.of("Europe/Moscow")
    );

    private final GamePeriodService gamePeriodService = new GamePeriodService(clock);

    private final ExpenseStore expenseStore = mock(ExpenseStore.class);

    private final ExpenseService expenseService = new ExpenseService(expenseStore, gamePeriodService);

    @Test
    void rejectsExpenseForPastMonthWithoutAccessingStore() {

        Expense expense = new Expense(
                LocalDate.of(2026, 11, 30),
                new BigDecimal("500"),
                "Транспорт",
                true
        );

        assertEquals(ExpenseSaveResult.PAST_MONTH, expenseService.addExpense(expense));
        verifyNoInteractions(expenseStore);
    }

    @Test
    void createsExpenseForEarlierDayOfCurrentMonth() {

        Expense expense = new Expense(
                LocalDate.of(2026, 12, 1),
                new BigDecimal("500"),
                "Транспорт",
                true
        );

        ExpenseSaveResult result = expenseService.addExpense(expense);

        assertEquals(ExpenseSaveResult.CREATED, result);
        verify(expenseStore).add(expense);
    }

    @Test
    void createsExpenseForFutureMonth() {

        Expense expense = new Expense(
                LocalDate.of(2027, 1, 1),
                new BigDecimal("500"),
                "Транспорт",
                true
        );

        ExpenseSaveResult result = expenseService.addExpense(expense);

        assertEquals(ExpenseSaveResult.CREATED, result);
        verify(expenseStore).add(expense);
    }

    @Test
    void rejectsExpenseForSameMonthOfPreviousYear() {
        Expense expense = new Expense(
                LocalDate.of(2025, 12, 16),
                new BigDecimal("500"),
                "Транспорт",
                true
        );

        assertEquals(ExpenseSaveResult.PAST_MONTH, expenseService.addExpense(expense));
        verifyNoInteractions(expenseStore);
    }
}
