package com.expensetracker;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class GamePeriodServiceTest {

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-16T09:00:00Z"),
            ZoneId.of("Europe/Moscow"));

    private final GamePeriodService service = new GamePeriodService(clock);

    @Test
    void returnsCurrentMonthUsingInjectedClock() {

        YearMonth result = service.currentMonth();

        assertEquals(YearMonth.of(2026, 12), result);
    }

    @Test
    void firstGameMonthIsMonthAfterRegistration() {

        YearMonth registrationMonth = YearMonth.of(2026, 11);

        YearMonth firstGameMonth = service.firstGameMonth(registrationMonth);

        assertEquals(YearMonth.of(2026, 12), firstGameMonth);
    }

    @Test
    void firstGameMonthMovesToNextYearWhenRegisteredInDecember() {

        YearMonth registrationMonth = YearMonth.of(2026, 12);

        YearMonth firstGameMonth = service.firstGameMonth(registrationMonth);

        assertEquals(YearMonth.of(2027, 1), firstGameMonth);
    }

    @Test
    void returnsJanuaryWhenNewYearHasAlreadyStartedInMoscow() {

        Clock newYearClock = Clock.fixed(
                Instant.parse("2026-12-31T21:30:00Z"),
                ZoneId.of("Europe/Moscow")
        );

        GamePeriodService newYearService = new GamePeriodService(newYearClock);

        YearMonth result = newYearService.currentMonth();

        assertEquals(YearMonth.of(2027, 1), result);
    }
}
