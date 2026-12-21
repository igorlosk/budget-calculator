package com.expensetracker;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class BudgetPlanServiceTest {

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-16T09:00:00Z"),
            ZoneId.of("Europe/Moscow")
    );

    private final GamePeriodService gamePeriodService = new GamePeriodService(clock);

    private final MonthlyBudgetStore store = mock(MonthlyBudgetStore.class);

    private final BudgetPlanService service = new BudgetPlanService(store, gamePeriodService);

    @Test
    void rejectsBudgetForPastMonthWithoutAccessingStore() {

        YearMonth month = YearMonth.of(2026, 11);
        BigDecimal amount = new BigDecimal("30000");

        BudgetSaveResult result = service.saveBudget(month, amount);

        assertEquals(BudgetSaveResult.PAST_MONTH, result);

        verifyNoInteractions(store);
    }

    @Test
    void createsBudgetForCurrentMonth() {

        // Arrange
        YearMonth month = YearMonth.of(2026, 12);
        BigDecimal amount = new BigDecimal("31000");

        when(store.saveIfAbsent(month, amount)).thenReturn(Optional.empty());

        // Act
        BudgetSaveResult result = service.saveBudget(month, amount);

        // Assert
        assertEquals(BudgetSaveResult.CREATED, result);

        verify(store).saveIfAbsent(month, amount);
    }

    @Test
    void createsBudgetForFutureMonth() {
        YearMonth month = YearMonth.of(2027, 1);
        BigDecimal amount = new BigDecimal("62000");

        when(store.saveIfAbsent(month, amount)).thenReturn(Optional.empty());

        BudgetSaveResult result = service.saveBudget(month, amount);

        assertEquals(BudgetSaveResult.CREATED, result);

        verify(store).saveIfAbsent(month, amount);
    }

    @Test
    void rejectsBudgetForSameMonthOfPreviousYear() {
        YearMonth month = YearMonth.of(2025, 12);
        BigDecimal amount = new BigDecimal("31000");

        BudgetSaveResult result = service.saveBudget(month, amount);

        assertEquals(BudgetSaveResult.PAST_MONTH, result);

        verifyNoInteractions(store);
    }

    @Test
    void returnsUnchangedWhenBudgetAmountIsTheSame() {
        YearMonth month = YearMonth.of(2026, 12);
        BigDecimal amount = new BigDecimal("31000.00");

        when(store.saveIfAbsent(month, amount)).thenReturn(Optional.of(new BigDecimal("31000")));

        BudgetSaveResult result = service.saveBudget(month, amount);

        assertEquals(BudgetSaveResult.UNCHANGED, result);

        verify(store).saveIfAbsent(month, amount);
    }

    @Test
    void returnsConflictWhenBudgetAmountIsDifferent() {
        YearMonth month = YearMonth.of(2026, 12);
        BigDecimal amount = new BigDecimal("400000");

        when(store.saveIfAbsent(month, amount)).thenReturn(Optional.of(new BigDecimal("31000")));

        BudgetSaveResult result = service.saveBudget(month, amount);

        assertEquals(BudgetSaveResult.CONFLICT, result);

        verify(store).saveIfAbsent(month, amount);
    }
}
