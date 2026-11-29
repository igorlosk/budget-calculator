const form = document.getElementById("budget-form");
const monthInput = document.getElementById("budget-month");
const amountInput = document.getElementById("budget-amount");
const message = document.getElementById("budget-message");

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const month = monthInput.value;
    const amount = amountInput.valueAsNumber;

    message.textContent = "Сохраняем бюджет…";

    try {
        const response = await fetch(`/api/budgets/${month}`, {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ amount: amount })
        });

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        message.textContent = response.status === 201
            ? "Бюджет на выбранный месяц создан."
            : "Бюджет на выбранный месяц сохранён.";
    } catch (error) {
        message.textContent = "Не удалось сохранить бюджет.";
        console.error(error);
    }
});