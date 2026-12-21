package com.expensetracker;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserGameProfileTest {

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-16T09:00:00Z"),
            ZoneId.of("Europe/Moscow")
    );

    private final GamePeriodService gamePeriodService = new GamePeriodService(clock);

    private final UserGameProfile profile = new UserGameProfile(gamePeriodService);

    @Test
    void registrationMonthIsCurrentMonthAtProfileCreation() {
        YearMonth registrationMonth = profile.registrationMonth();
        assertEquals(YearMonth.of(2026, 12), registrationMonth);
    }

    @Test
    void firstGameMonthIsMonthAfterRegistration() {
        YearMonth firstGameMonth = profile.firstGameMonth();
        assertEquals(YearMonth.of(2027, 1), firstGameMonth);
    }

    @Test
    void firstGameMonthIsFebruaryWhenRegisteredInJanuary() {

        Clock januaryClock = Clock.fixed(
                Instant.parse("2027-01-15T10:00:00Z"),
                ZoneId.of("Europe/Moscow")
        );

        GamePeriodService januaryService = new GamePeriodService(januaryClock);

        UserGameProfile januaryProfile = new UserGameProfile(januaryService);

        YearMonth registrationMonth = januaryProfile.registrationMonth();

        YearMonth firstGameMonth = januaryProfile.firstGameMonth();

        assertEquals(YearMonth.of(2027, 1), registrationMonth);
        assertEquals(YearMonth.of(2027, 2), firstGameMonth);
    }

    @Test
    void registrationMonthRemainsUnchangedWhenCurrentMonthChanges() {

        // Arrange — создаём тестовые часы
        Clock mutableClock = mock(Clock.class);

        when(mutableClock.getZone()).thenReturn(ZoneId.of("Europe/Moscow"));

        when(mutableClock.instant()).thenReturn(Instant.parse("2026-12-16T09:00:00Z"));

        GamePeriodService periodService = new GamePeriodService(mutableClock);

        UserGameProfile userProfile = new UserGameProfile(periodService);

        assertEquals(YearMonth.of(2026, 12), userProfile.registrationMonth());

        // Act — имитируем наступление января
        when(mutableClock.instant()).thenReturn(Instant.parse("2027-01-15T09:00:00Z"));

        // Assert — проверяем, что время изменилось
        assertEquals(YearMonth.of(2027, 1), periodService.currentMonth());

        // Месяц регистрации должен остаться прежним
        assertEquals(YearMonth.of(2026, 12), userProfile.registrationMonth());

        // Первый игровой месяц тоже остаётся прежним
        assertEquals(YearMonth.of(2027, 1), userProfile.firstGameMonth());
    }
}
