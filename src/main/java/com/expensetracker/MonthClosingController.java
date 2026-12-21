package com.expensetracker;

import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;

@RestController
public class MonthClosingController {

    private final MonthlyLevelService service;
    private final GamePeriodService gamePeriodService;

    public MonthClosingController(
            MonthlyLevelService service,
            GamePeriodService gamePeriodService) {
        this.service = service;
        this.gamePeriodService = gamePeriodService;
    }

    @PutMapping("/api/levels/history/{month}")
    public MonthlyLevelEntryResponse closeMonth(
            @PathVariable("month") @DateTimeFormat(pattern = "uuuu-MM") YearMonth month,
            HttpSession session) {
        UserLevelProgress progress = (UserLevelProgress) session.getAttribute("userLevelProgress");
        UserLevel level;
        if (progress == null) {
            progress = UserLevelProgress.forNewUser(service);
        }
        try {
            level = progress.closeMonth(month, gamePeriodService.currentMonth());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        session.setAttribute("userLevelProgress", progress);
        return MonthlyLevelEntryResponse.from(new MonthlyLevelEntry(month, level));
    }
}
