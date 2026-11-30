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
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(expense)
        });

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        message.textContent =
            `Расход добавлен: ${expense.category}, ${expense.amount.toLocaleString("ru-RU")} ₽.`;
        form.reset();
        await showDailySummary(expense.date);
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

        document.getElementById("spent-today").textContent =
            rubles.format(summary.spentToday);

        document.getElementById("remaining-budget").textContent =
            rubles.format(summary.remainingMonthlyBudget);

        summarySection.hidden = false;
    } catch (error) {
        message.textContent += " Не удалось загрузить дневную сводку.";
        console.error(error);
    }
}