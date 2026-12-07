const currency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL"
});

const elements = {
  accountCount: document.querySelector("#account-count"),
  accountDialog: document.querySelector("#account-dialog"),
  accountForm: document.querySelector("#account-form"),
  accountRows: document.querySelector("#account-rows"),
  balance: document.querySelector("#total-balance"),
  detailsDialog: document.querySelector("#details-dialog"),
  detailsList: document.querySelector("#details-list"),
  detailsTitle: document.querySelector("#details-title"),
  emptyState: document.querySelector("#empty-state"),
  tableWrap: document.querySelector("#table-wrap"),
  toast: document.querySelector("#toast"),
  today: document.querySelector("#today-label"),
  totalLimit: document.querySelector("#total-limit"),
  transactionAmount: document.querySelector("#transaction-amount"),
  transactionDialog: document.querySelector("#transaction-dialog"),
  transactionDescription: document.querySelector("#transaction-description"),
  transactionForm: document.querySelector("#transaction-form"),
  transactionSubmit: document.querySelector("#transaction-submit"),
  transactionTitle: document.querySelector("#transaction-title")
};

let accounts = [];
let transactionAccount = null;
let transactionOperation = "deposit";
let toastTimer;

elements.today.textContent = new Date().toLocaleDateString("pt-BR", {
  weekday: "long",
  day: "2-digit",
  month: "long"
}).toLocaleUpperCase("pt-BR");

async function request(path, options = {}) {
  const response = await fetch(path, options);
  const result = await response.json();
  if (!response.ok) {
    throw new Error(result.error || "Nao foi possivel concluir a operacao.");
  }
  return result;
}

function formatCurrency(value) {
  return currency.format(Number(value));
}

function showToast(message, isError = false) {
  window.clearTimeout(toastTimer);
  elements.toast.textContent = message;
  elements.toast.classList.toggle("error", isError);
  elements.toast.classList.add("visible");
  toastTimer = window.setTimeout(() => elements.toast.classList.remove("visible"), 3600);
}

function makeCell(text, className = "") {
  const cell = document.createElement("td");
  if (className) cell.className = className;
  cell.textContent = text;
  return cell;
}

function initials(name) {
  return name.trim().split(/\s+/).slice(0, 2).map(part => part[0] || "").join("").toUpperCase();
}

function renderAccounts() {
  elements.accountRows.replaceChildren();
  let totalBalance = 0;
  let totalLimit = 0;

  for (const account of accounts) {
    totalBalance += Number(account.balance);
    totalLimit += Number(account.limit || 0);

    const row = document.createElement("tr");
    row.append(makeCell(String(account.number)));

    const owner = document.createElement("td");
    const ownerContent = document.createElement("div");
    ownerContent.className = "owner-cell";
    const avatar = document.createElement("span");
    avatar.className = "avatar";
    avatar.textContent = initials(account.name);
    const nameBlock = document.createElement("span");
    nameBlock.className = "owner-name";
    nameBlock.textContent = account.name;
    const type = document.createElement("span");
    type.className = "owner-type";
    type.textContent = "Conta corrente";
    nameBlock.append(type);
    ownerContent.append(avatar, nameBlock);
    owner.append(ownerContent);
    row.append(owner);

    row.append(makeCell(account.cpf));
    row.append(makeCell(formatCurrency(account.balance), "balance-cell"));

    const actions = document.createElement("td");
    const actionGroup = document.createElement("div");
    actionGroup.className = "row-actions";
    actionGroup.append(
      makeAction("deposit", "Depositar", "primary-row-action"),
      makeAction("withdraw", "Sacar"),
      makeAction("details", "Detalhes")
    );
    actions.append(actionGroup);
    row.append(actions);
    row.dataset.accountNumber = String(account.number);
    elements.accountRows.append(row);
  }

  elements.accountCount.textContent = String(accounts.length);
  elements.balance.textContent = formatCurrency(totalBalance);
  elements.totalLimit.textContent = formatCurrency(totalLimit);
  elements.emptyState.hidden = accounts.length !== 0;
  elements.tableWrap.hidden = accounts.length === 0;
}

function makeAction(operation, text, extraClass = "") {
  const button = document.createElement("button");
  button.type = "button";
  button.className = `table-action ${extraClass}`.trim();
  button.dataset.operation = operation;
  button.textContent = text;
  return button;
}

async function loadAccounts() {
  try {
    accounts = await request("/api/accounts");
    renderAccounts();
  } catch (error) {
    showToast(error.message, true);
  }
}

function formBody(form) {
  return new URLSearchParams(new FormData(form));
}

function openTransaction(accountNumber, operation) {
  transactionAccount = accountNumber;
  transactionOperation = operation;
  const isDeposit = operation === "deposit";
  elements.transactionTitle.textContent = isDeposit ? "Depositar" : "Sacar";
  elements.transactionDescription.textContent =
    `${isDeposit ? "Deposito" : "Saque"} na conta ${accountNumber}`;
  elements.transactionSubmit.textContent = isDeposit ? "Confirmar deposito" : "Confirmar saque";
  elements.transactionAmount.value = "";
  elements.transactionDialog.showModal();
  elements.transactionAmount.focus();
}

function showAccountDetails(account) {
  elements.detailsTitle.textContent = `Conta ${account.number}`;
  elements.detailsList.replaceChildren();
  const details = [
    ["Titular", account.name],
    ["CPF", account.cpf],
    ["Telefone", account.phone],
    ["E-mail", account.email],
    ["Idade", String(account.age)],
    ["Saldo", formatCurrency(account.balance)],
    ["Limite especial", formatCurrency(account.limit || 0)]
  ];

  for (const [label, value] of details) {
    const item = document.createElement("div");
    item.className = "detail-item";
    const term = document.createElement("dt");
    term.textContent = label;
    const description = document.createElement("dd");
    description.textContent = value;
    item.append(term, description);
    elements.detailsList.append(item);
  }
  elements.detailsDialog.showModal();
}

document.querySelectorAll("[data-open-account]").forEach(button => {
  button.addEventListener("click", () => elements.accountDialog.showModal());
});

document.querySelectorAll("[data-close-dialog]").forEach(button => {
  button.addEventListener("click", () => button.closest("dialog").close());
});

document.querySelectorAll("[data-nav]").forEach(link => {
  link.addEventListener("click", () => {
    document.querySelectorAll("[data-nav]").forEach(item => item.classList.remove("active"));
    link.classList.add("active");
  });
});

elements.accountForm.addEventListener("submit", async event => {
  event.preventDefault();
  const submitButton = elements.accountForm.querySelector('[type="submit"]');
  submitButton.disabled = true;
  try {
    const account = await request("/api/accounts", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
      body: formBody(elements.accountForm)
    });
    elements.accountForm.reset();
    elements.accountDialog.close();
    await loadAccounts();
    showToast(`Conta ${account.number} criada com sucesso.`);
  } catch (error) {
    showToast(error.message, true);
  } finally {
    submitButton.disabled = false;
  }
});

elements.accountRows.addEventListener("click", event => {
  const button = event.target.closest("button[data-operation]");
  if (!button) return;

  const row = button.closest("tr");
  const number = row.dataset.accountNumber;
  const account = accounts.find(item => String(item.number) === number);
  if (!account) return;

  if (button.dataset.operation === "details") {
    showAccountDetails(account);
  } else {
    openTransaction(number, button.dataset.operation);
  }
});

elements.transactionForm.addEventListener("submit", async event => {
  event.preventDefault();
  const submitButton = elements.transactionForm.querySelector('[type="submit"]');
  submitButton.disabled = true;
  try {
    const account = await request(
      `/api/accounts/${encodeURIComponent(transactionAccount)}/${transactionOperation}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" },
        body: formBody(elements.transactionForm)
      }
    );
    elements.transactionDialog.close();
    await loadAccounts();
    showToast(`Saldo atualizado: ${formatCurrency(account.balance)}.`);
  } catch (error) {
    showToast(error.message, true);
  } finally {
    submitButton.disabled = false;
  }
});

for (const dialog of document.querySelectorAll("dialog")) {
  dialog.addEventListener("click", event => {
    if (event.target === dialog) dialog.close();
  });
}

loadAccounts();
