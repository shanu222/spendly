import { Loader2, PieChart, PiggyBank, ScanLine } from "lucide-react";
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Field, Logo } from "../components/ui";
import { api } from "../lib/api";
import { useSession } from "../lib/session";

export default function Auth({ mode }) {
  const signup = mode === "signup";
  const { signIn } = useSession();
  const navigate = useNavigate();
  const [f, setF] = useState({ name: "", email: "", password: "" });
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setErr("");
    try {
      const r = await api(signup ? "/auth/register" : "/auth/login", { method: "POST", body: f });
      await signIn(r.token, r.user);
      navigate(r.user.onboarded ? "/app" : "/welcome", { replace: true });
    } catch (x) {
      setErr(x.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="flex flex-col px-6 py-8 sm:px-12">
        <Link to="/"><Logo /></Link>
        <div className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center py-10">
          <h1 className="text-3xl font-extrabold">{signup ? "Create your account" : "Welcome back"}</h1>
          <p className="mt-2 text-ink-3">{signup ? "Free to start. No card needed." : "Sign in to see where your money went."}</p>
          <form onSubmit={submit} className="mt-8 space-y-4">
            {signup && <Field label="Your name"><input className="input" autoComplete="name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></Field>}
            <Field label="Email"><input type="email" className="input" autoComplete="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required /></Field>
            <Field label="Password" hint={signup ? "At least 8 characters" : undefined}>
              <input type="password" className="input" autoComplete={signup ? "new-password" : "current-password"} minLength={signup ? 8 : undefined} value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required />
            </Field>
            {err && <p className="rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
            <button type="submit" className="btn-primary h-12 w-full text-[15px]" disabled={busy}>{busy && <Loader2 size={18} className="animate-spin" />}{signup ? "Create account" : "Sign in"}</button>
          </form>
          <p className="mt-6 text-center text-sm text-ink-3">
            {signup ? "Already have an account? " : "New to Spendly? "}
            <Link to={signup ? "/login" : "/signup"} className="font-semibold text-brand-700 hover:underline">{signup ? "Sign in" : "Create an account"}</Link>
          </p>
        </div>
      </div>
      <div className="relative hidden overflow-hidden bg-brand-900 lg:block">
        <div className="absolute -right-24 -top-24 h-96 w-96 rounded-full bg-brand-800" />
        <div className="absolute -bottom-32 -left-16 h-96 w-96 rounded-full bg-brand-800/60" />
        <div className="relative flex h-full flex-col justify-center p-14 text-white">
          <p className="text-sm font-semibold text-brand-200">With Spendly you can</p>
          <ul className="mt-6 space-y-5">
            {[
              [ScanLine, "Scan a receipt or payment screenshot", "Amount, shop, date and category are filled in for you."],
              [PieChart, "See where your money goes", "Clear charts by category, day and month."],
              [PiggyBank, "Find realistic ways to save", "Tips based on your own spending, not generic advice."],
            ].map(([Icon, t, d]) => (
              <li key={t} className="flex gap-4">
                <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-white/10"><Icon size={21} className="text-brand-400" /></span>
                <span><span className="block text-lg font-semibold">{t}</span><span className="block text-white/70">{d}</span></span>
              </li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  );
}
