/* LibraCore LMS — Frontend JavaScript (ES2022, no framework) */
"use strict";

const API = {
    async request(method, url, body) {
        const opts = { method, headers: { "Content-Type": "application/json" } };
        if (body) opts.body = JSON.stringify(body);
        const res = await fetch(url, opts);
        const data = await res.json().catch(() => null);
        if (res.status === 401) { showLogin(); throw new Error("Session expired"); }
        if (!res.ok) throw new Error(data?.error || `HTTP ${res.status}`);
        return data;
    },
    get(url)       { return this.request("GET", url); },
    post(url, b)   { return this.request("POST", url, b); },
    put(url, b)    { return this.request("PUT", url, b); },
    delete(url)    { return this.request("DELETE", url); }
};

/* ───────── Auth ───────── */
async function checkAuth() {
    try {
        const r = await API.get("/api/auth/me");
        if (r.authenticated) { showApp(r); return; }
    } catch {}
    showLogin();
}

function showLogin() {
    document.getElementById("login-page").classList.remove("d-none");
    document.getElementById("app-page").classList.add("d-none");
}

function showApp(authInfo) {
    document.getElementById("login-page").classList.add("d-none");
    document.getElementById("app-page").classList.remove("d-none");
    const el = document.getElementById("db-badge");
    if (el && authInfo?.databaseEngine) el.textContent = authInfo.databaseEngine.toUpperCase() + " Connected";
    navigateTo("dashboard");
}

async function doLogin() {
    const username = document.getElementById("login-user").value.trim();
    const password = document.getElementById("login-pass").value;
    const errEl = document.getElementById("login-error");
    errEl.classList.add("d-none");
    try {
        const r = await API.post("/api/auth/login", { username, password });
        showApp(r);
    } catch (e) { errEl.textContent = e.message; errEl.classList.remove("d-none"); }
}

async function doLogout() {
    try { await API.post("/api/auth/logout"); } catch {}
    showLogin();
}

/* ───────── Navigation ───────── */
let currentPage = "";
function navigateTo(page) {
    currentPage = page;
    document.querySelectorAll(".page-section").forEach(s => s.classList.add("d-none"));
    document.getElementById("page-" + page)?.classList.remove("d-none");
    document.querySelectorAll(".lc-sidebar .nav-link").forEach(l => {
        l.classList.toggle("active", l.dataset.page === page);
    });
    const titles = {
        dashboard: ["Dashboard", "Live library statistics and recent activity"],
        books: ["Books Catalog", "Add, edit, delete, and search library books"],
        members: ["Members", "Register and manage Student & Faculty members"],
        issue: ["Issue Book", "Borrow books with availability and limit validation"],
        return: ["Return Book", "Process returns and calculate overdue fines"],
        transactions: ["Transaction History", "Complete issue and return audit log"]
    };
    const [t, s] = titles[page] || [page, ""];
    document.getElementById("header-title").textContent = t;
    document.getElementById("header-subtitle").textContent = s;
    setStatus("Ready");
    if (page === "dashboard") loadDashboard();
    else if (page === "books") loadBooks();
    else if (page === "members") loadMembers();
    else if (page === "issue") loadIssue();
    else if (page === "return") loadReturn();
    else if (page === "transactions") loadTransactions();
}

function setStatus(msg) { document.getElementById("status-text").textContent = msg; }

/* ───────── Dashboard ───────── */
async function loadDashboard() {
    try {
        const d = await API.get("/api/dashboard");
        const s = d.stats;
        document.getElementById("stat-titles").textContent = s.totalBookTitles;
        document.getElementById("stat-copies").textContent = s.availableBookCopies + " / " + s.totalBookCopies;
        document.getElementById("stat-members").textContent = s.totalMembers;
        document.getElementById("stat-active").textContent = s.activeLoans;
        document.getElementById("stat-overdue").textContent = s.overdueLoans;
        document.getElementById("stat-fines").textContent = "₹" + s.totalFinesCollected.toFixed(2);
        const tbody = document.getElementById("recent-tbody");
        tbody.innerHTML = "";
        d.recentTransactions.forEach(l => {
            const badge = statusBadge(l.effectiveStatus);
            tbody.innerHTML += `<tr><td>${l.id}</td><td>${esc(l.bookTitle)}</td><td>${esc(l.memberName)}</td>
                <td>${l.issueDate}</td><td>${l.dueDate}</td><td>${badge}</td><td>₹${l.fineAmount.toFixed(2)}</td></tr>`;
        });
    } catch (e) { setStatus("Error: " + e.message); }
}

async function loadDemoData() {
    try {
        const r = await API.post("/api/demo/load");
        alert(r.message);
        loadDashboard();
    } catch (e) { alert(e.message); }
}

/* ───────── Books ───────── */
async function loadBooks() {
    try {
        const q = document.getElementById("book-search")?.value || "";
        const books = await API.get("/api/books?q=" + encodeURIComponent(q));
        const tbody = document.getElementById("books-tbody");
        tbody.innerHTML = "";
        books.forEach(b => {
            tbody.innerHTML += `<tr data-id="${b.id}"><td>${b.id}</td><td>${esc(b.isbn)}</td><td>${esc(b.title)}</td>
                <td>${esc(b.author)}</td><td>${esc(b.category)}</td><td>${b.totalCopies}</td><td>${b.availableCopies}</td>
                <td><button class="btn btn-sm btn-outline-primary me-1" onclick="editBookRow(${b.id})"><i class="bi bi-pencil"></i></button>
                <button class="btn btn-sm btn-outline-danger" onclick="deleteBook(${b.id},'${esc(b.title)}')"><i class="bi bi-trash"></i></button></td></tr>`;
        });
        window._booksData = books;
    } catch (e) { setStatus("Error: " + e.message); }
}

function showBookModal(book) {
    document.getElementById("bookModalLabel").textContent = book ? "Edit Book" : "Add New Book";
    document.getElementById("book-form-id").value = book ? book.id : "";
    document.getElementById("book-isbn").value = book ? book.isbn : "";
    document.getElementById("book-title").value = book ? book.title : "";
    document.getElementById("book-author").value = book ? book.author : "";
    document.getElementById("book-category").value = book ? book.category : "";
    document.getElementById("book-copies").value = book ? book.totalCopies : 1;
    new bootstrap.Modal(document.getElementById("bookModal")).show();
}

function editBookRow(id) {
    const b = (window._booksData || []).find(x => x.id === id);
    if (b) showBookModal(b);
}

async function saveBook() {
    const id = document.getElementById("book-form-id").value;
    const payload = {
        isbn: document.getElementById("book-isbn").value.trim(),
        title: document.getElementById("book-title").value.trim(),
        author: document.getElementById("book-author").value.trim(),
        category: document.getElementById("book-category").value.trim(),
        totalCopies: parseInt(document.getElementById("book-copies").value) || 0
    };
    try {
        if (id) await API.put("/api/books/" + id, payload);
        else await API.post("/api/books", payload);
        bootstrap.Modal.getInstance(document.getElementById("bookModal"))?.hide();
        loadBooks(); setStatus(id ? "Book updated" : "Book added");
    } catch (e) { alert(e.message); }
}

async function deleteBook(id, title) {
    if (!confirm(`Delete book "${title}"?`)) return;
    try { await API.delete("/api/books/" + id); loadBooks(); setStatus("Book deleted"); }
    catch (e) { alert(e.message); }
}

/* ───────── Members ───────── */
async function loadMembers() {
    try {
        const q = document.getElementById("member-search")?.value || "";
        const members = await API.get("/api/members?q=" + encodeURIComponent(q));
        const tbody = document.getElementById("members-tbody");
        tbody.innerHTML = "";
        members.forEach(m => {
            tbody.innerHTML += `<tr data-id="${m.id}"><td>${m.id}</td><td>${esc(m.memberCode)}</td><td>${esc(m.fullName)}</td>
                <td>${esc(m.email)}</td><td>${esc(m.phone)}</td><td>${m.membershipLabel}</td>
                <td>${m.activeLoansCount} / ${m.maxBorrowLimit}</td>
                <td><button class="btn btn-sm btn-outline-primary me-1" onclick="editMemberRow(${m.id})"><i class="bi bi-pencil"></i></button>
                <button class="btn btn-sm btn-outline-danger" onclick="deleteMember(${m.id},'${esc(m.fullName)}')"><i class="bi bi-trash"></i></button></td></tr>`;
        });
        window._membersData = members;
    } catch (e) { setStatus("Error: " + e.message); }
}

function showMemberModal(m) {
    document.getElementById("memberModalLabel").textContent = m ? "Edit Member" : "Register New Member";
    document.getElementById("member-form-id").value = m ? m.id : "";
    document.getElementById("member-code").value = m ? m.memberCode : "";
    document.getElementById("member-name").value = m ? m.fullName : "";
    document.getElementById("member-email").value = m ? m.email : "";
    document.getElementById("member-phone").value = m ? m.phone : "";
    document.getElementById("member-type").value = m ? m.membershipType : "STUDENT";
    new bootstrap.Modal(document.getElementById("memberModal")).show();
}

function editMemberRow(id) {
    const m = (window._membersData || []).find(x => x.id === id);
    if (m) showMemberModal(m);
}

async function saveMember() {
    const id = document.getElementById("member-form-id").value;
    const payload = {
        memberCode: document.getElementById("member-code").value.trim(),
        fullName: document.getElementById("member-name").value.trim(),
        email: document.getElementById("member-email").value.trim(),
        phone: document.getElementById("member-phone").value.trim(),
        membershipType: document.getElementById("member-type").value
    };
    try {
        if (id) await API.put("/api/members/" + id, payload);
        else await API.post("/api/members", payload);
        bootstrap.Modal.getInstance(document.getElementById("memberModal"))?.hide();
        loadMembers(); setStatus(id ? "Member updated" : "Member registered");
    } catch (e) { alert(e.message); }
}

async function deleteMember(id, name) {
    if (!confirm(`Delete member "${name}"?`)) return;
    try { await API.delete("/api/members/" + id); loadMembers(); setStatus("Member deleted"); }
    catch (e) { alert(e.message); }
}

/* ───────── Issue Book ───────── */
async function loadIssue() {
    loadIssueBooks(); loadIssueMembers();
    document.getElementById("issue-date").value = todayStr();
}

async function loadIssueBooks() {
    try {
        const q = document.getElementById("issue-book-search")?.value || "";
        const books = await API.get("/api/books?q=" + encodeURIComponent(q));
        const tbody = document.getElementById("issue-books-tbody");
        tbody.innerHTML = "";
        books.forEach(b => {
            const cls = b.availableCopies > 0 ? "" : "table-danger";
            tbody.innerHTML += `<tr class="${cls}" style="cursor:pointer" onclick="selectIssueBook(${b.id})">
                <td>${b.id}</td><td>${esc(b.title)}</td><td>${esc(b.author)}</td><td>${b.availableCopies} / ${b.totalCopies}</td></tr>`;
        });
        window._issueBooksData = books;
    } catch (e) { setStatus("Error: " + e.message); }
}

async function loadIssueMembers() {
    try {
        const q = document.getElementById("issue-member-search")?.value || "";
        const members = await API.get("/api/members?q=" + encodeURIComponent(q));
        const tbody = document.getElementById("issue-members-tbody");
        tbody.innerHTML = "";
        members.forEach(m => {
            const cls = m.activeLoansCount >= m.maxBorrowLimit ? "table-warning" : "";
            tbody.innerHTML += `<tr class="${cls}" style="cursor:pointer" onclick="selectIssueMember(${m.id})">
                <td>${m.id}</td><td>${esc(m.memberCode)}</td><td>${esc(m.fullName)}</td>
                <td>${m.membershipLabel}</td><td>${m.activeLoansCount} / ${m.maxBorrowLimit}</td></tr>`;
        });
        window._issueMembersData = members;
    } catch (e) { setStatus("Error: " + e.message); }
}

let _selectedBookId = null, _selectedMemberId = null;
function selectIssueBook(id) {
    _selectedBookId = id;
    const b = (window._issueBooksData || []).find(x => x.id === id);
    document.getElementById("issue-sel-book").textContent = b ? `${b.title} (${b.availableCopies} avail)` : "None";
    document.querySelectorAll("#issue-books-tbody tr").forEach(r => r.classList.remove("table-primary"));
    document.querySelector(`#issue-books-tbody tr[onclick*="${id}"]`)?.classList.add("table-primary");
    updateIssueSummary();
}

function selectIssueMember(id) {
    _selectedMemberId = id;
    const m = (window._issueMembersData || []).find(x => x.id === id);
    document.getElementById("issue-sel-member").textContent = m ? `${m.fullName} [${m.membershipLabel}]` : "None";
    document.querySelectorAll("#issue-members-tbody tr").forEach(r => r.classList.remove("table-primary"));
    document.querySelector(`#issue-members-tbody tr[onclick*="${id}"]`)?.classList.add("table-primary");
    updateIssueSummary();
}

function updateIssueSummary() {
    const m = (window._issueMembersData || []).find(x => x.id === _selectedMemberId);
    const b = (window._issueBooksData || []).find(x => x.id === _selectedBookId);
    const el = document.getElementById("issue-eligibility");
    if (!m || !b) { el.textContent = "Select both a book and a member"; el.className = "text-muted"; return; }
    if (b.availableCopies <= 0) { el.textContent = "⛔ No copies available"; el.className = "text-danger fw-bold"; }
    else if (m.activeLoansCount >= m.maxBorrowLimit) { el.textContent = `⛔ Limit reached (${m.activeLoansCount}/${m.maxBorrowLimit})`; el.className = "text-danger fw-bold"; }
    else { el.textContent = `✅ Eligible (${m.activeLoansCount}/${m.maxBorrowLimit} active, ${m.loanDurationDays} days loan)`; el.className = "text-success fw-bold"; }
    const issueDate = document.getElementById("issue-date").value;
    if (issueDate && m) {
        const due = new Date(issueDate);
        due.setDate(due.getDate() + m.loanDurationDays);
        document.getElementById("issue-due-preview").textContent = due.toISOString().slice(0, 10);
    }
}

async function doIssueBook() {
    if (!_selectedBookId || !_selectedMemberId) { alert("Select both a book and member."); return; }
    const issueDate = document.getElementById("issue-date").value;
    try {
        const loan = await API.post("/api/loans/issue", { bookId: _selectedBookId, memberId: _selectedMemberId, issueDate });
        alert(`Loan #${loan.id}: '${loan.bookTitle}' issued to ${loan.memberName}. Due on ${loan.dueDate}.`);
        _selectedBookId = null; _selectedMemberId = null;
        document.getElementById("issue-sel-book").textContent = "None selected";
        document.getElementById("issue-sel-member").textContent = "None selected";
        loadIssue();
    } catch (e) { alert(e.message); }
}

/* ───────── Return Book ───────── */
async function loadReturn() {
    document.getElementById("return-date").value = todayStr();
    loadActiveLoans();
}

async function loadActiveLoans() {
    try {
        const q = document.getElementById("return-search")?.value || "";
        const rd = document.getElementById("return-date")?.value || "";
        const loans = await API.get(`/api/loans/active?q=${encodeURIComponent(q)}&returnDate=${rd}`);
        const tbody = document.getElementById("return-tbody");
        tbody.innerHTML = "";
        loans.forEach(l => {
            const badge = statusBadge(l.effectiveStatus);
            tbody.innerHTML += `<tr style="cursor:pointer" onclick="selectReturnLoan(${l.id})">
                <td>${l.id}</td><td>${esc(l.bookTitle)}</td><td>${esc(l.memberName)} (${esc(l.memberCode)})</td>
                <td>${l.membershipType}</td><td>${l.issueDate}</td><td>${l.dueDate}</td><td>${badge}</td></tr>`;
        });
        window._activeLoansData = loans;
    } catch (e) { setStatus("Error: " + e.message); }
}

let _selectedLoanId = null;
function selectReturnLoan(id) {
    _selectedLoanId = id;
    const l = (window._activeLoansData || []).find(x => x.id === id);
    document.querySelectorAll("#return-tbody tr").forEach(r => r.classList.remove("table-primary"));
    document.querySelector(`#return-tbody tr[onclick*="${id}"]`)?.classList.add("table-primary");
    if (!l) return;
    document.getElementById("ret-loan-info").textContent = `#${l.id} — ${l.bookTitle} (Due ${l.dueDate})`;
    document.getElementById("ret-policy").textContent = `${l.membershipType} @ ₹${l.dailyFineRate.toFixed(2)}/day (${l.finePolicyDescription})`;
    document.getElementById("ret-overdue").textContent = l.overdueDays + " day(s)";
    document.getElementById("ret-fine").textContent = "₹" + l.estimatedFine.toFixed(2);
    document.getElementById("ret-fine").className = l.estimatedFine > 0 ? "text-danger fw-bold" : "text-success fw-bold";
}

async function doReturnBook() {
    if (!_selectedLoanId) { alert("Select an active loan to return."); return; }
    const returnDate = document.getElementById("return-date").value;
    try {
        const r = await API.post(`/api/loans/${_selectedLoanId}/return`, { returnDate });
        alert(`Returned '${r.bookTitle}' for ${r.memberName}. Fine: ₹${r.fineAmount.toFixed(2)}`);
        _selectedLoanId = null; loadReturn();
    } catch (e) { alert(e.message); }
}

/* ───────── Transactions ───────── */
async function loadTransactions() {
    try {
        const q = document.getElementById("txn-search")?.value || "";
        const st = document.getElementById("txn-status")?.value || "ALL";
        const loans = await API.get(`/api/loans?q=${encodeURIComponent(q)}&status=${st}`);
        const tbody = document.getElementById("txn-tbody");
        tbody.innerHTML = "";
        loans.forEach(l => {
            const badge = statusBadge(l.effectiveStatus);
            tbody.innerHTML += `<tr><td>${l.id}</td><td>${esc(l.bookTitle)}</td><td>${esc(l.bookIsbn)}</td>
                <td>${esc(l.memberName)} (${esc(l.memberCode)})</td><td>${l.issueDate}</td><td>${l.dueDate}</td>
                <td>${l.returnDate || "—"}</td><td>${badge}</td><td>₹${l.fineAmount.toFixed(2)}</td></tr>`;
        });
    } catch (e) { setStatus("Error: " + e.message); }
}

/* ───────── Helpers ───────── */
function esc(s) { const d = document.createElement("div"); d.textContent = s || ""; return d.innerHTML; }
function todayStr() { return new Date().toISOString().slice(0, 10); }
function statusBadge(st) {
    const cls = st === "Returned" ? "badge-returned" : st === "Overdue" ? "badge-overdue" : "badge-issued";
    return `<span class="badge ${cls}">${esc(st)}</span>`;
}

/* ───────── Init ───────── */
document.addEventListener("DOMContentLoaded", checkAuth);
