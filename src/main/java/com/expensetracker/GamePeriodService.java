package com.expensetracker;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.YearMonth;

@Service
public class GamePeriodService {

    private final Clock clock;

    public GamePeriodService(Clock clock) {
        this.clock = clock;
    }

    public YearMonth currentMonth() {
        return null;
    }

    public YearMonth firstGameMonth(YearMonth registrationMonth) {
        return null;
    }
}
