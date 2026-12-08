const form = document.getElementById("report-form");
const monthInput = document.getElementById("report-month-input");
const section = document.getElementById("category-report");
const message = document.getElementById("category-message");
const purchases = document.getElementById("monthly-purchases");
const purchaseList = document.getElementById("purchase-list");
const purchaseMessage = document.getElementById("purchase-message");
const rubles = new Intl.NumberFormat("ru-RU", {style: "currency", currency: "RUB"});
const categoryFilter = document.getElementById("purchase-category");
const mandatoryFilter = document.getElementById("purchase-mandatory");
let latestRequest = 0;
let displayedMonth = "";

async function showMonthlyReport(
    month,
    preserveFilters = false,
    notification = ""
) {
    const requestId = ++latestRequest;

    const selectedCategory = preserveFilters
        ? categoryFilter.value
        : "";

    const selectedMandatory = preserveFilters
        ? mandatoryFilter.value
        : "";

    section.hidden = true;
    purchases.hidden = true;

    message.textContent = "Загружаем отчёт…";

    const params = new URLSearchParams({ month });

    try {
        const response = await fetch(
            "/api/budget/monthly-report?" + params
        );

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const report = await response.json();

        if (requestId !== latestRequest) return;

        const date = new Date(month + "-01T12:00:00");

        document.getElementById("report-month").textContent =
            date.toLocaleDateString("ru-RU", {
                month: "long",
                year: "numeric"
            });

        document.getElementById("month-total").textContent =
            rubles.format(report.totalSpent);

        document.getElementById("month-mandatory").textContent =
            rubles.format(report.mandatorySpent);

        document.getElementById("month-unmarked").textContent =
            rubles.format(report.unmarkedSpent);

        const categories = Object.entries(report.byCategory);

        document.getElementById("empty-category-message").hidden =
            categories.length > 0;

        const list = document.getElementById("category-list");

        list.replaceChildren();

        categoryFilter.replaceChildren(
            new Option("Все категории", "")
        );

        for (const [category, amount] of categories) {
            const item = document.createElement("li");

            item.textContent =
                `${category} — ${rubles.format(amount)}`;

            list.append(item);

            categoryFilter.add(
                new Option(category, category)
            );
        }

        const categoryExists = categories.some(
            ([category]) => category === selectedCategory
        );

        categoryFilter.value = categoryExists
            ? selectedCategory
            : "";

        mandatoryFilter.value = selectedMandatory;

        message.textContent = notification;

        section.hidden = false;
        displayedMonth = month;

        if (categories.length > 0) {
            await showPurchases(
                month,
                categoryFilter.value,
                requestId
            );
        } else {
            purchaseList.replaceChildren();
            purchaseMessage.textContent = "";
        }

    } catch (error) {
        if (requestId !== latestRequest) return;

        message.textContent =
            `${notification} Не удалось загрузить месячный отчёт.`.trim();

        console.error(error);
    }
}

async function showPurchases(month, category, requestId) {
    const params = new URLSearchParams({month});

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
            const [year, monthNumber, day] = expense.date.split("-");

            const dateLabel = `${day}.${monthNumber}.${year}`;

            const label = expense.mandatory
                ? "обязательный расход"
                : "без отметки";

            const item = document.createElement("li");

            item.textContent =
                `${dateLabel} · ${expense.category} · ${rubles.format(expense.amount)} · ${label}`;
            item.className =
                "list-group-item d-flex justify-content-between " +
                "align-items-center gap-3";

            const deleteButton = document.createElement("button");

            deleteButton.type = "button";
            deleteButton.className = "btn btn-outline-danger btn-sm flex-shrink-0";
            deleteButton.textContent = "Удалить";

            deleteButton.addEventListener("click", async () => {
                const confirmed = window.confirm(
                    `Удалить расход «${expense.category}» ` +
                    `на сумму ${rubles.format(expense.amount)} ` +
                    `за ${dateLabel}?`
                );

                if (!confirmed) {
                    return;
                }

                await deleteExpense(expense.id, deleteButton);
            });

            item.append(deleteButton);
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
    history.replaceState(null, "", "?" + new URLSearchParams({month}));
    showMonthlyReport(month);
});

monthInput.value = new URLSearchParams(location.search).get("month") || "";
if (monthInput.value && form.checkValidity()) showMonthlyReport(monthInput.value);

async function deleteExpense(id, button) {
    const month = displayedMonth;

    button.disabled = true;
    button.textContent = "Удаляем…";

    form.inert = true;
    purchases.inert = true;

    try {
        const response = await fetch(`/api/expenses/${id}`, {
            method: "DELETE"
        });

        if (response.status === 404) {
            await showMonthlyReport(
                month,
                true,
                "Расход уже удалён или не найден."
            );
            return;
        }

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        await showMonthlyReport(
            month,
            true,
            "Расход успешно удалён."
        );

    } catch (error) {
        message.textContent =
            "Не удалось подтвердить удаление. Обновите отчёт.";

        console.error(error);
    } finally {
        button.disabled = false;
        button.textContent = "Удалить";

        form.inert = false;
        purchases.inert = false;
    }
}