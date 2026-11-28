package com.expensetracker;

public record MonthlyLevelEntryResponse(
        String month,
        UserLevelResponse level) {
    public static MonthlyLevelEntryResponse from(MonthlyLevelEntry entry) {
        return new MonthlyLevelEntryResponse(
                entry.month().toString(),
                UserLevelResponse.from(entry.level()));
    }
}
