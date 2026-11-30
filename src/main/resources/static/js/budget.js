const form = document.getElementById("budget-form");
const monthInput = document.getElementById("budget-month");
const amountInput = document.getElementById("budget-amount");
const message = document.getElementById("budget-message");

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    document.getElementById("daily-limit").textContent = "";

    const month = monthInput.value;
    const amount = amountInput.valueAsNumber;

    message.textContent = "Сохраняем бюджет…";

    try {
        const response = await fetch(`/api/budgets/${month}`, {
            method: "PUT",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({amount: amount})
        });

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        message.textContent = response.status === 201
            ? "Бюджет на выбранный месяц создан."
            : "Бюджет на выбранный месяц сохранён.";

        await showDailyLimit(month);
    } catch (error) {
        message.textContent = "Не удалось сохранить бюджет.";
        console.error(error);
    }
});

async function showDailyLimit(month) {
    const limitElement = document.getElementById("daily-limit");
    const date = `${month}-01`;

    try {
        const response = await fetch(`/api/budget/daily-summary?date=${date}`);

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const summary = await response.json();
        const amount = summary.availableAtStartOfDay.toLocaleString("ru-RU");

        limitElement.textContent = `Доступно на первый день месяца: ${amount} ₽.`;
    } catch (error) {
        limitElement.textContent = "Не удалось загрузить дневной лимит.";
        console.error(error);
    }
}