import { Loader2 } from "lucide-react";
import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import AppShell from "./components/AppShell";
import { useSession } from "./lib/session";
import Admin from "./pages/Admin";
import Auth from "./pages/Auth";
import Bills from "./pages/Bills";
import Budgets from "./pages/Budgets";
import Dashboard from "./pages/Dashboard";
import Goals from "./pages/Goals";
import Insights from "./pages/Insights";
import Landing from "./pages/Landing";
import Onboarding from "./pages/Onboarding";
import Privacy from "./pages/Privacy";
import Terms from "./pages/Terms";
import Settings from "./pages/Settings";
import Transactions from "./pages/Transactions";

function Splash() {
  return <div className="grid min-h-screen place-items-center"><Loader2 className="animate-spin text-brand-600" size={28} /></div>;
}

function Private({ children, allowNew = false }) {
  const { user, loading } = useSession();
  const loc = useLocation();
  if (loading) return <Splash />;
  if (!user) return <Navigate to="/login" replace state={{ from: loc.pathname }} />;
  if (!allowNew && !user.onboarded) return <Navigate to="/welcome" replace />;
  return children;
}

function GuestOnly({ children }) {
  const { user, loading } = useSession();
  if (loading) return <Splash />;
  return user ? <Navigate to={user.onboarded ? "/app" : "/welcome"} replace /> : children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Landing />} />
      <Route path="/login" element={<GuestOnly><Auth mode="login" /></GuestOnly>} />
      <Route path="/signup" element={<GuestOnly><Auth mode="signup" /></GuestOnly>} />
      <Route path="/welcome" element={<Private allowNew><Onboarding /></Private>} />
      <Route path="/app" element={<Private><AppShell /></Private>}>
        <Route index element={<Dashboard />} />
        <Route path="transactions" element={<Transactions />} />
        <Route path="insights" element={<Insights />} />
        <Route path="budgets" element={<Budgets />} />
        <Route path="goals" element={<Goals />} />
        <Route path="bills" element={<Bills />} />
        <Route path="settings" element={<Settings />} />
      </Route>
      <Route path="/privacy" element={<Privacy />} />
      <Route path="/terms" element={<Terms />} />
      <Route path="/delete-account" element={<Navigate to="/privacy#delete" replace />} />
      <Route path="/admin" element={<Admin />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
