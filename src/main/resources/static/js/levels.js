"use strict";

const closeForm = document.getElementById("close-month-form");
const monthInput = document.getElementById("month-to-close");
const button = closeForm.querySelector('button[type="submit"]');
const message = document.getElementById("close-message");
const currentLevel = document.getElementById("current-level");
const historyList = document.getElementById("level-history");
const historyMessage = document.getElementById("history-message");
const allLevels = document.getElementById("all-levels");
const levelError = document.getElementById("all-levels-error");

let latestLevelRequest = 0;
let latestHistoryRequest = 0;

// Граница месяца совпадает с часовым поясом Clock в TimeConfig.
function lastCompletedMonth(now = new Date()) {
    const parts = new Intl.DateTimeFormat("en-US", {
        timeZone: "Europe/Moscow", year: "numeric", month: "numeric"
    }).formatToParts(now);
    const year = Number(parts.find(part => part.type === "year").value);
    const month = Number(parts.find(part => part.type === "month").value);
    return new Date(Date.UTC(year, month - 2, 1)).toISOString().slice(0, 7);
}

function formatMonth(month) {
    return new Date(month + "-01T00:00:00Z").toLocaleDateString("ru-RU", {
        month: "long", year: "numeric", timeZone: "UTC"
    });
}

async function getJson(url) {
    const response = await fetch(url, { cache: "no-store" });
    if (!response.ok) throw new Error("HTTP " + response.status);
    return response.json();
}

function markCurrentLevel() {
    const code = currentLevel.dataset.code;
    for (const item of allLevels.children) {
        if (code && item.dataset.code === code) {
            item.setAttribute("aria-current", "true");
        } else {
            item.removeAttribute("aria-current");
        }
    }
}

async function loadCurrentLevel() {
    const requestId = ++latestLevelRequest;
    try {
        const level = await getJson("/api/levels/current");
        if (requestId !== latestLevelRequest) return;
        currentLevel.textContent = level.displayName;
        currentLevel.dataset.code = level.code;
        markCurrentLevel();
    } catch (error) {
        if (requestId !== latestLevelRequest) return;
        currentLevel.textContent = "Не удалось загрузить текущий уровень.";
        delete currentLevel.dataset.code;
        markCurrentLevel();
        console.error(error);
    }
}

async function loadHistory() {
    const requestId = ++latestHistoryRequest;
    try {
        const entries = await getJson("/api/levels/history");
        if (requestId !== latestHistoryRequest) return;
        historyList.replaceChildren();
        historyMessage.textContent = entries.length ? "" : "Пока нет закрытых месяцев.";
        for (const entry of entries) {
            const item = document.createElement("li");
            item.textContent = `${formatMonth(entry.month)} — ${entry.level.displayName}`;
            historyList.appendChild(item);
        }
    } catch (error) {
        if (requestId !== latestHistoryRequest) return;
        historyList.replaceChildren();
        historyMessage.textContent = "Не удалось загрузить историю.";
        console.error(error);
    }
}

async function loadAllLevels() {
    try {
        const levels = await getJson("/api/levels");
        allLevels.replaceChildren();
        levelError.textContent = "";
        for (const level of levels) {
            const item = document.createElement("li");
            item.textContent = level.displayName;
            item.dataset.code = level.code;
            allLevels.appendChild(item);
        }
        markCurrentLevel();
    } catch (error) {
        levelError.textContent = "Не удалось загрузить список уровней.";
        console.error(error);
    }
}

function refreshProgress() {
    return Promise.all([loadCurrentLevel(), loadHistory()]);
}

async function closeSelectedMonth(event) {
    event.preventDefault();
    if (button.disabled || !closeForm.reportValidity()) return;
    const month = monthInput.value;
    const label = formatMonth(month);
    if (!window.confirm(
        `Закрыть месяц — ${label}?\n\n` +
        "Проверьте расходы перед закрытием. Повторное закрытие не пересчитает уровень."
    )) return;

    button.disabled = true;
    monthInput.disabled = true;
    message.textContent = "Закрываем месяц…";
    try {
        const response = await fetch("/api/levels/history/" + month, { method: "PUT" });
        if (response.status === 400) {
            message.textContent = "Можно закрыть только завершённый месяц.";
            return;
        }
        if (response.status === 409) {
            message.textContent = "Сервер отклонил закрытие. Проверьте историю за выбранный месяц.";
        } else if (response.ok) {
            const entry = response.status === 204 ? null : await response.json().catch(() => null);
            const name = entry?.level?.displayName;
            message.textContent = `Месяц закрыт (${label}).` + (name ? ` Уровень — ${name}.` : "");
        } else {
            throw new Error("HTTP " + response.status);
        }
    } catch (error) {
        message.textContent = "Не удалось подтвердить закрытие. Проверьте историю по месяцам.";
        console.error(error);
    } finally {
        monthInput.disabled = false;
        button.disabled = false;
    }

    // Даже при потере ответа PUT мог выполниться. Запрашиваем оба результата заново.
    await refreshProgress();
}

function updateMonthLimit() {
    monthInput.max = lastCompletedMonth();
}

updateMonthLimit();
monthInput.value = monthInput.max;
monthInput.addEventListener("focus", updateMonthLimit);
monthInput.addEventListener("change", () => { message.textContent = ""; });
closeForm.addEventListener("submit", closeSelectedMonth);
window.addEventListener("pageshow", (event) => {
    if (event.persisted) {
        updateMonthLimit();
        message.textContent = "";
        refreshProgress();
    }
});
refreshProgress();
loadAllLevels();
