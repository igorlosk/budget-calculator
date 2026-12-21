package com.expensetracker;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.time.YearMonth;

@Component
@SessionScope
public class UserGameProfile {

    private final GamePeriodService gamePeriodService;
    private final YearMonth registrationMonth;

    public UserGameProfile(GamePeriodService gamePeriodService) {
        this.gamePeriodService = gamePeriodService;
        this.registrationMonth = gamePeriodService.currentMonth();
    }

    public YearMonth registrationMonth() {
        return registrationMonth;
    }

    public YearMonth firstGameMonth() {
        return gamePeriodService.firstGameMonth(registrationMonth);
    }
}
