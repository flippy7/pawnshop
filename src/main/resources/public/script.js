"use strict";

// Клієнт лише передає введення, показує відповідь і повторно читає список.
const form = document.getElementById("item-form");
const idField = document.getElementById("item-id");
const descriptionField = document.getElementById("item-description");
const valueField = document.getElementById("item-value");
const message = document.getElementById("message");
const tableBody = document.getElementById("items");
const saveButton = document.getElementById("save-button");
const cancelButton = document.getElementById("cancel-button");
const dialog = document.getElementById("delete-dialog");
let rows = new Map();
let editingId = null;
let deletingId = null;
let busy = false;

function showMessage(text, success) {
  message.textContent = text;
  message.className = "notice " + (success ? "notice--success" : "notice--error");
  message.hidden = false;
}

async function request(method, path, body) {
  const options = { method, cache: "no-store", headers: { "Content-Type": "application/json" } };
  if (body !== undefined) options.body = JSON.stringify(body);
  const response = await fetch(path, options);
  const data = await response.json();
  return { ok: response.ok, data };
}

function render(items) {
  rows = new Map(items.map(item => [item.id, item]));
  tableBody.replaceChildren();
  document.getElementById("record-count").textContent = "Усього записів: " + items.length;
  if (!items.length) {
    const cell = document.createElement("td");
    cell.colSpan = 4;
    cell.className = "empty-cell";
    cell.textContent = "У реєстрі ще немає заставних речей. Додайте перший запис.";
    const row = document.createElement("tr");
    row.append(cell);
    tableBody.append(row);
    return;
  }
  for (const item of items) {
    const row = document.createElement("tr");
    for (const [index, value] of [item.id, item.description, item.appraisedValue].entries()) {
      const cell = document.createElement("td");
      cell.textContent = value;
      if (index === 2) cell.className = "money";
      row.append(cell);
    }
    const actionsCell = document.createElement("td");
    const actions = document.createElement("div");
    actions.className = "row-actions";
    for (const [action, label] of [["edit", "Змінити"], ["delete", "Видалити"]]) {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "row-action " + action;
      button.dataset.action = action;
      button.dataset.id = item.id;
      button.textContent = label;
      button.setAttribute("aria-label", label + " річ " + item.id);
      actions.append(button);
    }
    actionsCell.append(actions);
    row.append(actionsCell);
    tableBody.append(row);
  }
}

async function loadItems() {
  const result = await request("GET", "/api/pawnshop");
  if (result.ok) render(result.data.items);
  else showMessage(result.data.message, false);
}

function cancelEdit() {
  editingId = null;
  form.reset();
  idField.readOnly = false;
  document.getElementById("form-title").textContent = "Додати заставну річ";
  document.getElementById("form-intro").textContent = "Заповніть відомості для нового запису.";
  saveButton.textContent = "Додати річ";
  cancelButton.hidden = true;
}

function setBusy(value) {
  busy = value;
  document.getElementById("fields").disabled = value;
  document.getElementById("delete-confirm").disabled = value;
}

form.addEventListener("submit", async event => {
  event.preventDefault();
  if (busy) return;
  const item = { id: idField.value, description: descriptionField.value, appraisedValue: valueField.value };
  const path = editingId === null ? "/api/pawnshop" : "/api/pawnshop/" + encodeURIComponent(editingId);
  setBusy(true);
  try {
    const result = await request(editingId === null ? "POST" : "PUT", path, item);
    showMessage(result.data.message, result.ok);
    if (result.ok) cancelEdit();
    await loadItems();
  } catch (error) {
    showMessage("Немає зв’язку із сервером. Перевірте роботу програми та оновіть список.", false);
  } finally { setBusy(false); }
});

tableBody.addEventListener("click", event => {
  const button = event.target.closest("button[data-action]");
  if (!button || busy) return;
  const item = rows.get(button.dataset.id);
  if (!item) return;
  if (button.dataset.action === "edit") {
    editingId = item.id;
    idField.value = item.id;
    idField.readOnly = true;
    descriptionField.value = item.description;
    valueField.value = item.appraisedValue;
    document.getElementById("form-title").textContent = "Змінити заставну річ";
    document.getElementById("form-intro").textContent = "Оновіть опис або оцінку. Ідентифікатор залишається незмінним.";
    saveButton.textContent = "Зберегти зміни";
    cancelButton.hidden = false;
    descriptionField.focus();
  } else {
    deletingId = item.id;
    document.getElementById("delete-id").textContent = item.id;
    dialog.showModal();
  }
});

document.getElementById("delete-confirm").addEventListener("click", async () => {
  if (busy || deletingId === null) return;
  const id = deletingId;
  setBusy(true);
  try {
    const result = await request("DELETE", "/api/pawnshop/" + encodeURIComponent(id));
    dialog.close();
    showMessage(result.data.message, result.ok);
    if (result.ok && editingId === id) cancelEdit();
    await loadItems();
  } catch (error) {
    dialog.close();
    showMessage("Немає зв’язку із сервером. Перевірте роботу програми та оновіть список.", false);
  } finally { setBusy(false); deletingId = null; }
});
document.getElementById("delete-cancel").addEventListener("click", () => dialog.close());
cancelButton.addEventListener("click", cancelEdit);
document.getElementById("refresh-button").addEventListener("click", () => loadItems().catch(() => showMessage("Не вдалося отримати список. Перевірте з’єднання із сервером.", false)));
loadItems().catch(() => showMessage("Не вдалося отримати список. Перевірте з’єднання із сервером.", false));
