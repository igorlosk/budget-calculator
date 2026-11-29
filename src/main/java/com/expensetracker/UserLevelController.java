package com.expensetracker;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import java.util.Arrays;
import java.util.List;

@RestController
public class UserLevelController {

    @GetMapping("/api/levels")
    public List<UserLevelResponse> levels(){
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
}
