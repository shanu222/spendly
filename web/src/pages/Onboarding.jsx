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
  const [budget, setBudget] = useState({ categoryId: "", amount: "" });
  const [busy, setBusy] = useState(false);

  async function finish() {
    setBusy(true);
    try {
      await Promise.all(hidden.map((id) => api(`/categories/${id}`, { method: "PATCH", body: { archived: true } })));
      if (budget.categoryId && budget.amount) await api(`/budgets/${budget.categoryId}`, { method: "PUT", body: { amount: budget.amount } });
      const r = await api("/me", { method: "PATCH", body: { ...f, onboarded: true } });
      setUser(r.user);
      await reloadCategories();
      navigate("/app", { replace: true });
    } finally {
      setBusy(false);
    }
  }

  const steps = ["Money basics", "Your categories", "First budget"];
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

        {step === 2 && (
          <div className="mt-3">
            <h1 className="text-[28px] font-extrabold">Pick one budget to start</h1>
            <p className="mt-2 text-ink-3">Choose the category where money tends to slip away. Spendly will warn you before you go over.</p>
            <div className="card mt-6 space-y-4 p-5">
              <Field label="Category"><select className="input" value={budget.categoryId} onChange={(e) => setBudget({ ...budget, categoryId: e.target.value })}><option value="">Skip for now</option>{categories.filter((c) => !hidden.includes(c.id)).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select></Field>
              <Field label={`Monthly limit (${f.currency})`}><input className="input num" inputMode="decimal" placeholder="e.g. 15000" value={budget.amount} onChange={(e) => setBudget({ ...budget, amount: e.target.value })} disabled={!budget.categoryId} /></Field>
            </div>
          </div>
        )}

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
