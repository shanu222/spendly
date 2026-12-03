import { Minus, Plus, Target, Trash2 } from "lucide-react";
import { useState } from "react";
import { Bar, Empty, Field, PageHeader, Sheet, Skeleton } from "../components/ui";
import { api } from "../lib/api";
import { money, prettyDate, todayISO, toMajor } from "../lib/format";
import { useData, useSession } from "../lib/session";
import { useToast } from "../lib/toast";

const EMOJI = ["🎯", "🏠", "🚗", "✈️", "🎓", "💍", "📱", "🛟", "🕋", "💻"];

function GoalForm({ goal, onDone }) {
  const [f, setF] = useState({ name: goal?.name || "", target: toMajor(goal?.target) || "", saved: "", targetDate: goal?.targetDate || "", emoji: goal?.emoji || "🎯" });
  const [err, setErr] = useState("");
  const toast = useToast();
  async function submit(e) {
    e.preventDefault();
    try {
      if (goal) await api(`/goals/${goal.id}`, { method: "PATCH", body: f });
      else await api("/goals", { method: "POST", body: f });
      toast(goal ? "Goal updated" : "Goal created");
      onDone();
    } catch (x) {
      setErr(x.message);
    }
  }
  return (
    <form onSubmit={submit} className="space-y-4">
      <div className="flex flex-wrap gap-2">
        {EMOJI.map((e) => <button key={e} type="button" onClick={() => setF({ ...f, emoji: e })} className={`grid h-11 w-11 place-items-center rounded-xl border text-xl ${f.emoji === e ? "border-brand-500 bg-brand-50" : "border-line"}`}>{e}</button>)}
      </div>
      <Field label="What are you saving for?"><input className="input" placeholder="e.g. Emergency fund" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Target amount"><input className="input num" inputMode="decimal" value={f.target} onChange={(e) => setF({ ...f, target: e.target.value })} required /></Field>
        <Field label="By (optional)"><input type="date" className="input" min={todayISO()} value={f.targetDate} onChange={(e) => setF({ ...f, targetDate: e.target.value })} /></Field>
      </div>
      {!goal && <Field label="Already saved (optional)"><input className="input num" inputMode="decimal" value={f.saved} onChange={(e) => setF({ ...f, saved: e.target.value })} /></Field>}
      {err && <p className="text-sm text-rose-700">{err}</p>}
      <button type="submit" className="btn-primary w-full">{goal ? "Save goal" : "Create goal"}</button>
    </form>
  );
}

function GoalCard({ g, currency, onChange, onEdit }) {
  const [amount, setAmount] = useState("");
  const toast = useToast();
  const done = g.saved >= g.target;
  async function move(sign) {
    if (!amount) return;
    try {
      await api(`/goals/${g.id}/add`, { method: "POST", body: { amount: sign * Number(amount) } });
      toast(sign > 0 ? `Added to ${g.name}` : `Taken from ${g.name}`);
      setAmount("");
      onChange();
    } catch (e) {
      toast(e.message, "error");
    }
  }
  async function remove() {
    if (!window.confirm(`Delete the goal “${g.name}”?`)) return;
    await api(`/goals/${g.id}`, { method: "DELETE" });
    onChange();
  }
  return (
    <article className="card flex flex-col p-5">
      <div className="flex items-start justify-between gap-3">
        <button type="button" onClick={onEdit} className="flex items-center gap-3 text-left">
          <span className="grid h-12 w-12 place-items-center rounded-2xl bg-paper text-2xl">{g.emoji}</span>
          <span>
            <span className="block font-bold">{g.name}</span>
            <span className="block text-[13px] text-ink-3">{g.targetDate ? `By ${prettyDate(g.targetDate, { full: true })}` : "No deadline"}</span>
          </span>
        </button>
        <button type="button" onClick={remove} className="grid h-8 w-8 place-items-center rounded-lg text-ink-3 hover:bg-paper" aria-label="Delete goal"><Trash2 size={15} /></button>
      </div>
      <div className="mt-5 flex items-end justify-between">
        <p className="num text-2xl font-extrabold">{money(g.saved, currency)}</p>
        <p className="num text-sm text-ink-3">of {money(g.target, currency)}</p>
      </div>
      <div className="mt-2"><Bar value={g.saved} max={g.target} /></div>
      <p className="mt-2 text-[13px] text-ink-2">
        {done ? "Goal reached. Well done!" : g.monthly ? <>Save <span className="num font-semibold">{money(g.monthly, currency)}</span> a month to get there on time.</> : `${money(g.target - g.saved, currency)} to go.`}
      </p>
      <div className="mt-4 flex gap-2">
        <input className="input num h-10" inputMode="decimal" placeholder="Amount" value={amount} onChange={(e) => setAmount(e.target.value)} aria-label={`Amount for ${g.name}`} />
        <button type="button" className="btn-ghost h-10 w-10 shrink-0 px-0" onClick={() => move(-1)} aria-label="Withdraw"><Minus size={16} /></button>
        <button type="button" className="btn-primary h-10 shrink-0" onClick={() => move(1)}><Plus size={16} /> Add</button>
      </div>
    </article>
  );
}

export default function Goals() {
  const { currency } = useSession();
  const { data, loading, reload } = useData("/goals");
  const [sheet, setSheet] = useState(null);
  const goals = data?.goals || [];
  const saved = goals.reduce((s, g) => s + g.saved, 0);
  const monthly = goals.reduce((s, g) => s + g.monthly, 0);

  return (
    <div>
      <PageHeader title="Savings goals" subtitle={goals.length ? `${money(saved, currency)} saved · ${money(monthly, currency)} a month keeps you on track` : "Give your savings a purpose"}
        right={<button type="button" className="btn-primary" onClick={() => setSheet({})}><Plus size={17} /> New goal</button>} />
      {loading && !data ? (
        <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">{[1, 2, 3].map((i) => <Skeleton key={i} className="h-64" />)}</div>
      ) : goals.length ? (
        <div className="grid gap-5 md:grid-cols-2 xl:grid-cols-3">{goals.map((g) => <GoalCard key={g.id} g={g} currency={currency} onChange={reload} onEdit={() => setSheet({ goal: g })} />)}</div>
      ) : (
        <div className="card"><Empty icon={Target} title="No goals yet" text="An emergency fund worth three months of spending is a good first goal." action={<button type="button" className="btn-primary" onClick={() => setSheet({})}>Create a goal</button>} /></div>
      )}
      <Sheet open={Boolean(sheet)} onClose={() => setSheet(null)} title={sheet?.goal ? "Edit goal" : "New goal"}>
        {sheet && <GoalForm goal={sheet.goal} onDone={() => { setSheet(null); reload(); }} />}
      </Sheet>
    </div>
  );
}
