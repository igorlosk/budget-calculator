"use strict";

const form = document.getElementById("budget-form");
const monthInput = document.getElementById("budget-month");
const amountInput = document.getElementById("budget-amount");
const saveButton = form.querySelector('button[type="submit"]');
const message = document.getElementById("budget-message");
const limit = document.getElementById("daily-limit");

const retry = document.createElement("button");
retry.type = "button";
retry.className = "btn btn-outline-primary";
retry.textContent = "Проверить бюджет ещё раз";
limit.after(retry);

const rubles = new Intl.NumberFormat("ru-RU", { style: "currency", currency: "RUB" });
const monthFormat = new Intl.DateTimeFormat("ru-RU", {
    month: "long", year: "numeric", timeZone: "UTC"
});

let latestRequest = 0;
let editableMonth = "";

function setEditable(month) {
    editableMonth = month;
    amountInput.disabled = !month;
    saveButton.disabled = !month;
}

function isCurrent(month, requestId) {
    return requestId === latestRequest && month === monthInput.value;
}

// Лимит берём из сводки, чтобы округление совпадало с расчётом на сервере.
async function showDailyLimit(month, requestId) {
    const date = month + "-01";
    try {
        const response = await fetch("/api/budget/daily-summary?date=" + date, {
            cache: "no-store"
        });
        if (!response.ok) throw new Error("HTTP " + response.status);
        const summary = await response.json();
        if (!isCurrent(month, requestId)) return;
        if (summary.date !== date || !Number.isFinite(summary.availableAtStartOfDay)) {
            throw new Error("Некорректная дневная сводка");
        }

        const lastDay = new Date(date + "T00:00:00Z");
        lastDay.setUTCMonth(lastDay.getUTCMonth() + 1, 0);
        const amount = rubles.format(summary.availableAtStartOfDay);
        limit.textContent = `Дней в месяце — ${lastDay.getUTCDate()}. Доступно на первый день — ${amount}.`;
    } catch (error) {
        if (!isCurrent(month, requestId)) return;
        limit.textContent = "Не удалось загрузить лимит на первый день.";
        retry.hidden = false;
        console.error(error);
    }
}

async function loadBudget(afterConflict = false) {
    const month = monthInput.value;
    const requestId = ++latestRequest;
    setEditable("");
    amountInput.value = "";
    limit.textContent = "";
    retry.hidden = true;

    if (!month || !monthInput.validity.valid) {
        message.textContent = "Выберите месяц.";
        return;
    }

    message.textContent = "Проверяем бюджет…";
    try {
        const response = await fetch("/api/budgets/" + month, { cache: "no-store" });
        if (!isCurrent(month, requestId)) return;

        // Только отсутствие бюджета открывает ввод. Сохранённые 0 ₽ тоже блокируются.
        if (response.status === 404 && !afterConflict) {
            setEditable(month);
            message.textContent = "Бюджет ещё не установлен. Введите сумму.";
            return;
        }
        if (!response.ok) throw new Error("HTTP " + response.status);

        const budget = await response.json();
        if (!isCurrent(month, requestId)) return;
        if (budget.month !== month || !Number.isFinite(budget.amount) || budget.amount < 0) {
            throw new Error("Некорректный ответ о бюджете");
        }

        amountInput.value = budget.amount;
        message.textContent = afterConflict
            ? "На этот месяц уже установлена другая сумма. Показан сохранённый бюджет."
            : "Бюджет установлен. Изменить сумму нельзя.";
        await showDailyLimit(month, requestId);
    } catch (error) {
        if (!isCurrent(month, requestId)) return;
        message.textContent = afterConflict
            ? "Бюджет уже установлен, но загрузить сумму не удалось."
            : "Не удалось проверить бюджет. Повторите проверку.";
        retry.hidden = false;
        console.error(error);
    }
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const month = monthInput.value;
    if (!editableMonth || editableMonth !== month || !form.reportValidity()) return;

    const amount = amountInput.valueAsNumber;
    const label = monthFormat.format(new Date(month + "-01T00:00:00Z"));
    const confirmed = window.confirm(
        `Бюджет на ${label}\n\n` +
        `Вы точно планируете потратить за месяц не больше ${rubles.format(amount)}?\n\n` +
        "После подтверждения изменить сумму будет нельзя."
    );
    if (!confirmed) return;

    const requestId = ++latestRequest;
    setEditable("");
    monthInput.disabled = true;
    message.textContent = "Сохраняем бюджет…";
    try {
        const response = await fetch("/api/budgets/" + month, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ amount })
        });
        if (!isCurrent(month, requestId)) return;
        if (response.status === 409) {
            return loadBudget(true);
        }
        if (response.status === 400) {
            setEditable(month);
            message.textContent = "Проверьте сумму бюджета и повторите попытку.";
            return;
        }
        if (response.status !== 201 && response.status !== 204) {
            throw new Error("HTTP " + response.status);
        }
        message.textContent = "Бюджет сохранён. Изменить сумму нельзя.";
        return showDailyLimit(month, requestId);
    } catch (error) {
        if (!isCurrent(month, requestId)) return;
        // При потере ответа сервер мог уже принять PUT. Сначала проверяем через GET.
        message.textContent = "Сохранение не подтверждено. Проверьте бюджет ещё раз.";
        retry.hidden = false;
        console.error(error);
    } finally {
        monthInput.disabled = false;
    }
});

monthInput.addEventListener("change", () => {
    const url = new URL(location.href);
    if (monthInput.value) url.searchParams.set("month", monthInput.value);
    else url.searchParams.delete("month");
    history.replaceState(null, "", url);
    return loadBudget();
});
retry.addEventListener("click", () => loadBudget());
window.addEventListener("pageshow", (event) => {
    if (event.persisted) {
        monthInput.disabled = false;
        loadBudget();
    }
});

const initialMonth = new URLSearchParams(location.search).get("month");
if (initialMonth) monthInput.value = initialMonth;
loadBudget();
