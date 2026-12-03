import { BarChart3, CalendarClock, Home, LogOut, Plus, ReceiptText, Settings, ShieldCheck, Target, Wallet } from "lucide-react";
import { createContext, useCallback, useContext, useState } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useSession } from "../lib/session";
import AddExpense from "./AddExpense";
import { Logo } from "./ui";

const AddCtx = createContext(() => {});
export const useAddExpense = () => useContext(AddCtx);

const NAV = [
  { to: "/app", label: "Home", icon: Home, end: true },
  { to: "/app/transactions", label: "Spending", icon: ReceiptText },
  { to: "/app/insights", label: "Insights", icon: BarChart3 },
  { to: "/app/budgets", label: "Budgets", icon: Wallet },
  { to: "/app/goals", label: "Goals", icon: Target },
  { to: "/app/bills", label: "Bills", icon: CalendarClock },
  { to: "/app/settings", label: "Settings", icon: Settings },
];

export default function AppShell() {
  const { user, signOut } = useSession();
  const navigate = useNavigate();
  const [sheet, setSheet] = useState({ open: false, editing: null });
  const openAdd = useCallback((editing = null) => setSheet({ open: true, editing }), []);
  const mobile = [NAV[0], NAV[1], null, NAV[2], NAV[3]];

  return (
    <AddCtx.Provider value={openAdd}>
      <div className="min-h-screen md:grid md:grid-cols-[248px_1fr]">
        {/* Sidebar */}
        <aside className="sticky top-0 hidden h-screen self-start flex-col border-r border-line bg-white px-4 py-5 md:flex">
          <Logo className="px-2" />
          <button type="button" onClick={() => openAdd()} className="btn-primary mt-7 w-full"><Plus size={18} /> Add expense</button>
          <nav className="mt-6 space-y-1">
            {NAV.map(({ to, label, icon: Icon, end }) => (
              <NavLink key={to} to={to} end={end} className={({ isActive }) => `flex items-center gap-3 rounded-xl px-3 py-2.5 text-[14.5px] font-medium transition ${isActive ? "bg-brand-50 text-brand-800" : "text-ink-2 hover:bg-paper"}`}>
                <Icon size={19} /> {label}
              </NavLink>
            ))}
            {user?.isAdmin && (
              <NavLink to="/app/admin" className={({ isActive }) => `flex items-center gap-3 rounded-xl px-3 py-2.5 text-[14.5px] font-medium ${isActive ? "bg-brand-50 text-brand-800" : "text-ink-2 hover:bg-paper"}`}>
                <ShieldCheck size={19} /> Admin
              </NavLink>
            )}
          </nav>
          <div className="mt-auto flex items-center gap-3 rounded-xl border border-line p-3">
            <span className="grid h-9 w-9 place-items-center rounded-full bg-brand-100 text-sm font-bold text-brand-800">{(user?.name || "?").slice(0, 1).toUpperCase()}</span>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-semibold">{user?.name}</p>
              <p className="truncate text-xs text-ink-3">{user?.email}</p>
            </div>
            <button type="button" onClick={() => { signOut(); navigate("/"); }} className="grid h-8 w-8 place-items-center rounded-lg text-ink-3 hover:bg-paper" aria-label="Sign out"><LogOut size={16} /></button>
          </div>
        </aside>

        {/* Mobile top bar */}
        <header className="sticky top-0 z-30 flex items-center justify-between border-b border-line bg-paper/90 px-4 py-3 backdrop-blur md:hidden">
          <Logo />
          <NavLink to="/app/settings" className="grid h-9 w-9 place-items-center rounded-full bg-brand-100 text-sm font-bold text-brand-800" aria-label="Settings">{(user?.name || "?").slice(0, 1).toUpperCase()}</NavLink>
        </header>

        <main className="mx-auto w-full max-w-6xl px-4 pb-28 pt-5 sm:px-6 md:px-10 md:pb-12 md:pt-9">
          <Outlet />
        </main>

        {/* Mobile bottom navigation */}
        <nav className="fixed inset-x-0 bottom-0 z-40 border-t border-line bg-white/95 backdrop-blur md:hidden safe-bottom" aria-label="Main">
          <div className="grid grid-cols-5 items-end px-2 pt-1.5">
            {mobile.map((item, i) =>
              item ? (
                <NavLink key={item.to} to={item.to} end={item.end} className={({ isActive }) => `flex flex-col items-center gap-0.5 py-1.5 text-[11px] font-medium ${isActive ? "text-brand-700" : "text-ink-3"}`}>
                  <item.icon size={21} /> {item.label}
                </NavLink>
              ) : (
                <div key={i} className="flex justify-center">
                  <button type="button" onClick={() => openAdd()} className="-mt-6 grid h-14 w-14 place-items-center rounded-2xl bg-brand-800 text-white shadow-lift active:scale-95" aria-label="Add expense"><Plus size={26} /></button>
                </div>
              )
            )}
          </div>
        </nav>
      </div>
      <AddExpense open={sheet.open} editing={sheet.editing} onClose={() => setSheet({ open: false, editing: null })} />
    </AddCtx.Provider>
  );
}
