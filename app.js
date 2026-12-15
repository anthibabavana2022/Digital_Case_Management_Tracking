const app = document.querySelector("#app");

const roleNames = { client: "Client", advocate: "Advocate", admin: "Admin" };
const statusFlow = ["Submitted", "Verified", "Assigned", "In Hearing", "Closed"];
const supabaseUrl = "https://nlpwtkklsuqtuotjizqx.supabase.co";
const supabaseKey = "sb_publishable_V6PJrQDuaNvXN2gshkqTFw_BIk-VCm_";
const hearingsCalendarState = {
  year: 2026,
  month: 11,
  selectedDate: "2026-12-14",
  fetchedByDate: new Map()
};

async function supabaseAuth(path, body) {
  const response = await fetch(`${supabaseUrl}/auth/v1/${path}`, {
    method: "POST",
    headers: {
      "apikey": supabaseKey,
      "Authorization": `Bearer ${supabaseKey}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify(body)
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(data.msg || data.error_description || data.message || "Supabase authentication failed.");
    error.status = response.status;
    error.code = String(data.code || data.error_code || "").toLowerCase();
    throw error;
  }
  return data;
}

async function signUpWithSupabase({ name, email, password, role, phone, enrolment }) {
  return supabaseAuth("signup", {
    email,
    password,
    data: {
      name,
      role,
      phone,
      enrolment: enrolment || null,
      approved: role !== "advocate"
    }
  });
}

const seed = {
  version: 2,
  users: [
    { id: "u1", name: "Aarav Sharma", email: "aarav@dcms.com", password: "Client@123", role: "client", phone: "+91 98765 43210" },
    { id: "u2", name: "Nisha Rao", email: "nisha@dcms.com", password: "Client@123", role: "client", phone: "+91 98765 43111" },
    { id: "u3", name: "Kabir Mehta", email: "kabir@dcms.com", password: "Client@123", role: "client", phone: "+91 98765 43012" },
    { id: "u4", name: "Adv. Rajesh Kumar", email: "priya@dcms.com", password: "Advocate@123", role: "advocate", enrolment: "Property & Civil Litigation", blocked: false, approved: true },
    { id: "u5", name: "Adv. Rahul Sen", email: "rahul@dcms.com", password: "Advocate@123", role: "advocate", enrolment: "ENR-2020-2215", blocked: false, approved: true },
    { id: "u6", name: "Adv. Meera Iyer", email: "meera@dcms.com", password: "Advocate@123", role: "advocate", enrolment: "ENR-2018-0748", blocked: false, approved: true },
    { id: "u7", name: "DCMS Administrator", email: "admin@dcms.com", password: "Admin@123", role: "admin" }
  ],
  cases: [],
  hearings: [],
  documents: [],
  notifications: []
};

for (let i = 1; i <= 10; i++) {
  const status = ["Submitted", "Verified", "Assigned", "In Hearing", "Closed", "Adjourned", "Rejected"][i % 7];
  const client = seed.users[(i - 1) % 3];
  const advocate = seed.users[3 + ((i - 1) % 3)];
  seed.cases.push({
    id: `C${String(i).padStart(3, "0")}`,
    title: i % 2 ? `State v. Sharma ${i}` : `Mehta vs. National Authority ${i}`,
    category: i % 3 === 0 ? "Property" : i % 2 ? "Criminal" : "Civil",
    court: i % 2 ? "High Court" : "District Court",
    status,
    clientId: client.id,
    advocateId: status === "Submitted" ? null : advocate.id,
    description: "A sample case record for Digital Case Management and Tracking.",
    history: [
      { status: "Submitted", date: "2026-12-01", note: "Case submitted by client" },
      ...(status !== "Submitted" ? [{ status: "Verified", date: "2026-12-03", note: "Verified by admin" }] : [])
    ]
  });
}

const propertyCase = seed.cases.find((item) => item.id === "C001");
if (propertyCase) {
  propertyCase.title = "Property Dispute";
  propertyCase.category = "Property";
  propertyCase.court = "District Court";
  propertyCase.status = "In Hearing";
  propertyCase.advocateId = "u4";
  propertyCase.description = "Dispute regarding ownership of a residential property in Bangalore.";
  propertyCase.history = [
    { status: "Submitted", date: "2026-11-18", note: "Case submitted" },
    { status: "Verified", date: "2026-11-20", note: "Documents verified" },
    { status: "Assigned", date: "2026-11-22", note: "Assigned to Adv. Rajesh Kumar" },
    { status: "In Hearing", date: "2026-11-25", note: "First hearing scheduled" },
    { status: "Closed", date: "Pending final order", note: "Pending final order" }
  ];
}

for (let i = 1; i <= 8; i++) {
  seed.hearings.push({
    id: `H${String(i).padStart(3, "0")}`,
    caseId: `C${String(i).padStart(3, "0")}`,
    date: `2026-12-${String(i + 10).padStart(2, "0")}`,
    time: i % 2 ? "10:30 AM" : "2:00 PM",
    courtroom: `Courtroom ${i % 5 + 1}`,
    notes: "Attendance and documents required."
  });
}

const firstHearing = seed.hearings.find((item) => item.id === "H001");
if (firstHearing) {
  firstHearing.date = "2026-12-14";
  firstHearing.time = "10:00 AM";
  firstHearing.courtroom = "Courtroom 1";
  firstHearing.notes = "Documents and oral submissions required.";
}

seed.documents = [
  { id: "D001", name: "Sale Deed_1938.pdf", caseId: "C001", size: "2.4 MB", uploadedBy: "u1" },
  { id: "D002", name: "Evidence schedule.docx", caseId: "C002", size: "840 KB", uploadedBy: "u4" },
  { id: "D003", name: "Trust deed.pdf", caseId: "C003", size: "1.1 MB", uploadedBy: "u1" }
];

function loadStore() {
  const saved = localStorage.getItem("dcms-store");
  let stored = saved ? JSON.parse(saved) : null;
  if (!stored || stored.version !== seed.version) {
    localStorage.setItem("dcms-store", JSON.stringify(seed));
    stored = seed;
  }
  ensureAdminAccount(stored);
  localStorage.setItem("dcms-store", JSON.stringify(stored));
  return stored;
}
let store = loadStore();

function ensureAdminAccount(targetStore) {
  const adminIndex = targetStore.users.findIndex((user) => user.role === "admin");
  const admin = {
    id: "u7",
    name: "DCMS Administrator",
    email: "admin@dcms.com",
    password: "Admin@123",
    role: "admin"
  };
  if (adminIndex >= 0) {
    targetStore.users[adminIndex] = admin;
  } else {
    targetStore.users.push(admin);
  }
}

function saveStore() {
  ensureAdminAccount(store);
  localStorage.setItem("dcms-store", JSON.stringify(store));
}

function session() {
  return JSON.parse(localStorage.getItem("dcms-session") || "null");
}

function setSession(user) {
  localStorage.setItem("dcms-session", JSON.stringify(user));
}

async function getSupabaseUser(accessToken) {
  const response = await fetch(`${supabaseUrl}/auth/v1/user`, {
    headers: {
      "apikey": supabaseKey,
      "Authorization": `Bearer ${accessToken}`
    }
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.message || data.msg || "Authentication session is invalid.");
  return data;
}

async function ensureSupabaseSession() {
  const user = session();
  if (!user) throw new Error("Please sign in to upload documents.");

  let accessToken = user.accessToken || "";
  let refreshToken = user.refreshToken || "";
  const expiresAt = Number(user.expiresAt || 0);

  if (accessToken) {
    try {
      const authUser = await getSupabaseUser(accessToken);
      if (!expiresAt || expiresAt > Date.now() + 30000) {
        user.supabaseUserId = authUser.id;
        setSession(user);
        return { accessToken, authUser };
      }
    } catch (error) {
      accessToken = "";
    }
  }

  if (refreshToken) {
    const refreshResponse = await fetch(`${supabaseUrl}/auth/v1/token?grant_type=refresh_token`, {
      method: "POST",
      headers: {
        "apikey": supabaseKey,
        "Authorization": `Bearer ${supabaseKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ refresh_token: refreshToken })
    });
    const refreshData = await refreshResponse.json().catch(() => ({}));
    if (refreshResponse.ok && refreshData.access_token) {
      accessToken = refreshData.access_token;
      refreshToken = refreshData.refresh_token || refreshToken;
      const authUser = await getSupabaseUser(accessToken);
      user.accessToken = accessToken;
      user.refreshToken = refreshToken;
      user.expiresAt = refreshData.expires_at ? Number(refreshData.expires_at) * 1000 : Date.now() + (Number(refreshData.expires_in || 3600) * 1000);
      user.supabaseUserId = authUser.id;
      setSession(user);
      return { accessToken, authUser };
    }
  }

  throw new Error("Your Supabase session is invalid or expired. Sign out and sign in again.");
}
function logout() {
  const user = session();
  if (user?.accessToken) {
    fetch(`${supabaseUrl}/auth/v1/logout`, {
      method: "POST",
      headers: {
        "apikey": supabaseKey,
        "Authorization": `Bearer ${user.accessToken}`
      }
    }).catch(() => {});
  }
  localStorage.removeItem("dcms-session");
  navigate("/choose-role");
}

function navigate(path) {
  history.pushState({}, "", path);
  render();
  window.scrollTo(0, 0);
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (char) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[char]));
}

function routePath() {
  return window.location.pathname.replace(/\/+$/, "") || "/";
}

function statusChip(status) {
  return `<span class="status-chip status-${status.toLowerCase().replaceAll(" ", "-")}">${escapeHtml(status)}</span>`;
}

function icon(name) {
  const icons = { home: "⌂", cases: "▣", hearings: "◷", documents: "▤", profile: "○", users: "♙", reports: "▥", settings: "⚙", verify: "✓", plus: "+", bell: "♢", logout: "↪" };
  return `<span class="nav-icon">${icons[name] || "•"}</span>`;
}

function guard(role) {
  const user = session();
  if (!user || user.role !== role) {
    navigate(`/${role}/login`);
    return false;
  }
  return true;
}

function splashScreen() {
  app.innerHTML = `<section class="splash"><div class="brand-mark">DCMS</div><div class="splash-title">Digital Case<br/>Management</div><div class="loading-line"></div></section>`;
  setTimeout(() => navigate("/choose-role"), 2000);
}

function roleScreen() {
  app.innerHTML = `
    <section class="auth-shell role-shell">
      <div class="auth-panel">
        <div class="accent-rule"></div>
        <h1>Choose your role</h1>
        <p class="subtitle">Select how you want to continue</p>
        <div class="role-grid">
          ${roleCard("C", "Client", "Track cases and court hearings", "/client/login")}
          ${roleCard("A", "Advocate", "Manage cases and client documents", "/advocate/login")}
          ${roleCard("M", "Admin", "Manage users and case records", "/admin/login")}
        </div>
      </div>
    </section>`;
  document.querySelectorAll("[data-link]").forEach((el) => el.addEventListener("click", () => navigate(el.dataset.link)));
}

function roleCard(initial, title, description, path) {
  return `<button class="role-card" data-link="${path}" type="button"><span class="role-icon">${initial}</span><span class="role-copy"><strong>${title}</strong><span>${description}</span></span><span class="chevron">›</span></button>`;
}

function loginScreen(role) {
  const name = roleNames[role];
  const registrationSuccess = sessionStorage.getItem("dcms-registration-success");
  if (registrationSuccess) sessionStorage.removeItem("dcms-registration-success");
  app.innerHTML = `
    <section class="auth-shell">
      <div class="login-card">
        <button class="back-button" type="button" data-link="/choose-role">← Back</button>
        <h1>Welcome back</h1>
        <p class="subtitle">Signing in as ${name}</p>
        ${registrationSuccess ? `<p class="success-message" role="status">${escapeHtml(registrationSuccess)}</p>` : ""}
        <form id="login-form" novalidate>
          <label class="field">Email address<input id="email" type="email" autocomplete="email" placeholder="name@example.com" required></label>
          <label class="field">Password<input id="password" type="password" autocomplete="current-password" placeholder="Enter your password" required></label>
          <p class="error-message" id="error"></p>
          <div class="login-actions"><button class="primary-button" type="submit">Sign in</button>${role !== "admin" ? `<button class="secondary-button" type="button" data-link="/${role}/register">Create account</button>` : ""}</div>
        </form>
      </div>
    </section>`;
  bindDataLinks();
  document.querySelector("#login-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const email = document.querySelector("#email").value.trim().toLowerCase();
    const password = document.querySelector("#password").value;
    const button = event.submitter;
    if (!email || !password) return showError("Enter your email and password.");
    button.disabled = true;
    button.textContent = "Signing in...";
    (async () => {
      let user = null;
      if (role === "admin") {
        user = store.users.find((item) => item.email.toLowerCase() === email && item.password === password && item.role === role);
      } else {
        try {
          const auth = await supabaseAuth("token?grant_type=password", { email, password });
          const metadata = auth.user?.user_metadata || {};
          if (metadata.role && metadata.role !== role) {
            throw new Error("This account belongs to a different role.");
          }
          const localUser = store.users.find((item) => item.email.toLowerCase() === email && item.role === role);
          user = {
            id: localUser?.id || `supabase-${email}`,
            name: metadata.name || email.split("@")[0],
            email,
            role,
            phone: metadata.phone || "",
            enrolment: metadata.enrolment || "",
            approved: metadata.approved !== false,
            blocked: false,
            accessToken: auth.access_token || "",
            refreshToken: auth.refresh_token || "",
            expiresAt: auth.expires_at ? Number(auth.expires_at) * 1000 : Date.now() + (Number(auth.expires_in || 3600) * 1000),
            supabaseUserId: auth.user?.id || ""
          };
        } catch (authError) {
          user = store.users.find((item) =>
            item.email.toLowerCase() === email &&
            item.password === password &&
            item.role === role
          );
          if (!user) {
            button.disabled = false;
            button.textContent = "Sign in";
            showError(authError.message || "Invalid email or password.");
            return;
          }
        }
      }
      if (!user) {
        button.disabled = false;
        button.textContent = "Sign in";
        showError("Invalid email or password for this role.");
        return;
      }
      if (user.blocked) {
        button.disabled = false;
        button.textContent = "Sign in";
        showError("This account has been blocked.");
        return;
      }
      if (role === "advocate" && user.approved === false) {
        setSession(user);
        navigate("/advocate/approval-pending");
        return;
      }
      setSession(user);
      navigate(role === "client" ? "/client/home" : role === "advocate" ? "/advocate/dashboard" : "/admin/dashboard");
    })();
  });
}

function showError(message) {
  const error = document.querySelector("#error");
  if (error) error.textContent = message;
}

const activeSignupRequests = new Set();

function registerScreen(role) {
  app.innerHTML = `
    <section class="auth-shell">
      <div class="login-card">
        <button class="back-button" type="button" data-link="/${role}/login">← Back</button>
        <h1>Create ${roleNames[role].toLowerCase()} account</h1>
        <p class="subtitle">Enter your account details</p>
        <form id="register-form" novalidate>
          <label class="field">Full name<input id="full-name" required></label>
          <label class="field">Email address<input id="email" type="email" required></label>
          ${role === "advocate" ? `<label class="field">Enrolment number<input id="enrolment" required></label>` : ""}
          <label class="field">Phone number<input id="phone" type="tel" required></label>
          <label class="field">Password<input id="password" type="password" minlength="6" required></label>
          <p class="error-message" id="error"></p>
          <button class="primary-button" type="submit">Register</button>
        </form>
      </div>
    </section>`;
  bindDataLinks();
    document.querySelector("#register-form").addEventListener("submit", (event) => {
    event.preventDefault();
    if (activeSignupRequests.has(role)) return;
    const name = document.querySelector("#full-name").value.trim();
    const email = document.querySelector("#email").value.trim().toLowerCase();
    const password = document.querySelector("#password").value;
    const phone = document.querySelector("#phone").value.trim();
    if (!name || !email.includes("@") || password.length < 6 || !phone) return showError("Complete all fields and use a password of at least 6 characters.");
    if (store.users.some((user) => user.email.toLowerCase() === email)) return showError("An account already exists with this email.");
    const enrolment = role === "advocate" ? document.querySelector("#enrolment").value.trim() : "";
    if (role === "advocate" && !enrolment) return showError("Enter your enrolment number.");
    const button = event.submitter;
    activeSignupRequests.add(role);
    button.disabled = true;
    button.textContent = "Creating account...";
    (async () => {
      try {
        const auth = await signUpWithSupabase({ name, email, password, role, phone, enrolment });
        const newUser = {
          id: auth.user?.id || `u${Date.now()}`,
          name,
          email,
          password,
          role,
          phone,
          enrolment: enrolment || undefined,
          blocked: false,
          approved: role !== "advocate"
        };
        store.users.push(newUser);
        saveStore();
        const successMessage = auth.session
          ? "Account created successfully. Please sign in."
          : "Account created successfully. Confirm the email, then sign in.";
        sessionStorage.setItem("dcms-registration-success", successMessage);
        navigate(`/${role}/login`);
      } catch (error) {
        button.disabled = false;
        button.textContent = "Register";
        const message = String(error.message || "").toLowerCase();
        if (error.status === 429 || message.includes("email rate limit") || message.includes("too many")) {
          showError("Email signup is temporarily rate-limited. Wait a few minutes, then try again.");
        } else if (error.code === "user_already_exists" || message.includes("already registered")) {
          showError("An account already exists with this email. Please sign in.");
        } else {
          showError(error.message);
        }
      } finally {
        activeSignupRequests.delete(role);
      }
    })();
  });
}

function bindDataLinks(root = document) {
  root.querySelectorAll("[data-link]").forEach((el) => el.addEventListener("click", (event) => {
    event.preventDefault();
    navigate(el.dataset.link);
  }));
}

function shell(role, active, title, content) {
  const navByRole = {
    client: [
      ["Home", "home", "/client/home"], ["Register Case", "plus", "/client/register-case"],
      ["My Cases", "cases", "/client/cases"], ["Hearings", "hearings", "/client/hearings"],
      ["Documents", "documents", "/client/documents"], ["Profile", "profile", "/client/profile"]
    ],
    advocate: [
      ["Dashboard", "home", "/advocate/dashboard"], ["Assigned Cases", "cases", "/advocate/cases"],
      ["Hearings", "hearings", "/advocate/hearings"], ["Clients", "users", "/advocate/clients"],
      ["Profile", "profile", "/advocate/profile"]
    ],
    admin: [
      ["Dashboard", "home", "/admin/dashboard"], ["Verify Advocates", "verify", "/admin/verify-advocates"],
      ["Verify Cases", "cases", "/admin/verify-cases"], ["Manage Users", "users", "/admin/users"],
      ["Reports", "reports", "/admin/reports"], ["Settings", "settings", "/admin/settings"]
    ]
  };
  app.innerHTML = `
    <div class="app-shell">
      <aside class="sidebar">
        <div class="brand">Digital Case<br/>Management</div>
        <nav class="nav" aria-label="${roleNames[role]} navigation">
          ${navByRole[role].map(([label, iconName, path]) => `<a class="nav-link ${active === path ? "active" : ""}" href="${path}" data-link="${path}">${icon(iconName)}<span>${label}</span></a>`).join("")}
          ${role === "admin" ? "" : `<button id="logout" type="button">${icon("logout")}<span>Logout</span></button>`}
        </nav>
      </aside>
      <main class="main">
        <header class="topbar"><h1>${escapeHtml(title)}</h1>${role === "admin" ? `<button class="icon-button" id="logout" type="button" title="Logout">${icon("logout")}</button>` : `<button class="icon-button" type="button" title="Notifications">${icon("bell")}</button>`}</header>
        ${content}
      </main>
    </div>`;
  bindDataLinks(app);
  document.querySelectorAll("#logout").forEach((button) => button.addEventListener("click", logout));
}

function clientHome() {
  const user = session();
  const cases = store.cases.filter((item) => item.clientId === user.id);
  shell("client", "/client/home", "Good morning", `
    <section class="welcome-card"><div><p>Welcome back</p><h2>${escapeHtml(user.name)}</h2></div><button class="primary-button" type="button" data-link="/client/register-case">${icon("plus")} Register a Case</button></section>
    <div class="content-grid">
      <article class="stat-card"><span>Active cases</span><strong>${cases.filter((item) => item.status !== "Closed").length}</strong></article>
      <article class="stat-card"><span>Upcoming hearings</span><strong>${store.hearings.filter((item) => cases.some((caseItem) => caseItem.id === item.caseId)).length}</strong></article>
      <article class="stat-card"><span>Closed cases</span><strong>${cases.filter((item) => item.status === "Closed").length}</strong></article>
    </div>
    <section class="section-card"><h2>Recent cases</h2><div class="case-list">${cases.length ? cases.slice(0, 4).map((item) => caseCard(item)).join("") : emptyState("No cases yet", "Register your first case to begin.")}</div></section>
  `);
}

function registerCaseScreen() {
  if (!guard("client")) return;
  shell("client", "/client/register-case", "Register Case", `
    <section class="section-card form-card">
      <form id="case-form" novalidate>
        <label class="field">Case title<input id="case-title" required placeholder="Enter case title"></label>
        <div class="field-grid"><label class="field">Category<select id="case-category"><option>Criminal</option><option>Civil</option><option>Property</option><option>Family</option></select></label><label class="field">Court<input id="case-court" required placeholder="Court name"></label></div>
        <label class="field">Description<textarea id="case-description" required placeholder="Describe your case"></textarea></label>
        <p class="error-message" id="error"></p><button class="primary-button" type="submit">Submit case</button>
      </form>
    </section>
  `);
  document.querySelector("#case-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const title = document.querySelector("#case-title").value.trim();
    const court = document.querySelector("#case-court").value.trim();
    const description = document.querySelector("#case-description").value.trim();
    if (!title || !court || !description) return showError("Complete all required case details.");
    const newCase = {
      id: `C${String(store.cases.length + 1).padStart(3, "0")}`, title, court,
      category: document.querySelector("#case-category").value, description,
      status: "Submitted", clientId: session().id, advocateId: null,
      history: [{ status: "Submitted", date: new Date().toISOString().slice(0, 10), note: "Case submitted by client" }]
    };
    store.cases.unshift(newCase);
    store.notifications.push({ id: `N${Date.now()}`, role: "admin", message: `New case ${newCase.id} submitted`, caseId: newCase.id });
    saveStore();
    navigate(`/client/cases/${newCase.id}`);
  });
}

function caseCard(item) {
  return `<article class="case-card" data-link="/${session().role}/cases/${item.id}" role="button"><div><strong>${escapeHtml(item.title)}</strong><br><span class="muted">${escapeHtml(item.category)} · ${escapeHtml(item.court)}</span></div><div class="case-card-end">${statusChip(item.status)}<span class="chevron">›</span></div></article>`;
}

function myCasesScreen() {
  if (!guard("client")) return;
  const path = routePath();
  const caseId = path.match(/^\/client\/cases\/([^/]+)$/)?.[1];
  if (caseId) return caseDetailsScreen(caseId);
  shell("client", "/client/cases", "My Cases", `
    <div class="search-row"><input id="case-search" type="search" placeholder="Search cases"><button class="filter-button" type="button">Filters</button></div>
    <div class="tab-row" id="case-tabs"><button class="tab active" data-status="All" type="button">All</button><button class="tab" data-status="Pending" type="button">Pending</button><button class="tab" data-status="Active" type="button">Active</button><button class="tab" data-status="Closed" type="button">Closed</button></div>
    <section class="section-card"><div class="case-list" id="case-list">${store.cases.filter((item) => item.clientId === session().id).map(caseCard).join("") || emptyState("No cases found", "Try a different search or filter.")}</div></section>
  `);
  bindDataLinks(app);
  const search = document.querySelector("#case-search");
  function filterCases(status = "All") {
    const query = search.value.trim().toLowerCase();
    const items = store.cases.filter((item) => item.clientId === session().id).filter((item) => {
      const matchQuery = `${item.title} ${item.category} ${item.court}`.toLowerCase().includes(query);
      const matchStatus = status === "All" || (status === "Closed" && item.status === "Closed") || (status === "Pending" && ["Submitted", "Verified", "Rejected"].includes(item.status)) || (status === "Active" && ["Assigned", "In Hearing", "Adjourned"].includes(item.status));
      return matchQuery && matchStatus;
    });
    document.querySelector("#case-list").innerHTML = items.map(caseCard).join("") || emptyState("No cases found", "Try a different search or filter.");
    bindDataLinks(app);
  }
  search.addEventListener("input", () => filterCases(document.querySelector(".tab.active").dataset.status));
  document.querySelectorAll(".tab").forEach((tab) => tab.addEventListener("click", () => {
    document.querySelectorAll(".tab").forEach((item) => item.classList.remove("active"));
    tab.classList.add("active");
    filterCases(tab.dataset.status);
  }));
}

function caseDetailsScreen(caseId) {
  const item = store.cases.find((entry) => entry.id === caseId);
  if (!item) return shell(session().role, `/${session().role}/cases`, "Case Not Found", emptyState("Case not found", "It may have been removed."));
  const role = session().role;
  if (!guard(role)) return;
  const allowed = role === "admin" || (role === "client" && item.clientId === session().id) || (role === "advocate" && item.advocateId === session().id);
  if (!allowed) return shell(role, `/${role}/cases`, "Access Restricted", emptyState("Access restricted", "You cannot view this case."));
  const backPath = role === "client" ? "/client/cases" : role === "advocate" ? "/advocate/cases" : "/admin/verify-cases";
  const advocate = store.users.find((entry) => entry.id === item.advocateId);
  const caseHearings = store.hearings.filter((entry) => entry.caseId === item.id);
  const timelineStatus = item.status === "Closed" ? 5 : item.status === "In Hearing" ? 4 : item.status === "Assigned" ? 3 : item.status === "Verified" ? 2 : 1;
  const flowLabels = ["Submitted", "Verified", "Assigned", "In Hearing", "Closed"];
  shell(role, backPath, "Case Details", `
    <div class="case-details-toolbar">
      <button class="back-button" type="button" data-link="${backPath}">← Back</button>
      ${statusChip(item.status)}
    </div>
    <section class="section-card case-summary-card">
      <p class="eyebrow">Property</p>
      <div class="detail-heading"><h2>${escapeHtml(item.title)}</h2></div>
      <dl class="case-meta-grid">
        <div><dt>Type</dt><dd>${escapeHtml(item.category)}</dd></div>
        <div><dt>Court</dt><dd>${escapeHtml(item.court)}</dd></div>
      </dl>
    </section>
    <section class="section-card status-timeline-card">
      <h2>Case Status Timeline</h2>
      <div class="status-timeline">
        ${flowLabels.map((label, index) => {
          const step = index + 1;
          const state = step < timelineStatus ? "done" : step === timelineStatus ? "current" : "";
          const historyEntry = item.history.find((entry) => entry.status === label);
          return `<article class="status-timeline-item ${state}">
            <span class="status-timeline-dot">${step < timelineStatus ? "✓" : step === timelineStatus ? "•" : ""}</span>
            <div><strong>${label}</strong><small>${historyEntry?.date ? escapeHtml(historyEntry.date) : "Pending final order"}</small></div>
          </article>`;
        }).join("")}
      </div>
    </section>
    ${advocate ? `<section class="section-card advocate-card"><h2>Assigned Advocate</h2><div class="person-row"><span class="person-avatar">A</span><div><strong>${escapeHtml(advocate.name)}</strong><small>${escapeHtml(advocate.enrolment || "Property & Civil Litigation")}</small></div></div></section>` : ""}
    ${caseHearings.length ? `<section class="section-card hearing-history-card"><h2>Hearing History</h2><div class="hearing-history-list">${caseHearings.slice(0, 3).map((hearing) => `<article class="hearing-history-item"><div><strong>${escapeHtml(item.title)}</strong><span>📍 ${escapeHtml(hearing.courtroom || "Courtroom")}</span><span>⏱ ${escapeHtml(hearing.date)} · ${escapeHtml(hearing.time)}</span></div><span class="status-chip status-in-hearing">In Hearing</span></article>`).join("")}</div></section>` : ""}
    ${role === "advocate" ? advocateCaseActions(item) : ""}
  `);
  if (role === "advocate") {
    document.querySelector("#status-update")?.addEventListener("submit", (event) => {
      event.preventDefault();
      const status = document.querySelector("#new-status").value;
      const note = document.querySelector("#status-note").value.trim();
      if (!note) return showError("Add a note before updating the status.");
      item.status = status;
      item.history.push({ status, date: new Date().toISOString().slice(0, 10), note });
      const client = store.users.find((user) => user.id === item.clientId);
      ["client", "advocate"].forEach((recipient) => {
        store.notifications.push({ id: `N${Date.now()}${recipient}`, role: recipient, message: `${item.id} status changed to ${status}`, caseId: item.id });
      });
      saveStore();
      navigate(`/advocate/cases/${item.id}`);
    });
  }
}

function advocateCaseActions(item) {
  return `<section class="section-card"><h2>Update case</h2><form id="status-update" novalidate><div class="field-grid"><label class="field">Status<select id="new-status">${["Submitted","Verified","Assigned","In Hearing","Closed","Rejected","Adjourned"].map((status) => `<option ${status === item.status ? "selected" : ""}>${status}</option>`).join("")}</select></label><label class="field">Notes<input id="status-note" placeholder="Update note" required></label></div><p class="error-message" id="error"></p><button class="primary-button" type="submit">Update status</button></form></section>`;
}

function hearingsScreen(role) {
  if (!guard(role)) return;
  const path = routePath();
  if (role === "advocate" && path.startsWith("/advocate/cases/")) return caseDetailsScreen(path.split("/").pop());
  const userCases = store.cases.filter((item) => role === "client" ? item.clientId === session().id : role === "advocate" ? item.advocateId === session().id : true);
  const localItems = store.hearings.filter((item) => userCases.some((caseItem) => caseItem.id === item.caseId));

  if (role === "client") {
    const hearingCards = localItems.map((item) => {
      const caseItem = store.cases.find((entry) => entry.id === item.caseId);
      return `<article class="mobile-hearing-card">
        <div class="mobile-hearing-heading"><div><strong>${escapeHtml(caseItem?.title || item.caseId)}</strong><small>${escapeHtml(caseItem?.court || "District Court")}</small></div><span class="status-chip status-in-hearing">Upcoming</span></div>
        <div class="mobile-hearing-meta"><span>▣ ${escapeHtml(item.date)}</span><span>◷ ${escapeHtml(item.time)}</span></div>
        <div class="mobile-hearing-meta"><span>⌖ ${escapeHtml(item.courtroom)}</span></div>
        <p>${escapeHtml(item.notes || "Please attend the hearing on time.")}</p>
        <button class="mobile-hearing-action" type="button" data-link="/client/cases/${item.caseId}">View case <span>›</span></button>
      </article>`;
    }).join("");
    shell("client", "/client/hearings", "Hearings", `
      <div class="mobile-page-tabs"><button class="active" type="button">Upcoming</button><button type="button">Past</button></div>
      <div class="mobile-hearing-list">${hearingCards || emptyState("No hearings scheduled", "Upcoming hearings will appear here.")}</div>
    `);
    return;
  }

  const addForm = role === "advocate" ? `
    <section class="section-card"><h2>Schedule hearing</h2><form id="hearing-form" novalidate>
      <div class="field-grid"><label class="field">Case<select id="hearing-case">${userCases.map((item) => `<option value="${item.id}">${escapeHtml(item.title)}</option>`).join("")}</select></label><label class="field">Date<input id="hearing-date" type="date" required></label></div>
      <div class="field-grid"><label class="field">Time<input id="hearing-time" type="time" required></label><label class="field">Courtroom<input id="hearing-room" required></label></div>
      <p class="error-message" id="error"></p><button class="primary-button" type="submit">Add hearing</button>
    </form></section>` : "";

  function formatDateKey(year, monthIndex, day) {
    return `${year}-${String(monthIndex + 1).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
  }

  function hearingsForDate(date) {
    const merged = [...localItems, ...(hearingsCalendarState.fetchedByDate.get(date) || [])];
    const unique = new Map();
    merged.filter((item) => item.date === date).forEach((item) => unique.set(item.id || `${item.caseId}-${item.date}-${item.time}`, item));
    return [...unique.values()];
  }

  function updateSelectedHearings() {
    const list = document.querySelector("#selected-hearings");
    if (!list) return;
    const items = hearingsForDate(hearingsCalendarState.selectedDate);
    list.innerHTML = items.length
      ? items.map((item) => hearingCard(item)).join("")
      : emptyState("No hearings scheduled", "There are no hearings for the selected date.");
  }

  async function fetchHearingsForDate(date) {
    if (hearingsCalendarState.fetchedByDate.has(date)) {
      updateSelectedHearings();
      return;
    }
    try {
      const response = await fetch(`${supabaseUrl}/rest/v1/hearings?select=*&date=eq.${encodeURIComponent(date)}&order=date.asc`, {
        headers: {
          "apikey": supabaseKey,
          "Authorization": `Bearer ${supabaseKey}`
        }
      });
      if (!response.ok) throw new Error("Supabase hearings unavailable.");
      const rows = await response.json();
      const normalized = rows.map((row) => ({
        id: row.id || row.hearing_id || `supabase-${row.case_id || row.caseId}-${date}`,
        caseId: row.case_id || row.caseId || row.caseid,
        date: row.date || row.hearing_date || date,
        time: row.time || row.hearing_time || "",
        courtroom: row.courtroom || row.court_room || "",
        notes: row.notes || ""
      })).filter((item) => userCases.some((caseItem) => caseItem.id === item.caseId));
      hearingsCalendarState.fetchedByDate.set(date, normalized);
    } catch (error) {
      hearingsCalendarState.fetchedByDate.set(date, []);
    }
    updateSelectedHearings();
  }

  function renderCalendar() {
    const { year, month, selectedDate } = hearingsCalendarState;
    const monthName = new Intl.DateTimeFormat("en-US", { month: "long", year: "numeric" }).format(new Date(year, month, 1));
    const firstWeekday = (new Date(year, month, 1).getDay() + 6) % 7;
    const dayCount = new Date(year, month + 1, 0).getDate();
    const monthItems = [...localItems];
    hearingsCalendarState.fetchedByDate.forEach((items) => monthItems.push(...items));
    const hearingDates = new Set(monthItems.map((item) => item.date));
    const days = [];
    for (let i = 0; i < firstWeekday; i++) days.push(`<span aria-hidden="true"></span>`);
    for (let day = 1; day <= dayCount; day++) {
      const date = formatDateKey(year, month, day);
      const classes = [hearingDates.has(date) ? "has-hearing" : "", selectedDate === date ? "selected" : ""].filter(Boolean).join(" ");
      days.push(`<button class="${classes}" type="button" data-calendar-date="${date}" aria-pressed="${selectedDate === date}" aria-label="${date}">${day}</button>`);
    }
    shell(role, `/${role}/hearings`, "Hearings", `
      ${addForm}
      <section class="section-card">
        <div class="calendar-head">
          <button id="previous-month" type="button" aria-label="Previous month">‹</button>
          <h2>${monthName}</h2>
          <button id="next-month" type="button" aria-label="Next month">›</button>
        </div>
        <div class="calendar" role="grid" aria-label="${monthName}">
          ${["Mo","Tu","We","Th","Fr","Sa","Su"].map((day) => `<span class="calendar-day-name" role="columnheader">${day}</span>`).join("")}
          ${days.join("")}
        </div>
      </section>
      <section class="section-card"><h2>Hearings for selected date</h2><div class="data-list" id="selected-hearings"></div></section>
    `);
    document.querySelector("#previous-month").addEventListener("click", () => {
      const date = new Date(year, month - 1, 1);
      hearingsCalendarState.year = date.getFullYear();
      hearingsCalendarState.month = date.getMonth();
      hearingsCalendarState.selectedDate = formatDateKey(date.getFullYear(), date.getMonth(), 1);
      renderCalendar();
    });
    document.querySelector("#next-month").addEventListener("click", () => {
      const date = new Date(year, month + 1, 1);
      hearingsCalendarState.year = date.getFullYear();
      hearingsCalendarState.month = date.getMonth();
      hearingsCalendarState.selectedDate = formatDateKey(date.getFullYear(), date.getMonth(), 1);
      renderCalendar();
    });
    document.querySelectorAll("[data-calendar-date]").forEach((button) => {
      button.addEventListener("click", () => {
        const date = button.dataset.calendarDate;
        hearingsCalendarState.selectedDate = date;
        document.querySelectorAll("[data-calendar-date]").forEach((item) => {
          item.classList.toggle("selected", item.dataset.calendarDate === date);
          item.setAttribute("aria-pressed", item.dataset.calendarDate === date ? "true" : "false");
        });
        updateSelectedHearings();
        fetchHearingsForDate(date);
      });
    });
    document.querySelector("#hearing-form")?.addEventListener("submit", (event) => {
      event.preventDefault();
      const date = document.querySelector("#hearing-date").value;
      const time = document.querySelector("#hearing-time").value;
      const room = document.querySelector("#hearing-room").value.trim();
      if (!date || !time || !room) return showError("Complete the hearing date, time and courtroom.");
      const caseId = document.querySelector("#hearing-case").value;
      const newHearing = { id: `H${Date.now()}`, caseId, date, time: formatTime(time), courtroom: room, notes: "Added by advocate." };
      store.hearings.push(newHearing);
      const caseItem = store.cases.find((item) => item.id === caseId);
      if (caseItem) {
        caseItem.status = "In Hearing";
        caseItem.history.push({ status: "In Hearing", date: new Date().toISOString().slice(0, 10), note: "Hearing scheduled" });
        store.notifications.push({ id: `N${Date.now()}`, role: "client", message: `A hearing was scheduled for ${caseId}`, caseId });
      }
      saveStore();
      navigate(`/${role}/hearings`);
    });
    updateSelectedHearings();
    fetchHearingsForDate(selectedDate);
  }

  renderCalendar();
}

function formatTime(value) {
  const [hours, minutes] = value.split(":").map(Number);
  const suffix = hours >= 12 ? "PM" : "AM";
  return `${hours % 12 || 12}:${String(minutes).padStart(2, "0")} ${suffix}`;
}

function hearingCard(item) {
  const caseItem = store.cases.find((entry) => entry.id === item.caseId);
  return `<article class="data-card"><div><strong>${escapeHtml(caseItem?.title || item.caseId)}</strong><span>${escapeHtml(item.date)} · ${escapeHtml(item.time)} · ${escapeHtml(item.courtroom)}</span></div><button class="secondary-button small-button" type="button" data-link="/${session().role}/cases/${item.caseId}">View case</button></article>`;
}

function formatFileSize(bytes) {
  if (!Number.isFinite(bytes) || bytes <= 0) return "0 KB";
  if (bytes >= 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${Math.max(1, Math.round(bytes / 1024))} KB`;
}

function bindDocumentOpenButtons() {
  document.querySelectorAll(".document-open").forEach((button) => {
    button.addEventListener("click", async () => {
      const filePath = button.dataset.filePath || "";
      if (!filePath) {
        showError("This document is not linked to a Supabase Storage file.");
        return;
      }
      const user = session();
      let authSession;
      try {
        authSession = await ensureSupabaseSession();
      } catch (error) {
        showError(error.message);
        return;
      }
      const response = await fetch(`${supabaseUrl}/storage/v1/object/sign/documents`, {
        method: "POST",
        headers: {
          "apikey": supabaseKey,
          "Authorization": `Bearer ${authSession.accessToken}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ expiresIn: 3600, paths: [filePath] })
      });
      const data = await response.json().catch(() => ({}));
      const signedUrl = Array.isArray(data) ? data[0]?.signedURL : data.signedURL;
      if (!response.ok || !signedUrl) {
        showError(data.message || "Could not create a secure download link.");
        return;
      }
      window.open(signedUrl.startsWith("http") ? signedUrl : `${supabaseUrl}${signedUrl}`, "_blank", "noopener,noreferrer");
    });
  });
}

function documentsScreen() {
  if (!guard("client")) return;
  const user = session();
  const caseIds = store.cases.filter((item) => item.clientId === user.id).map((item) => item.id);
  let docs = store.documents.filter((item) => caseIds.includes(item.caseId) && (item.uploadedBy === user.id || item.uploadedBy === user.supabaseUserId));
  shell("client", "/client/documents", "Documents", `
    <section class="section-card document-upload-card"><h2>Upload document</h2><form id="document-form" novalidate><div class="field-grid"><label class="field">File<input id="document-file" type="file" accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png" required></label><label class="field">Case<select id="document-case">${store.cases.filter((item) => item.clientId === user.id).map((item) => `<option value="${item.id}">${escapeHtml(item.title)}</option>`).join("")}</select></label></div><p class="error-message" id="error"></p><p class="success-message" id="document-success" role="status"></p><button class="primary-button" type="submit">Upload</button></form></section>
    <section class="section-card document-list-card"><h2>My Documents</h2><div class="data-list" id="my-documents">${docs.length ? docs.map(documentCard).join("") : emptyState("No documents uploaded", "Upload a document for a case.")}</div></section>
    <button class="mobile-upload-button" type="button" id="mobile-document-upload" aria-label="Upload document">⇧ <span>Upload</span></button>
  `);
  bindDocumentOpenButtons();
  document.querySelector("#mobile-document-upload")?.addEventListener("click", () => {
    document.querySelector(".document-upload-card")?.classList.toggle("mobile-visible");
  });

  function renderDocuments() {
    const list = document.querySelector("#my-documents");
    if (!list) return;
    list.innerHTML = docs.length ? docs.map(documentCard).join("") : emptyState("No documents uploaded", "Upload a document for a case.");
    bindDocumentOpenButtons();
  }

  async function fetchSupabaseDocuments() {
    try {
      const authSession = await ensureSupabaseSession();
      const response = await fetch(`${supabaseUrl}/rest/v1/documents?select=*`, {
        headers: {
          "apikey": supabaseKey,
          "Authorization": `Bearer ${authSession.accessToken}`
        }
      });
      if (!response.ok) return;
      const rows = await response.json();
      const remoteDocs = rows.filter((row) => {
        const owner = row.uploaded_by || row.uploadedBy || row.user_id || row.userid;
        const caseId = row.case_id || row.caseId;
        return (!owner || owner === authSession.authUser.id) && (!caseId || caseIds.includes(caseId));
      }).map((row) => ({
        id: row.id || row.document_id,
        name: row.file_name || row.name,
        caseId: row.case_id || row.caseId,
        size: row.size || formatFileSize(row.file_size),
        uploadedBy: row.uploaded_by || row.uploadedBy || row.user_id || authSession.authUser.id,
        filePath: row.file_path || row.path || ""
      }));
      const byId = new Map(docs.map((item) => [item.id, item]));
      remoteDocs.forEach((item) => byId.set(item.id, item));
      docs = [...byId.values()];
      renderDocuments();
    } catch (error) {
      // Keep local documents visible when remote session or table access is unavailable.
    }
  }

  document.querySelector("#document-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const file = document.querySelector("#document-file").files[0];
    if (!file) return showError("Choose a file to upload.");
    const success = document.querySelector("#document-success");
    if (success) success.textContent = "";

    const allowedTypes = ["application/pdf", "image/jpeg", "image/png"];
    const allowedExtension = /\.(pdf|jpe?g|png)$/i.test(file.name);
    if (!allowedTypes.includes(file.type) || !allowedExtension) {
      return showError("Only PDF, JPG and PNG files are allowed.");
    }
    if (file.size > 10 * 1024 * 1024) {
      return showError("File size must be 10 MB or less.");
    }
    const caseId = document.querySelector("#document-case").value;
    const safeName = file.name.replace(/[^a-zA-Z0-9._-]/g, "_");
    const button = event.submitter;
    button.disabled = true;
    button.textContent = "Uploading...";

    try {
      const authSession = await ensureSupabaseSession();
      const accessToken = authSession.accessToken;
      const authUserId = authSession.authUser.id;
      if (!authUserId) throw new Error("Could not verify the logged-in Supabase user.");
      const filePath = `${authUserId}/${caseId}/${Date.now()}-${safeName}`;

      const uploadResponse = await fetch(`${supabaseUrl}/storage/v1/object/documents/${filePath}`, {
        method: "POST",
        headers: {
          "apikey": supabaseKey,
          "Authorization": `Bearer ${accessToken}`,
          "Content-Type": file.type,
          "x-upsert": "false"
        },
        body: file
      });
      const uploadData = await uploadResponse.json().catch(() => ({}));
      if (!uploadResponse.ok) {
        if (uploadResponse.status === 404 || String(uploadData.message || "").toLowerCase().includes("bucket")) {
          throw new Error("Supabase Storage bucket \"documents\" is missing. An administrator must create it and configure upload policies.");
        }
        if (uploadResponse.status === 403) {
          throw new Error("Upload denied by Supabase Storage policy. Sign in again or contact an administrator.");
        }
        throw new Error(uploadData.message || "The file could not be uploaded.");
      }

      const documentRecord = {
        file_name: file.name,
        case_id: caseId,
        uploaded_by: authUserId,
        file_path: filePath,
        mime_type: file.type,
        file_size: file.size
      };
      const databaseResponse = await fetch(`${supabaseUrl}/rest/v1/documents`, {
        method: "POST",
        headers: {
          "apikey": supabaseKey,
          "Authorization": `Bearer ${accessToken}`,
          "Content-Type": "application/json",
          "Prefer": "return=representation"
        },
        body: JSON.stringify(documentRecord)
      });
      const databaseData = await databaseResponse.json().catch(() => ({}));
      if (!databaseResponse.ok) {
        await fetch(`${supabaseUrl}/storage/v1/object/documents/${filePath}`, {
          method: "DELETE",
          headers: {
            "apikey": supabaseKey,
            "Authorization": `Bearer ${accessToken}`
          }
        }).catch(() => {});
        if (databaseResponse.status === 404) {
          throw new Error("Supabase database table \"documents\" is missing. An administrator must create it and configure RLS.");
        }
        if (databaseResponse.status === 403 || databaseResponse.status === 401 ||
          String(databaseData.message || "").toLowerCase().includes("permission denied")) {
          throw new Error("Document database access denied. Ensure Supabase grants and RLS policies for authenticated users are applied.");
        }
        throw new Error(databaseData.message || "The upload completed, but document details could not be saved.");
      }

      const saved = Array.isArray(databaseData) ? databaseData[0] : databaseData;
      const newDocument = {
        id: saved?.id || `D${Date.now()}`,
        name: saved?.file_name || saved?.name || file.name,
        caseId,
        size: formatFileSize(file.size),
        uploadedBy: authUserId,
        filePath
      };
      docs.unshift(newDocument);
      store.documents.unshift({ id: newDocument.id, name: file.name, caseId, size: newDocument.size, uploadedBy: authUserId, filePath });
      saveStore();
      renderDocuments();
      if (success) success.textContent = "Document uploaded successfully.";
      document.querySelector("#document-file").value = "";
    } catch (error) {
      showError(error.message);
    } finally {
      button.disabled = false;
      button.textContent = "Upload";
    }
  });
  fetchSupabaseDocuments();
}

function documentCard(item) {
  const isPdf = /\.pdf$/i.test(item.name);
  const caseItem = store.cases.find((entry) => entry.id === item.caseId);
  return `<article class="document-card">
    <span class="document-file-icon ${isPdf ? "pdf" : "word"}">${isPdf ? "PDF" : "DOC"}</span>
    <div class="document-card-copy"><strong>${escapeHtml(item.name)}</strong><small>${escapeHtml(caseItem?.title || item.caseId)} · ${escapeHtml(item.size)}</small></div>
    <button class="document-open" type="button" title="Open document" aria-label="Open ${escapeHtml(item.name)}" data-document-id="${escapeHtml(item.id)}" data-file-path="${escapeHtml(item.filePath || "")}">●</button>
  </article>`;
}

function clientProfile() {
  if (!guard("client")) return;
  profileScreen("client");
}

function profileScreen(role) {
  const user = session();
  const extra = role === "advocate" ? `<label class="field">Enrolment number<input id="profile-enrolment" value="${escapeHtml(user.enrolment || "")}" readonly></label>` : "";
  shell(role, `/${role}/profile`, "Profile", `
    <section class="section-card profile-card"><h2>Account details</h2><form id="profile-form" novalidate><label class="field">Full name<input id="profile-name" value="${escapeHtml(user.name)}" required></label><label class="field">Email address<input id="profile-email" type="email" value="${escapeHtml(user.email)}" required></label><label class="field">Phone number<input id="profile-phone" value="${escapeHtml(user.phone || "")}" required></label>${extra}<p class="error-message" id="error"></p><button class="primary-button profile-save" type="submit">Save changes</button><p class="success-message" id="profile-success"></p></form></section>
    ${role !== "admin" ? `<section class="section-card settings-list"><h2>Preferences</h2><label class="toggle-row"><span><strong>Case notifications</strong><small>Receive updates when a case changes</small></span><input type="checkbox" checked></label><button class="action-row" type="button" data-link="/${role}/change-password">Change password <span>›</span></button><button class="action-row danger" type="button" id="delete-account">Delete account <span>›</span></button></section>` : ""}
  `);
  document.querySelector("#profile-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const name = document.querySelector("#profile-name").value.trim();
    const email = document.querySelector("#profile-email").value.trim();
    const phone = document.querySelector("#profile-phone").value.trim();
    if (!name || !email.includes("@") || !phone) return showError("Complete all account details.");
    Object.assign(user, { name, email, phone });
    const index = store.users.findIndex((item) => item.id === user.id);
    if (index >= 0) store.users[index] = user;
    setSession(user);
    saveStore();
    document.querySelector("#profile-success").textContent = "Profile changes saved.";
  });
  document.querySelector("#delete-account")?.addEventListener("click", () => {
    if (!confirm("Delete this account?")) return;
    store.users = store.users.filter((item) => item.id !== user.id);
    saveStore();
    logout();
  });
  document.querySelectorAll("[data-link]").forEach((el) => el.addEventListener("click", () => navigate(el.dataset.link)));
}

function advocateAssignedCases() {
  if (!guard("advocate")) return;
  const path = routePath();
  const match = path.match(/^\/advocate\/cases\/([^/]+)$/);
  if (match) return caseDetailsScreen(match[1]);
  const cases = store.cases.filter((item) => item.advocateId === session().id);
  shell("advocate", "/advocate/cases", "Assigned Cases", `<section class="section-card"><h2>Active assignments</h2><div class="case-list">${cases.length ? cases.map(caseCard).join("") : emptyState("No assigned cases", "Cases assigned by an admin will appear here.")}</div></section>`);
  bindDataLinks(app);
}

function advocateDashboard() {
  if (!guard("advocate")) return;
  const cases = store.cases.filter((item) => item.advocateId === session().id);
  shell("advocate", "/advocate/dashboard", "Advocate Dashboard", `
    <div class="content-grid"><article class="stat-card"><span>Assigned cases</span><strong>${cases.length}</strong></article><article class="stat-card"><span>Upcoming hearings</span><strong>${store.hearings.filter((item) => cases.some((caseItem) => caseItem.id === item.caseId)).length}</strong></article><article class="stat-card"><span>Closed cases</span><strong>${cases.filter((item) => item.status === "Closed").length}</strong></article></div>
    <section class="section-card"><h2>Assigned cases</h2><div class="case-list">${cases.length ? cases.slice(0, 5).map(caseCard).join("") : emptyState("No cases assigned", "Waiting for admin assignment.")}</div></section>
  `);
  bindDataLinks(app);
}

function advocateClients() {
  if (!guard("advocate")) return;
  const clientIds = [...new Set(store.cases.filter((item) => item.advocateId === session().id).map((item) => item.clientId))];
  const clients = store.users.filter((item) => item.role === "client" && clientIds.includes(item.id));
  shell("advocate", "/advocate/clients", "Clients", `<section class="section-card"><h2>My clients</h2><div class="data-list">${clients.length ? clients.map((client) => `<article class="data-card"><div><strong>${escapeHtml(client.name)}</strong><span>${escapeHtml(client.email)} · ${escapeHtml(client.phone)}</span></div><span class="status-chip status-active">Client</span></article>`).join("") : emptyState("No clients yet", "Assigned cases will list their clients.")}</div></section>`);
}

function advocateProfile() {
  if (!guard("advocate")) return;
  profileScreen("advocate");
}

function approvalPending() {
  app.innerHTML = `<section class="auth-shell"><div class="login-card"><div class="accent-rule"></div><h1>Approval pending</h1><p class="subtitle">Your advocate account is awaiting administrator verification.</p><button class="secondary-button" type="button" data-link="/advocate/login">Back to login</button></div></section>`;
  bindDataLinks(app);
}

function adminDashboard() {
  if (!guard("admin")) return;
  shell("admin", "/admin/dashboard", "Admin Dashboard", `
    <div class="content-grid"><article class="stat-card"><span>Total users</span><strong>${store.users.length}</strong></article><article class="stat-card"><span>Pending advocates</span><strong>${store.users.filter((user) => user.role === "advocate" && !user.approved).length}</strong></article><article class="stat-card"><span>Open cases</span><strong>${store.cases.filter((item) => item.status !== "Closed").length}</strong></article></div>
    <section class="section-card"><h2>Recent activity</h2><div class="data-list">${store.cases.slice(0, 5).map((item) => `<article class="data-card"><div><strong>${escapeHtml(item.title)}</strong><span>${escapeHtml(item.id)} · ${escapeHtml(item.status)}</span></div>${statusChip(item.status)}</article>`).join("")}</div></section>
  `);
}

function verifyAdvocates() {
  if (!guard("admin")) return;
  const advocates = store.users.filter((user) => user.role === "advocate");
  shell("admin", "/admin/verify-advocates", "Verify Advocates", `<section class="section-card"><h2>Advocate applications</h2><div class="data-list">${advocates.length ? advocates.map((advocate) => `<article class="data-card"><div><strong>${escapeHtml(advocate.name)}</strong><span>${escapeHtml(advocate.enrolment || "Enrolment pending")} · ${escapeHtml(advocate.email)}</span></div><button class="secondary-button small-button advocate-action" data-id="${advocate.id}" type="button">${advocate.approved === false ? "Approve" : advocate.approved ? "Approved" : "Approve"}</button></article>`).join("") : emptyState("No advocate applications", "New applications will appear here.")}</div></section>`);
  document.querySelectorAll(".advocate-action").forEach((button) => button.addEventListener("click", () => {
    const advocate = store.users.find((user) => user.id === button.dataset.id);
    advocate.approved = true;
    saveStore();
    navigate("/admin/verify-advocates");
  }));
}

function verifyCases() {
  if (!guard("admin")) return;
  const advocates = store.users.filter((user) => user.role === "advocate");
  const pending = store.cases.filter((item) => ["Submitted", "Verified"].includes(item.status));
  shell("admin", "/admin/verify-cases", "Verify Cases", `<section class="section-card"><h2>Cases for verification</h2><div class="case-list">${pending.length ? pending.map((item) => `<article class="case-card admin-case" data-id="${item.id}"><div><strong>${escapeHtml(item.title)}</strong><br><span class="muted">${escapeHtml(item.category)} · ${escapeHtml(item.court)}</span></div><div class="assign-row">${statusChip(item.status)}<select class="assign-select" data-id="${item.id}"><option value="">Assign advocate</option>${advocates.map((advocate) => `<option value="${advocate.id}">${escapeHtml(advocate.name)}</option>`).join("")}</select><button class="secondary-button small-button assign-case" data-id="${item.id}" type="button">Verify & Assign</button></div></article>`).join("") : emptyState("No cases to verify", "New submissions will appear here.")}</div></section>`);
  document.querySelectorAll(".assign-case").forEach((button) => button.addEventListener("click", () => {
    const advocateId = document.querySelector(`.assign-select[data-id="${button.dataset.id}"]`).value;
    if (!advocateId) return alert("Select an advocate first.");
    const item = store.cases.find((entry) => entry.id === button.dataset.id);
    item.status = "Assigned";
    item.advocateId = advocateId;
    item.history.push({ status: "Verified", date: new Date().toISOString().slice(0, 10), note: "Verified by admin" });
    item.history.push({ status: "Assigned", date: new Date().toISOString().slice(0, 10), note: `Assigned advocate ${store.users.find((user) => user.id === advocateId).name}` });
    store.notifications.push({ id: `N${Date.now()}c`, role: "client", message: `${item.id} was verified and assigned`, caseId: item.id });
    store.notifications.push({ id: `N${Date.now()}a`, role: "advocate", message: `${item.id} was assigned to you`, caseId: item.id });
    saveStore();
    navigate("/admin/verify-cases");
  }));
}

function manageUsers() {
  if (!guard("admin")) return;
  shell("admin", "/admin/users", "Manage Users", `<section class="section-card"><h2>All users</h2><div class="data-list">${store.users.map((user) => `<article class="data-card"><div><strong>${escapeHtml(user.name)}</strong><span>${escapeHtml(user.email)} · ${roleNames[user.role]}</span></div><button class="secondary-button small-button user-toggle" data-id="${user.id}" type="button" ${user.role === "admin" ? "disabled" : ""}>${user.blocked ? "Unblock" : "Block"}</button></article>`).join("")}</div></section>`);
  document.querySelectorAll(".user-toggle").forEach((button) => button.addEventListener("click", () => {
    const user = store.users.find((item) => item.id === button.dataset.id);
    user.blocked = !user.blocked;
    saveStore();
    navigate("/admin/users");
  }));
}

function reportsScreen() {
  if (!guard("admin")) return;
  const statusCounts = ["Submitted","Verified","Assigned","In Hearing","Closed"].map((status) => [status, store.cases.filter((item) => item.status === status).length]);
  shell("admin", "/admin/reports", "Reports", `
    <div class="report-grid"><section class="section-card"><h2>Cases by status</h2><div class="chart-bars">${statusCounts.map(([status, count]) => `<div class="chart-row"><span>${status}</span><div class="chart-track"><span style="width:${Math.max(8, count * 20)}%"></span></div><strong>${count}</strong></div>`).join("")}</div></section><section class="section-card"><h2>Case summary</h2><div class="summary-ring"><strong>${store.cases.length}</strong><span>Total cases</span></div></section></div>
    <section class="section-card"><h2>Announcements</h2><form id="announcement-form" novalidate><label class="field">Announcement<textarea id="announcement" required placeholder="Enter an announcement"></textarea></label><p class="error-message" id="error"></p><button class="primary-button" type="submit">Publish announcement</button></form></section>
  `);
  document.querySelector("#announcement-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const text = document.querySelector("#announcement").value.trim();
    if (!text) return showError("Enter an announcement.");
    store.notifications.push({ id: `N${Date.now()}`, role: "all", message: text });
    saveStore();
    navigate("/admin/reports");
  });
}

function adminSettings() {
  if (!guard("admin")) return;
  shell("admin", "/admin/settings", "Settings", `<section class="section-card settings-list"><h2>Application settings</h2><label class="toggle-row"><span><strong>Email notifications</strong><small>Notify users of case updates</small></span><input type="checkbox" checked></label><label class="toggle-row"><span><strong>Require advocate approval</strong><small>Verify all advocate registrations</small></span><input type="checkbox" checked></label><button class="action-row" type="button" data-link="/admin/change-password">Change admin password <span>›</span></button></section>`);
  bindDataLinks(app);
}

function emptyState(title, text) {
  return `<div class="empty-state"><div class="empty-icon">□</div><h3>${escapeHtml(title)}</h3><p>${escapeHtml(text)}</p></div>`;
}

function changePasswordScreen(role) {
  if (!guard(role)) return;
  shell(role, `/${role}/profile`, "Change Password", `<section class="section-card profile-card"><h2>Change password</h2><form id="password-form" novalidate><label class="field">Current password<input id="current-password" type="password" required></label><label class="field">New password<input id="new-password" type="password" minlength="6" required></label><label class="field">Confirm password<input id="confirm-password" type="password" minlength="6" required></label><p class="error-message" id="error"></p><button class="primary-button" type="submit">Update password</button></form></section>`);
  document.querySelector("#password-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const current = document.querySelector("#current-password").value;
    const next = document.querySelector("#new-password").value;
    const confirm = document.querySelector("#confirm-password").value;
    const user = session();
    if (current !== user.password) return showError("Current password is incorrect.");
    if (next.length < 6) return showError("Use at least 6 characters.");
    if (next !== confirm) return showError("Passwords do not match.");
    user.password = next;
    const index = store.users.findIndex((item) => item.id === user.id);
    if (index >= 0) store.users[index] = user;
    setSession(user);
    saveStore();
    navigate(`/${role}/profile`);
  });
}

function render() {
  const path = routePath();
  if (path === "/" || path === "/splash") return splashScreen();
  if (path === "/choose-role") return roleScreen();
  if (/^\/(client|advocate|admin)\/login$/.test(path)) return loginScreen(path.split("/")[1]);
  if (/^\/(client|advocate)\/register$/.test(path)) return registerScreen(path.split("/")[1]);
  if (path === "/advocate/approval-pending") return approvalPending();
  if (path === "/client/home") { if (guard("client")) return clientHome(); }
  if (path === "/client/register-case") return registerCaseScreen();
  if (path === "/client/cases" || path.startsWith("/client/cases/")) return myCasesScreen();
  if (path === "/client/hearings") return hearingsScreen("client");
  if (path === "/client/documents") return documentsScreen();
  if (path === "/client/profile" || path === "/client/change-password") return path.endsWith("change-password") ? changePasswordScreen("client") : clientProfile();
  if (path === "/advocate/dashboard") return advocateDashboard();
  if (path === "/advocate/cases" || path.startsWith("/advocate/cases/")) return advocateAssignedCases();
  if (path === "/advocate/hearings") return hearingsScreen("advocate");
  if (path === "/advocate/clients") return advocateClients();
  if (path === "/advocate/profile" || path === "/advocate/change-password") return path.endsWith("change-password") ? changePasswordScreen("advocate") : advocateProfile();
  if (path === "/admin/dashboard") return adminDashboard();
  if (path === "/admin/verify-advocates") return verifyAdvocates();
  if (path === "/admin/verify-cases" || path.startsWith("/admin/cases/")) {
    const caseId = path.match(/^\/admin\/cases\/([^/]+)$/)?.[1];
    return caseId ? caseDetailsScreen(caseId) : verifyCases();
  }
  if (path === "/admin/users") return manageUsers();
  if (path === "/admin/reports") return reportsScreen();
  if (path === "/admin/settings" || path === "/admin/change-password") return path.endsWith("change-password") ? changePasswordScreen("admin") : adminSettings();
  app.innerHTML = `<section class="auth-shell"><div class="login-card"><h1>Page not found</h1><p class="subtitle">This route does not exist.</p><button class="primary-button" type="button" data-link="/choose-role">Go to role selection</button></div></section>`;
  bindDataLinks(app);
}

window.addEventListener("popstate", render);
render();
