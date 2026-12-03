import { Download, ReceiptText, Search } from "lucide-react";
import { useMemo, useState } from "react";
import { useAddExpense } from "../components/AppShell";
import ExpenseRow from "../components/ExpenseRow";
import { Empty, MonthPicker, PageHeader, Skeleton } from "../components/ui";
import { download } from "../lib/api";
import { money, prettyDate, thisMonth } from "../lib/format";
import { useData, useSession } from "../lib/session";
import { useToast } from "../lib/toast";

export default function Transactions() {
  const { categories, currency } = useSession();
  const openAdd = useAddExpense();
  const toast = useToast();
  const [month, setMonth] = useState(thisMonth());
  const [cat, setCat] = useState("");
  const [q, setQ] = useState("");
  const params = new URLSearchParams({ month, ...(cat ? { category: cat } : {}) });
  const { data, loading } = useData(`/expenses?${params}`);

  const filtered = useMemo(() => {
    const list = data?.expenses || [];
    const s = q.trim().toLowerCase();
    return s ? list.filter((e) => `${e.merchant || ""} ${e.note || ""}`.toLowerCase().includes(s)) : list;
  }, [data, q]);
  const groups = useMemo(() => {
    const g = [];
    filtered.forEach((e) => {
      const last = g[g.length - 1];
      if (last && last.date === e.date) last.items.push(e);
      else g.push({ date: e.date, items: [e] });
    });
    return g;
  }, [filtered]);
  const total = filtered.reduce((s, e) => s + e.amount, 0);

  return (
    <div>
      <PageHeader title="Spending" subtitle={`${filtered.length} expense${filtered.length === 1 ? "" : "s"} · ${money(total, currency)}`}
        right={<MonthPicker value={month} onChange={setMonth} />} />
      <div className="card mb-5 flex flex-col gap-3 p-3 sm:flex-row">
        <label className="relative flex-1">
          <Search size={17} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-ink-3" />
          <input className="input pl-10" placeholder="Search shop or note" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search expenses" />
        </label>
        <select className="input sm:w-56" value={cat} onChange={(e) => setCat(e.target.value)} aria-label="Filter by category">
          <option value="">All categories</option>
          {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
        <button type="button" className="btn-ghost" onClick={() => download("/expenses/export.csv", "spendly-expenses.csv").then(() => toast("Export downloaded")).catch((e) => toast(e.message, "error"))}>
          <Download size={16} /> Export
        </button>
      </div>

      {loading && !data ? (
        <div className="space-y-3">{[1, 2, 3, 4].map((i) => <Skeleton key={i} className="h-16" />)}</div>
      ) : groups.length ? (
        <div className="space-y-4">
          {groups.map((g) => (
            <section key={g.date} className="card p-3">
              <div className="flex items-center justify-between px-2 pb-1 pt-1">
                <h2 className="text-sm font-semibold text-ink-2">{prettyDate(g.date, { full: false })}</h2>
                <span className="num text-sm text-ink-3">{money(g.items.reduce((s, e) => s + e.amount, 0), currency)}</span>
              </div>
              {g.items.map((e) => <ExpenseRow key={e.id} e={e} showDate={false} />)}
            </section>
          ))}
        </div>
      ) : (
        <div className="card">
          <Empty icon={ReceiptText} title={q || cat ? "Nothing matches" : "No spending this month"} text={q || cat ? "Try a different search or category." : "Expenses you add will show up here, grouped by day."}
            action={!q && !cat && <button type="button" className="btn-primary" onClick={() => openAdd()}>Add expense</button>} />
        </div>
      )}
    </div>
  );
}
