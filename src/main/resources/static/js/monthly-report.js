const form = document.getElementById("report-form");
const monthInput = document.getElementById("report-month-input");
const section = document.getElementById("category-report");
const message = document.getElementById("category-message");
const purchases = document.getElementById("monthly-purchases");
const purchaseList = document.getElementById("purchase-list");
const purchaseMessage = document.getElementById("purchase-message");
const rubles = new Intl.NumberFormat("ru-RU", { style: "currency", currency: "RUB" });
const categoryFilter = document.getElementById("purchase-category");
const mandatoryFilter = document.getElementById("purchase-mandatory");
let latestRequest = 0;
let displayedMonth = "";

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
        categoryFilter.replaceChildren(new Option("Все категории", ""));
        mandatoryFilter.value = "";

        for (const [category, amount] of categories) {
            const item = document.createElement("li");
            item.textContent = `${category} — ${rubles.format(amount)}`;
            list.append(item);
            categoryFilter.add(new Option(category, category));
        }

        message.textContent = "";
        section.hidden = false;
        displayedMonth = month;

        if (categories.length > 0) {
            await showPurchases(month, "", requestId);
        }
    } catch (error) {
        if (requestId !== latestRequest) return;
        message.textContent = "Не удалось загрузить месячный отчёт.";
        console.error(error);
    }
}

async function showPurchases(month, category, requestId) {
    const params = new URLSearchParams({ month });

    if (category !== "") {
        params.set("category", category);
    }

    if (mandatoryFilter.value !== "") {
        params.set("mandatory", mandatoryFilter.value);
    }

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

        if (expenses.length === 0) {
            purchaseMessage.textContent = "Покупок по этому выбору нет.";
        } else {
            const totalKopecks = expenses.reduce((sum, expense) => {
                return sum + Math.round(expense.amount * 100);
            }, 0);

            const formattedTotal = rubles.format(totalKopecks / 100);
            purchaseMessage.textContent =
                `Покупок: ${expenses.length} · На сумму: ${formattedTotal}`;
        }
    } catch (error) {
        if (requestId !== latestRequest) return;
        purchaseMessage.textContent = "Не удалось загрузить список покупок.";
        console.error(error);
    }
}

function refreshPurchases() {
    showPurchases(displayedMonth, categoryFilter.value, ++latestRequest);
}

categoryFilter.addEventListener("change", refreshPurchases);
mandatoryFilter.addEventListener("change", refreshPurchases);

form.addEventListener("submit", (event) => {
    event.preventDefault();
    const month = monthInput.value;
    history.replaceState(null, "", "?" + new URLSearchParams({ month }));
    showMonthlyReport(month);
});

monthInput.value = new URLSearchParams(location.search).get("month") || "";
if (monthInput.value && form.checkValidity()) showMonthlyReport(monthInput.value);
