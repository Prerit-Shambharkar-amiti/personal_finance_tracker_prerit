import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useState } from "react";
import { useFinance } from "../context/FinanceContext";

const navigationItems = [
  { to: "/dashboard", label: "Dashboard", tag: "DB" },
  { to: "/transactions", label: "Transactions", tag: "TX" },
  { to: "/categories", label: "Categories", tag: "CT" },
  { to: "/budgets", label: "Budgets", tag: "BG" },
  { to: "/goals", label: "Goals", tag: "GL" },
  { to: "/reports", label: "Reports", tag: "RP" },
  { to: "/insights", label: "Insights", tag: "IN" },
  { to: "/rules", label: "Rules", tag: "RL" },
  { to: "/recurring", label: "Recurring", tag: "RC" },
  { to: "/accounts", label: "Accounts", tag: "AC" },
  { to: "/shared-accounts", label: "Shared", tag: "SH" },
  { to: "/settings", label: "Settings", tag: "ST" },
];

const routeTitles: Record<string, string> = {
  "/dashboard": "Dashboard",
  "/transactions": "Transactions",
  "/categories": "Categories",
  "/budgets": "Budgets",
  "/goals": "Savings Goals",
  "/reports": "Reports",
  "/insights": "Insights",
  "/rules": "Rules Engine",
  "/recurring": "Recurring Payments",
  "/accounts": "Accounts",
  "/shared-accounts": "Shared Accounts",
  "/settings": "Settings",
};

const routeDescriptions: Record<string, string> = {
  "/dashboard": "Overview of balances, budgets, and daily momentum",
  "/transactions": "Capture and review every incoming and outgoing entry",
  "/categories": "Organize spending groups and keep naming consistent",
  "/budgets": "Set monthly limits and monitor category performance",
  "/goals": "Track savings milestones and contribution progress",
  "/reports": "Analyze trends, category splits, and export insights",
  "/insights": "Practical nudges generated from current money patterns",
  "/rules": "Automate recurring decisions with lightweight rule logic",
  "/recurring": "Plan fixed payments, subscriptions, and upcoming bills",
  "/accounts": "Manage account balances and between-account transfers",
  "/shared-accounts": "Invite collaborators and control access visibility",
  "/settings": "Workspace preferences and integration status",
};

export default function AppShell() {
  const location = useLocation();
  const navigate = useNavigate();
  const [isCollapsed, setIsCollapsed] = useState(false);
  const { clearError, error, logout, user, theme, toggleTheme } = useFinance();
  const title = routeTitles[location.pathname] ?? "Personal Finance Tracker";
  const subtitle = routeDescriptions[location.pathname] ?? "Stay on top of budgets, goals, and cash flow.";
  const dateLabel = new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(new Date());

  const toggleSidebar = () => setIsCollapsed((value) => !value);

  const handleLogout = () => {
    logout();
    navigate("/login", { replace: true });
  };

  return (
    <div className={`app-shell ${isCollapsed ? "sidebar-collapsed" : ""}`}>
      <aside className="sidebar">
        <button className="sidebar-toggle" type="button" onClick={toggleSidebar} aria-label="Toggle navigation">
          {isCollapsed ? ">>" : "<<"}
        </button>
        <div className="brand">
          <span className="brand-badge">PF</span>
          <div>
            <p>Personal Finance</p>
            <strong>Tracker</strong>
          </div>
        </div>

        <nav className="sidebar-nav">
          {navigationItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => `nav-link${isActive ? " nav-link-active" : ""}`}
            >
              <span className="nav-link-tag" aria-hidden="true">
                {item.tag}
              </span>
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-footer">
          <p>{user?.displayName ?? "Personal workspace"}</p>
          <span>{user?.email ?? "Track budgets, spending, and goals"}</span>
        </div>
      </aside>

      <div className="app-main">
        <header className="topbar">
          <div className="topbar-context">
            <p className="eyebrow">Money Workspace</p>
            <h1>{title}</h1>
            <p className="topbar-subtitle">{subtitle}</p>
          </div>

          <div className="topbar-actions">
            <span className="topbar-date-chip">{dateLabel}</span>
            <button className="theme-button" type="button" onClick={toggleTheme}>
              {theme === "dark" ? "Light Theme" : "Dark Theme"}
            </button>
            <label className="search-wrap" aria-label="Search workspace">
              <span className="search-prefix">Find</span>
              <input
                className="search-input"
                aria-label="Search"
                placeholder="Merchant, note, category..."
                type="search"
              />
            </label>
            <NavLink to="/transactions" className="primary-button">
              Add Transaction
            </NavLink>
            <button className="ghost-button" type="button" onClick={handleLogout}>
              Logout
            </button>
            <div className="profile-chip">
              <span>{user?.displayName?.slice(0, 1).toUpperCase() ?? "U"}</span>
              <strong>{user?.displayName ?? "User"}</strong>
            </div>
          </div>
        </header>

        {error ? (
          <div className="error-banner" role="alert">
            <span>{error}</span>
            <button className="ghost-button" type="button" onClick={clearError}>
              Dismiss
            </button>
          </div>
        ) : null}

        <main className="page-content">
          <Outlet />
        </main>

        <nav className="mobile-nav">
          {navigationItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => `mobile-link${isActive ? " mobile-link-active" : ""}`}
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
      </div>
    </div>
  );
}



