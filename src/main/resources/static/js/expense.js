const form = document.getElementById("expense-form");
const dateInput = document.getElementById("expense-date");
const amountInput = document.getElementById("expense-amount");
const categoryInput = document.getElementById("expense-category");
const mandatoryInput = document.getElementById("expense-mandatory");
const message = document.getElementById("expense-message");
const submitButton = form.querySelector('button[type="submit"]');

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const expense = {
        date: dateInput.value,
        amount: amountInput.valueAsNumber,
        category: categoryInput.value.trim(),
        mandatory: mandatoryInput.checked
    };

    if (expense.category === "") {
        message.textContent = "Введите название категории.";
        categoryInput.focus();
        return;
    }

    submitButton.disabled = true;
    message.textContent = "Сохраняем расход…";

    try {
        const response = await fetch("/api/expenses", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(expense)
        });

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        message.textContent =
            `Расход добавлен: ${expense.category}, ${expense.amount.toLocaleString("ru-RU")} ₽.`;
        form.reset();

        const month = expense.date.slice(0, 7);
        dailySummaryDate.value = expense.date;
        reportMonthInput.value = month;

        await showDailySummary(expense.date);
        await showMonthlyCategories(month);
    } catch (error) {
        message.textContent = "Не удалось добавить расход.";
        console.error(error);
    } finally {
        submitButton.disabled = false;
    }
});

async function showDailySummary(date) {
    const summarySection = document.getElementById("daily-summary");
    summarySection.hidden = true;

    try {
        const response = await fetch(`/api/budget/daily-summary?date=${date}`);

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const summary = await response.json();
        const rubles = new Intl.NumberFormat("ru-RU", {
            style: "currency",
            currency: "RUB"
        });

        const [year, month, day] = date.split("-");
        document.getElementById("summary-date").textContent =
            `${day}.${month}.${year}`;

        document.getElementById("available-at-start").textContent =
            rubles.format(summary.availableAtStartOfDay);

        document.getElementById("spent-today").textContent =
            rubles.format(summary.spentToday);

        const balance = summary.balanceThroughDate;
        const isOverspent = balance < 0;

        const balanceLabel = document.getElementById("day-balance-label");
        const balanceAmount = document.getElementById("available-at-end");

        balanceLabel.textContent = isOverspent
            ? "Перерасход на конец дня:"
            : "Доступно на конец дня:";

        balanceAmount.textContent = rubles.format(Math.abs(balance));
        balanceAmount.classList.toggle("text-danger", isOverspent);

        document.getElementById("remaining-budget").textContent =
            rubles.format(summary.remainingMonthlyBudget);

        summarySection.hidden = false;
    } catch (error) {
        message.textContent += " Не удалось загрузить дневную сводку.";
        console.error(error);
    }
}

async function showMonthlyCategories(month) {
    const section = document.getElementById("category-report");
    const list = document.getElementById("category-list");
    const reportMessage = document.getElementById("category-message");

    section.hidden = true;
    list.replaceChildren();
    reportMessage.textContent = "";

    try {
        const response = await fetch(`/api/budget/monthly-report?month=${month}`);

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const report = await response.json();
        const rubles = new Intl.NumberFormat("ru-RU", {
            style: "currency",
            currency: "RUB"
        });

        document.getElementById("month-total").textContent =
            rubles.format(report.totalSpent);

        document.getElementById("month-mandatory").textContent =
            rubles.format(report.mandatorySpent);

        document.getElementById("month-unmarked").textContent =
            rubles.format(report.unmarkedSpent);

        const categories = Object.entries(report.byCategory);
        const emptyMessage = document.getElementById("empty-category-message");

        emptyMessage.hidden = categories.length > 0;

        for (const [category, amount] of categories) {
            const item = document.createElement("li");
            item.textContent = `${category} — ${rubles.format(amount)}`;
            list.append(item);
        }

        const monthDate = new Date(`${month}-01T12:00:00`);
        const monthLabel = monthDate.toLocaleDateString("ru-RU", {
            month: "long",
            year: "numeric"
        });

        document.getElementById("report-month").textContent = monthLabel;
        section.hidden = false;
    } catch (error) {
        reportMessage.textContent = "Не удалось загрузить расходы по категориям.";
        console.error(error);
    }
}

const reportForm = document.getElementById("report-form");
const reportMonthInput = document.getElementById("report-month-input");

reportForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    await showMonthlyCategories(reportMonthInput.value);
});

const dailySummaryForm = document.getElementById("daily-summary-form");
const dailySummaryDate = document.getElementById("daily-summary-date");

dailySummaryForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    await showDailySummary(dailySummaryDate.value);
});