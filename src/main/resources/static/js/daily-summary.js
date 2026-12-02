const form = document.getElementById("daily-summary-form");
const dateInput = document.getElementById("daily-summary-date");
const section = document.getElementById("daily-summary");
const message = document.getElementById("daily-message");
const rubles = new Intl.NumberFormat("ru-RU", { style: "currency", currency: "RUB" });
let latestRequest = 0;

async function showDailySummary(date) {
    const requestId = ++latestRequest;
    section.hidden = true;
    message.textContent = "Загружаем сводку…";
    try {
        const params = new URLSearchParams({ date });
        const response = await fetch("/api/budget/daily-summary?" + params);
        if (requestId !== latestRequest) return;
        if (response.status === 404) {
            message.textContent = "Бюджет на этот месяц ещё не задан.";
            return;
        }
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const summary = await response.json();
        if (requestId !== latestRequest) return;

        const [year, month, day] = summary.date.split("-");
        document.getElementById("summary-date").textContent = `${day}.${month}.${year}`;
        document.getElementById("available-at-start").textContent = rubles.format(summary.availableAtStartOfDay);
        document.getElementById("spent-today").textContent = rubles.format(summary.spentToday);
        document.getElementById("remaining-budget").textContent = rubles.format(summary.remainingMonthlyBudget);
        const overspent = summary.balanceThroughDate < 0;
        document.getElementById("day-balance-label").textContent = overspent
            ? "Перерасход на конец дня:"
            : "Доступно на конец дня:";
        const balance = document.getElementById("available-at-end");
        balance.textContent = rubles.format(Math.abs(summary.balanceThroughDate));
        balance.classList.toggle("text-danger", overspent);
        message.textContent = "";
        section.hidden = false;
    } catch (error) {
        if (requestId !== latestRequest) return;
        message.textContent = "Не удалось загрузить дневную сводку.";
        console.error(error);
    }
}

form.addEventListener("submit", (event) => {
    event.preventDefault();
    const date = dateInput.value;
    history.replaceState(null, "", "?" + new URLSearchParams({ date }));
    showDailySummary(date);
});

dateInput.value = new URLSearchParams(location.search).get("date") || "";
if (dateInput.value && form.checkValidity()) showDailySummary(dateInput.value);
