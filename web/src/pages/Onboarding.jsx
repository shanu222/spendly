import { ArrowRight, Check } from "lucide-react";
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Field, Logo } from "../components/ui";
import { api } from "../lib/api";
import { CURRENCIES } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useSession } from "../lib/session";

export default function Onboarding() {
  const { user, setUser, categories, reloadCategories } = useSession();
  const navigate = useNavigate();
  const [step, setStep] = useState(0);
  const [f, setF] = useState({ currency: user?.currency || "PKR", monthlyIncome: "" });
  const [hidden, setHidden] = useState([]);
  const [budgets, setBudgets] = useState({});
  const [busy, setBusy] = useState(false);

  async function finish() {
    setBusy(true);
    try {
      await Promise.all(hidden.map((id) => api(`/categories/${id}`, { method: "PATCH", body: { archived: true } })));
      const set = Object.entries(budgets).filter(([id, a]) => !hidden.includes(Number(id)) && Number(a) > 0);
      await Promise.all(set.map(([id, amount]) => api(`/budgets/${id}`, { method: "PUT", body: { amount } })));
      const r = await api("/me", { method: "PATCH", body: { ...f, onboarded: true } });
      setUser(r.user);
      await reloadCategories();
      navigate("/app", { replace: true });
    } finally {
      setBusy(false);
    }
  }

  const steps = ["Money basics", "Your categories", "Budgets"];
  return (
    <div className="min-h-screen px-5 py-8">
      <div className="mx-auto max-w-xl">
        <Logo />
        <ol className="mt-10 flex gap-2" aria-label="Progress">
          {steps.map((s, i) => <li key={s} className={`h-1.5 flex-1 rounded-full ${i <= step ? "bg-brand-500" : "bg-line"}`} aria-current={i === step ? "step" : undefined} />)}
        </ol>
        <p className="mt-4 text-sm font-medium text-ink-3">Step {step + 1} of 3 · {steps[step]}</p>

        {step === 0 && (
          <div className="mt-3">
            <h1 className="text-[28px] font-extrabold">Hi {user?.name?.split(" ")[0]}, let's set things up</h1>
            <p className="mt-2 text-ink-3">Two quick details so Spendly can show you what's safe to spend each day.</p>
            <div className="card mt-6 space-y-4 p-5">
              <Field label="Currency"><select className="input" value={f.currency} onChange={(e) => setF({ ...f, currency: e.target.value })}>{CURRENCIES.map(([c, n]) => <option key={c} value={c}>{c} · {n}</option>)}</select></Field>
              <Field label="Monthly income after tax" hint="Optional. Only you can see it, and you can change it any time."><input className="input num" inputMode="decimal" placeholder="e.g. 150000" value={f.monthlyIncome} onChange={(e) => setF({ ...f, monthlyIncome: e.target.value })} /></Field>
            </div>
          </div>
        )}

        {step === 1 && (
          <div className="mt-3">
            <h1 className="text-[28px] font-extrabold">Which categories fit your life?</h1>
            <p className="mt-2 text-ink-3">Tap to hide the ones you won't use. You can add your own later.</p>
            <div className="mt-6 grid grid-cols-2 gap-2 sm:grid-cols-3">
              {categories.map((c) => {
                const off = hidden.includes(c.id);
                return (
                  <button key={c.id} type="button" onClick={() => setHidden((h) => (off ? h.filter((x) => x !== c.id) : [...h, c.id]))}
                    className={`flex items-center gap-2.5 rounded-xl border bg-white p-2.5 text-left text-sm font-medium transition ${off ? "border-line opacity-45" : "border-brand-400"}`} aria-pressed={!off}>
                    <CategoryIcon category={c} size={32} />
                    <span className="flex-1 truncate">{c.name}</span>
                    {!off && <Check size={15} className="text-brand-600" />}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {step === 2 && (() => {
          const visible = categories.filter((c) => !hidden.includes(c.id));
          const total = Object.entries(budgets).filter(([id]) => visible.some((c) => c.id === Number(id))).reduce((t, [, a]) => t + (Number(a) || 0), 0);
          const income = Number(f.monthlyIncome) || 0;
          return (
            <div className="mt-3">
              <h1 className="text-[28px] font-extrabold">Set your budgets</h1>
              <p className="mt-2 text-ink-3">Add a monthly limit for any categories you want to keep an eye on. Leave the rest empty. You can change, add or remove budgets any time from the Budgets page.</p>
              <div className="card mt-6 divide-y divide-line px-4 sm:px-5">
                {visible.map((c) => (
                  <label key={c.id} className="flex items-center gap-3 py-3">
                    <CategoryIcon category={c} size={36} />
                    <span className="min-w-0 flex-1 truncate font-medium">{c.name}</span>
                    <span className="relative w-[7.5rem] shrink-0 sm:w-44">
                      <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-xs text-ink-3">{f.currency === "PKR" ? "Rs" : f.currency}</span>
                      <input className="input num h-10 pl-10 text-right" inputMode="decimal" placeholder="No limit" aria-label={`Monthly limit for ${c.name}`} value={budgets[c.id] || ""} onChange={(e) => setBudgets({ ...budgets, [c.id]: e.target.value.replace(/[^\d.]/g, "") })} />
                    </span>
                  </label>
                ))}
              </div>
              <p className="mt-3 text-sm text-ink-3">
                {total > 0 ? <>Total budgeted: <b className="num text-ink">{(f.currency === "PKR" ? "Rs " : f.currency + " ") + total.toLocaleString("en-US")}</b>{income > 0 && <> · {Math.round((total / income) * 100)}% of your income</>}</> : "No budgets yet. That's fine, you can add them later."}
              </p>
            </div>
          );
        })()}

        <div className="mt-8 flex justify-between">
          <button type="button" className="btn-ghost" onClick={() => setStep((s) => s - 1)} disabled={step === 0}>Back</button>
          {step < 2 ? (
            <button type="button" className="btn-primary" onClick={() => setStep((s) => s + 1)}>Continue <ArrowRight size={17} /></button>
          ) : (
            <button type="button" className="btn-primary" onClick={finish} disabled={busy}>Go to my dashboard <ArrowRight size={17} /></button>
          )}
        </div>
      </div>
    </div>
  );
}
