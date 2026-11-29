package com.expensetracker;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class UserLevelCalculator {

    public UserLevel nextLevel(UserLevel currentLevel, BigDecimal budget, BigDecimal totalSpent) {
        if (totalSpent.signum() == 0){
            return currentLevel;
        }
        if (budget.compareTo(totalSpent) >= 0) {
            return currentLevel.promote();
        }
        return currentLevel.demote();
    }
}
