const currency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL"
});

const byId = id => document.getElementById(id);
const elements = {
  accountCount: byId("account-count"),
  accountDialog: byId("account-dialog"),
  accountForm: byId("account-form"),
  accountRows: byId("account-rows"),
  accountsSearch: byId("accounts-search"),
  balanceRows: byId("balance-rows"),
  balancesSearch: byId("balances-search"),
  balancesTotal: byId("balances-total"),
  detailsDialog: byId("details-dialog"),
  detailsList: byId("details-list"),
  detailsTitle: byId("details-title"),
  overviewEmpty: byId("overview-empty"),
  overviewRows: byId("overview-rows"),
  toast: byId("toast"),
  totalBalance: byId("total-balance"),
  transactionAmount: byId("transaction-amount"),
  transactionDialog: byId("transaction-dialog"),
  transactionDescription: byId("transaction-description"),
  transactionForm: byId("transaction-form"),
  transactionSubmit: byId("transaction-submit"),
  transactionTitle: byId("transaction-title"),
  userCount: byId("user-count"),
  userRows: byId("user-rows"),
  usersSearch: byId("users-search")
};

let accounts = [];
let transactionAccount = null;
let transactionOperation = "deposit";
let toastTimer;

byId("today-label").textContent = new Date().toLocaleDateString("pt-BR", {
  day: "2-digit",
  month: "long",
  year: "numeric"
});

async function request(path, options = {}) {
  const response = await fetch(path, options);
  const result = await response.json();
  if (!response.ok) {
    throw new Error(result.error || "Não foi possível concluir a operação.");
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

function makeAction(operation, text, extraClass = "") {
  const button = document.createElement("button");
  button.type = "button";
  button.className = `table-action ${extraClass}`.trim();
  button.dataset.operation = operation;
  button.textContent = text;
  return button;
}

function makeOwnerCell(account) {
  const cell = document.createElement("td");
  const owner = document.createElement("div");
  owner.className = "owner-cell";
  const avatar = document.createElement("span");
  avatar.className = "avatar";
  avatar.textContent = account.name.trim().split(/\s+/).slice(0, 2)
    .map(part => part[0] || "").join("").toUpperCase();
  const name = document.createElement("strong");
  name.textContent = account.name;
  owner.append(avatar, name);
  cell.append(owner);
  return cell;
}

function renderOverview() {
  const total = accounts.reduce((sum, account) => sum + Number(account.balance), 0);
  elements.totalBalance.textContent = formatCurrency(total);
  elements.accountCount.textContent = String(accounts.length);
  elements.userCount.textContent = String(uniqueUsers().length);

  elements.overviewRows.replaceChildren();
  for (const account of accounts.slice(0, 5)) {
    const row = document.createElement("tr");
    row.dataset.accountNumber = String(account.number);
    row.append(
      makeOwnerCell(account),
      makeCell(String(account.number)),
      makeCell(account.cpf),
      makeCell(formatCurrency(account.balance), "balance-cell")
    );
    const actionCell = document.createElement("td");
    actionCell.append(makeAction("details", "Detalhes"));
    row.append(actionCell);
    elements.overviewRows.append(row);
  }
  elements.overviewEmpty.hidden = accounts.length !== 0;
  elements.balancesTotal.textContent = formatCurrency(total);
}

function uniqueUsers() {
  const users = new Map();
  for (const account of accounts) {
    const key = account.cpf.trim();
    if (!users.has(key)) {
      users.set(key, { ...account, accountCount: 0 });
    }
    users.get(key).accountCount += 1;
  }
  return Array.from(users.values()).sort((left, right) => left.name.localeCompare(right.name, "pt-BR"));
}

function renderUsers() {
  const query = elements.usersSearch.value.trim().toLocaleLowerCase("pt-BR");
  const users = uniqueUsers().filter(user =>
    [user.name, user.email, user.cpf].some(value =>
      value.toLocaleLowerCase("pt-BR").includes(query)
    )
  );
  elements.userRows.replaceChildren();
  for (const user of users) {
    const row = document.createElement("tr");
    row.dataset.accountNumber = String(user.number);
    row.append(
      makeOwnerCell(user),
      makeCell(user.email),
      makeCell(user.cpf),
      makeCell(`${user.accountCount} conta(s)`)
    );
    const action = document.createElement("td");
    action.append(makeAction("details", "Ver conta"));
    row.append(action);
    elements.userRows.append(row);
  }
  byId("users-count-label").textContent = `${users.length} titular(es)`;
  byId("users-empty").hidden = users.length !== 0;
}

function renderAccounts() {
  const query = elements.accountsSearch.value.trim().toLocaleLowerCase("pt-BR");
  const visibleAccounts = accounts.filter(account =>
    [account.name, account.cpf, account.email, String(account.number)]
      .some(value => value.toLocaleLowerCase("pt-BR").includes(query))
  );
  elements.accountRows.replaceChildren();
  for (const account of visibleAccounts) {
    const row = document.createElement("tr");
    row.dataset.accountNumber = String(account.number);
    row.append(
      makeOwnerCell(account),
      makeCell(String(account.number)),
      makeCell(account.cpf),
      makeCell(account.email),
      makeCell(formatCurrency(account.balance), "balance-cell")
    );
    const actions = document.createElement("td");
    const group = document.createElement("div");
    group.className = "row-actions";
    group.append(
      makeAction("details", "Detalhes"),
      makeAction("deposit", "Depositar", "primary-row-action"),
      makeAction("withdraw", "Sacar")
    );
    actions.append(group);
    row.append(actions);
    elements.accountRows.append(row);
  }
  byId("accounts-count-label").textContent = `${visibleAccounts.length} conta(s) encontrada(s)`;
  byId("accounts-empty").hidden = visibleAccounts.length !== 0;
}

function renderBalances() {
  const query = elements.balancesSearch.value.trim().toLocaleLowerCase("pt-BR");
  const visibleAccounts = accounts.filter(account =>
    [account.name, String(account.number)].some(value =>
      value.toLocaleLowerCase("pt-BR").includes(query)
    )
  );
  elements.balanceRows.replaceChildren();
  for (const account of visibleAccounts) {
    const row = document.createElement("tr");
    row.dataset.accountNumber = String(account.number);
    row.append(
      makeOwnerCell(account),
      makeCell(String(account.number)),
      makeCell(formatCurrency(account.balance), "balance-cell")
    );
    const actions = document.createElement("td");
    const group = document.createElement("div");
    group.className = "row-actions";
    group.append(
      makeAction("deposit", "Depositar", "primary-row-action"),
      makeAction("withdraw", "Sacar")
    );
    actions.append(group);
    row.append(actions);
    elements.balanceRows.append(row);
  }
  byId("balances-count-label").textContent = `${visibleAccounts.length} conta(s) encontrada(s)`;
  byId("balances-empty").hidden = visibleAccounts.length !== 0;
}

function renderAll() {
  renderOverview();
  renderUsers();
  renderAccounts();
  renderBalances();
}

function route() {
  const routeName = window.location.hash.replace(/^#\/?/, "") || "overview";
  const validRoutes = new Set(["overview", "users", "accounts", "balances"]);
  const selected = validRoutes.has(routeName) ? routeName : "overview";
  if (selected !== routeName) {
    window.location.hash = `/${selected}`;
    return;
  }

  document.querySelectorAll("[data-page]").forEach(page => {
    page.hidden = page.dataset.page !== selected;
  });
  document.querySelectorAll("[data-nav]").forEach(link => {
    const active = link.dataset.nav === selected;
    link.classList.toggle("active", active);
    if (active) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  });
  document.title = `Banquinho Manu | ${{
    overview: "Visão geral",
    users: "Usuários",
    accounts: "Contas correntes",
    balances: "Saldos"
  }[selected]}`;
}

async function loadAccounts() {
  try {
    accounts = await request("/api/accounts");
    renderAll();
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
  elements.transactionDescription.textContent = `Conta ${accountNumber}`;
  elements.transactionSubmit.textContent = isDeposit ? "Confirmar depósito" : "Confirmar saque";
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

document.querySelectorAll("dialog").forEach(dialog => {
  dialog.addEventListener("click", event => {
    if (event.target === dialog) dialog.close();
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

document.querySelectorAll("#overview-rows, #user-rows, #account-rows, #balance-rows")
  .forEach(tbody => {
    tbody.addEventListener("click", event => {
      const button = event.target.closest("button[data-operation]");
      if (!button) return;
      const row = button.closest("tr");
      const account = accounts.find(item => String(item.number) === row.dataset.accountNumber);
      if (!account) return;
      if (button.dataset.operation === "details") showAccountDetails(account);
      else openTransaction(account.number, button.dataset.operation);
    });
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

elements.usersSearch.addEventListener("input", renderUsers);
elements.accountsSearch.addEventListener("input", renderAccounts);
elements.balancesSearch.addEventListener("input", renderBalances);
window.addEventListener("hashchange", route);
route();
loadAccounts();
