import { Check, Pencil, Wallet } from "lucide-react";
import { useState } from "react";
import { Bar, Empty, PageHeader, Ring, Skeleton } from "../components/ui";
import { api } from "../lib/api";
import { money, thisMonth, toMajor } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useData, useSession } from "../lib/session";
import { useToast } from "../lib/toast";

function BudgetRow({ c, currency, onSaved }) {
  const [editing, setEditing] = useState(false);
  const [value, setValue] = useState(toMajor(c.budget) || "");
  const toast = useToast();
  async function save(e) {
    e.preventDefault();
    try {
      await api(`/budgets/${c.id}`, { method: "PUT", body: { amount: value || 0 } });
      setEditing(false);
      toast(value ? `Budget set for ${c.name}` : `Budget removed for ${c.name}`);
      onSaved();
    } catch (err) {
      toast(err.message, "error");
    }
  }
  const left = c.budget - c.spent;
  return (
    <li className="py-4">
      <div className="flex items-center gap-3">
        <CategoryIcon category={c} size={40} />
        <div className="min-w-0 flex-1">
          <p className="truncate font-semibold">{c.name}</p>
          <p className="text-[13px] text-ink-3">
            <span className="num">{money(c.spent, currency)}</span> spent
            {c.budget > 0 && <> · <span className={`num ${left < 0 ? "font-semibold text-rose-700" : ""}`}>{left < 0 ? `${money(-left, currency)} over` : `${money(left, currency)} left`}</span></>}
          </p>
        </div>
        {editing ? (
          <form onSubmit={save} className="flex items-center gap-2">
            <input className="input num h-10 w-32" inputMode="decimal" placeholder="Limit" value={value} onChange={(e) => setValue(e.target.value)} autoFocus aria-label={`Budget for ${c.name}`} />
            <button type="submit" className="btn-primary h-10 w-10 px-0" aria-label="Save budget"><Check size={17} /></button>
          </form>
        ) : (
          <button type="button" onClick={() => setEditing(true)} className="flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-sm font-semibold text-brand-700 hover:bg-brand-50">
            {c.budget > 0 ? <><span className="num">{money(c.budget, currency)}</span><Pencil size={14} /></> : "Set budget"}
          </button>
        )}
      </div>
      {c.budget > 0 && <div className="ml-[52px] mt-2.5"><Bar value={c.spent} max={c.budget} color={c.color} /></div>}
    </li>
  );
}

export default function Budgets() {
  const { currency } = useSession();
  const { data, loading, reload } = useData(`/overview?month=${thisMonth()}`);
  if (loading && !data) return <div className="space-y-4"><Skeleton className="h-10 w-48" /><Skeleton className="h-96" /></div>;
  if (!data) return null;
  const cats = data.categories.filter((c) => c.id);
  const withBudget = cats.filter((c) => c.budget > 0);
  const total = withBudget.reduce((s, c) => s + c.budget, 0);
  const spentIn = withBudget.reduce((s, c) => s + c.spent, 0);
  const over = withBudget.filter((c) => c.spent > c.budget);

  return (
    <div>
      <PageHeader title="Budgets" subtitle="Monthly limits for each category. They carry on every month until you change them." />
      <div className="grid gap-5 lg:grid-cols-3">
        <section className="card flex flex-col items-center p-6 text-center lg:sticky lg:top-8 lg:self-start">
          {total > 0 ? (
            <>
              <Ring value={spentIn} max={total} size={150}>
                <div><p className="num text-2xl font-extrabold">{Math.round((spentIn / total) * 100)}%</p><p className="text-xs text-ink-3">used</p></div>
              </Ring>
              <p className="mt-4 text-sm text-ink-2"><span className="num font-semibold">{money(spentIn, currency)}</span> of <span className="num font-semibold">{money(total, currency)}</span> this month</p>
              {over.length > 0 ? (
                <p className="mt-3 rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700">Over budget on {over.map((c) => c.name).join(", ")}</p>
              ) : (
                <p className="mt-3 rounded-xl bg-brand-50 px-3 py-2 text-sm text-brand-800">All budgets on track</p>
              )}
            </>
          ) : (
            <Empty icon={Wallet} title="No budgets yet" text="Start with the two or three categories where money disappears fastest, like eating out or shopping." />
          )}
        </section>
        <section className="card px-5 py-1 lg:col-span-2">
          <ul className="divide-y divide-line">{cats.map((c) => <BudgetRow key={c.id} c={c} currency={currency} onSaved={reload} />)}</ul>
        </section>
      </div>
    </div>
  );
}
