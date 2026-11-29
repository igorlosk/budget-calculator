async function loadCurrentLevel() {
    const levelElement = document.getElementById("current-level");

    try {
        const response = await fetch("/api/levels/current");

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const level = await response.json();
        levelElement.textContent = level.displayName;
        levelElement.dataset.code = level.code;
        markCurrentLevel();
    } catch (error) {
        levelElement.textContent = "Не удалось загрузить текущий уровень.";
        console.error(error);
    }
}

function formatMonth(monthValue) {
    const [year, month] = monthValue.split("-").map(Number);
    const date = new Date(year, month - 1, 1);

    return date.toLocaleDateString("ru-RU", {
        month: "long",
        year: "numeric"
    });
}

async function loadHistory() {
    const historyList = document.getElementById("level-history");
    const historyMessage = document.getElementById("history-message");

    try {
        const response = await fetch("/api/levels/history");

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const history = await response.json();

        historyList.replaceChildren();

        if (history.length === 0) {
            historyMessage.textContent = "Пока нет закрытых месяцев";
            return;
        }

        historyMessage.textContent = "";

        for (const entry of history) {
            const item = document.createElement("li");
            item.textContent = `${formatMonth(entry.month)} — ${entry.level.displayName}`;
            historyList.appendChild(item);
        }
    } catch (error) {
        historyMessage.textContent = "Не удалось загрузить историю.";
        console.error(error);
    }
}

const closeForm = document.getElementById("close-month-form");
closeForm.addEventListener("submit", closeSelectedMonth);

async function closeSelectedMonth(event) {
    event.preventDefault();

    const month = document.getElementById("month-to-close").value;
    const message = document.getElementById("close-message");
    const button = closeForm.querySelector("button");

    button.disabled = true;
    message.textContent = "Закрываем месяц…";

    try {
        const response = await fetch(`/api/levels/history/${month}`, {
            method: "PUT"
        });

        if (response.status === 400) {
            message.textContent = "Можно закрыть только завершённый месяц.";
            return;
        }

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const entry = await response.json();
        message.textContent =
            `Месяц закрыт (${formatMonth(entry.month)}). Уровень — ${entry.level.displayName}.`;

        await loadCurrentLevel();
        await loadHistory();
    } catch (error) {
        message.textContent = "Не удалось закрыть месяц. Попробуй ещё раз.";
        console.error(error);
    } finally {
        button.disabled = false;
    }
}

const today = new Date();
const previousMonth = new Date(today.getFullYear(), today.getMonth() - 1, 1);

const year = previousMonth.getFullYear();
const month = String(previousMonth.getMonth() + 1).padStart(2, "0");

const monthInput = document.getElementById("month-to-close");
const lastCompletedMonth = `${year}-${month}`;

monthInput.value = lastCompletedMonth;
monthInput.max = lastCompletedMonth;

async function loadAllLevels() {
    const list = document.getElementById("all-levels");
    const errorMessage = document.getElementById("all-levels-error");

    try {
        const response = await fetch("/api/levels");

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const levels = await response.json();
        list.replaceChildren();
        errorMessage.textContent = "";

        for (const level of levels) {
            const item = document.createElement("li");
            item.textContent = level.displayName;
            item.dataset.code = level.code;
            list.appendChild(item);
        }

        markCurrentLevel();

        markCurrentLevel();
    } catch (error) {
        errorMessage.textContent = "Не удалось загрузить список уровней.";
        console.error(error);
    }
}

function markCurrentLevel() {
    const currentCode = document.getElementById("current-level").dataset.code;
    const items = document.querySelectorAll("#all-levels li");

    for (const item of items) {
        if (item.dataset.code === currentCode) {
            item.setAttribute("aria-current", "true");
        } else {
            item.removeAttribute("aria-current");
        }
    }
}

loadCurrentLevel();
loadHistory();
loadAllLevels();