package com.expensetracker;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.YearMonth;
import java.util.Objects;

@Service
public class GamePeriodService {

    private final Clock clock;

    public GamePeriodService(Clock clock) {
        this.clock = clock;
    }

    public YearMonth currentMonth() {
        return YearMonth.now(clock);
    }

    public YearMonth firstGameMonth(YearMonth registrationMonth) {
        Objects.requireNonNull(registrationMonth, "registrationMonth is required");
        return registrationMonth.plusMonths(1);
    }
}
