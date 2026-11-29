package com.expensetracker;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@RestController
public class UserLevelController {

    @GetMapping("/api/levels")
    public List<UserLevelResponse> levels() {
        return Arrays.stream(UserLevel.values())
                .map(UserLevelResponse::from)
                .toList();
    }

    @GetMapping("/api/levels/history")
    public List<MonthlyLevelEntryResponse> history(
            @SessionAttribute(name = "userLevelProgress", required = false)
            UserLevelProgress progress) {

        if (progress == null) {
            return List.of();
        }

        return progress.history().stream()
                .map(MonthlyLevelEntryResponse::from)
                .toList();
    }

    @GetMapping("/api/levels/current")
    public UserLevelResponse currentLevel(
            @SessionAttribute(name = "userLevelProgress", required = false)
            UserLevelProgress progress) {
        UserLevel level = progress == null ? UserLevel.NOVICE : progress.currentLevel();
        return UserLevelResponse.from(level);
    }

    @GetMapping("/api/levels/history/{month}")
    public MonthlyLevelEntryResponse historyForMonth(
            @PathVariable("month") @DateTimeFormat(pattern = "uuuu-MM") YearMonth month,
            @SessionAttribute(name = "userLevelProgress", required = false)
            UserLevelProgress progress
    ) {
        if (progress == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Нет записи за " + month);
        }

        UserLevel level = progress.levelForClosedMonth(month)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Нет записи за " + month));

        return MonthlyLevelEntryResponse.from(new MonthlyLevelEntry(month, level));
    }
}
