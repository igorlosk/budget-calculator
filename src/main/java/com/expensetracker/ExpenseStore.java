package com.expensetracker;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@SessionScope
public class ExpenseStore {

    private final Map<Long, Expense> expenses = new LinkedHashMap<>();

    private long nextId = 1L;

    public ExpenseStore() {
        add(new Expense(
                LocalDate.of(2026, 11, 2),
                new BigDecimal("700"),
                "Еда",
                true
        ));

        add(new Expense(
                LocalDate.of(2026, 11, 3),
                new BigDecimal("1200"),
                "Еда",
                true
        ));

        add(new Expense(
                LocalDate.of(2026, 11, 3),
                new BigDecimal("150"),
                "Еда",
                false
        ));
    }

    public synchronized void add(Expense expense) {
        expenses.put(nextId++, expense);
    }

    public synchronized List<Expense> findAll() {
        return List.copyOf(expenses.values());
    }

    public synchronized Map<Long, Expense> findAllWithIds() {
        return new LinkedHashMap<>(expenses);
    }

    public synchronized boolean deleteById(long id) {
        return expenses.remove(id) != null;
    }

    public synchronized boolean updateById(long id, Expense expense) {
        return expenses.replace(id, expense) != null;
    }

    public synchronized Optional<Expense> findById(long id) {
        return Optional.ofNullable(expenses.get(id));
    }
}
