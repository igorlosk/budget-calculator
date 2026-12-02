const form = document.getElementById("expense-form");
const categoryInput = document.getElementById("expense-category");
const message = document.getElementById("expense-message");
const links = document.getElementById("report-links");
const button = form.querySelector('button[type="submit"]');

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (button.disabled) return;

    const expense = {
        date: document.getElementById("expense-date").value,
        amount: document.getElementById("expense-amount").valueAsNumber,
        category: categoryInput.value.trim(),
        mandatory: document.getElementById("expense-mandatory").checked
    };

    links.hidden = true;
    if (!expense.category) {
        message.textContent = "Введите название категории.";
        categoryInput.focus();
        return;
    }

    button.disabled = true;
    message.textContent = "Сохраняем расход…";
    try {
        const response = await fetch("/api/expenses", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(expense)
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}`);

        message.textContent = `Расход добавлен: ${expense.category}, ${expense.amount.toLocaleString("ru-RU")} ₽.`;
        const month = expense.date.slice(0, -3);
        document.getElementById("day-link").href =
            "/daily-summary.html?" + new URLSearchParams({ date: expense.date });
        document.getElementById("month-link").href =
            "/monthly-report.html?" + new URLSearchParams({ month });
        links.hidden = false;
        form.reset();
    } catch (error) {
        message.textContent = "Не удалось добавить расход.";
        console.error(error);
    } finally {
        button.disabled = false;
    }
});
