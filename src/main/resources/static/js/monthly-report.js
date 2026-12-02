const form = document.getElementById("report-form");
const monthInput = document.getElementById("report-month-input");
const section = document.getElementById("category-report");
const message = document.getElementById("category-message");
const purchases = document.getElementById("monthly-purchases");
const purchaseList = document.getElementById("purchase-list");
const purchaseMessage = document.getElementById("purchase-message");
const rubles = new Intl.NumberFormat("ru-RU", { style: "currency", currency: "RUB" });
let latestRequest = 0;

async function showMonthlyReport(month) {
    const requestId = ++latestRequest;
    section.hidden = true;
    purchases.hidden = true;
    message.textContent = "Загружаем отчёт…";
    const params = new URLSearchParams({ month });
    try {
        const response = await fetch("/api/budget/monthly-report?" + params);
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const report = await response.json();
        if (requestId !== latestRequest) return;

        const date = new Date(month + "-01T12:00:00");
        document.getElementById("report-month").textContent =
            date.toLocaleDateString("ru-RU", { month: "long", year: "numeric" });
        document.getElementById("month-total").textContent = rubles.format(report.totalSpent);
        document.getElementById("month-mandatory").textContent = rubles.format(report.mandatorySpent);
        document.getElementById("month-unmarked").textContent = rubles.format(report.unmarkedSpent);
        const categories = Object.entries(report.byCategory);
        document.getElementById("empty-category-message").hidden = categories.length > 0;
        const list = document.getElementById("category-list");
        list.replaceChildren();
        for (const [category, amount] of categories) {
            const item = document.createElement("li");
            item.textContent = `${category} — ${rubles.format(amount)}`;
            list.append(item);
        }
        message.textContent = "";
        section.hidden = false;
        await showPurchases(params, requestId);
    } catch (error) {
        if (requestId !== latestRequest) return;
        message.textContent = "Не удалось загрузить месячный отчёт.";
        console.error(error);
    }
}

async function showPurchases(params, requestId) {
    purchases.hidden = false;
    purchaseList.replaceChildren();
    purchaseMessage.textContent = "Загружаем покупки…";
    try {
        const response = await fetch("/api/expenses?" + params);
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const expenses = await response.json();
        if (requestId !== latestRequest) return;

        for (const expense of expenses) {
            const [year, month, day] = expense.date.split("-");
            const label = expense.mandatory ? "обязательный расход" : "без отметки";
            const item = document.createElement("li");
            item.className = "list-group-item";
            item.textContent =
                `${day}.${month}.${year} · ${expense.category} · ${rubles.format(expense.amount)} · ${label}`;
            purchaseList.append(item);
        }
        purchaseMessage.textContent = "";
        purchases.hidden = expenses.length === 0;
    } catch (error) {
        if (requestId !== latestRequest) return;
        purchaseMessage.textContent = "Не удалось загрузить список покупок.";
        console.error(error);
    }
}

form.addEventListener("submit", (event) => {
    event.preventDefault();
    const month = monthInput.value;
    history.replaceState(null, "", "?" + new URLSearchParams({ month }));
    showMonthlyReport(month);
});

monthInput.value = new URLSearchParams(location.search).get("month") || "";
if (monthInput.value && form.checkValidity()) showMonthlyReport(monthInput.value);
