import { CalendarClock, CheckCircle2, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { Empty, Field, PageHeader, Sheet, Skeleton } from "../components/ui";
import { api } from "../lib/api";
import { daysUntil, money, prettyDate, todayISO, toMajor } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useData, useSession } from "../lib/session";
import { useToast } from "../lib/toast";

const FREQ = [["monthly", "Every month"], ["weekly", "Every week"], ["yearly", "Every year"]];
const perMonth = (b) => (b.frequency === "weekly" ? (b.amount * 52) / 12 : b.frequency === "yearly" ? b.amount / 12 : b.amount);

function BillForm({ bill, onDone }) {
  const { categories } = useSession();
  const subs = categories.find((c) => /subscription/i.test(c.name));
  const [f, setF] = useState({ name: bill?.name || "", amount: toMajor(bill?.amount) || "", frequency: bill?.frequency || "monthly", nextDue: bill?.nextDue || todayISO(), categoryId: bill?.categoryId || subs?.id || "" });
  const [err, setErr] = useState("");
  const toast = useToast();
  async function submit(e) {
    e.preventDefault();
    try {
      const body = { ...f, categoryId: f.categoryId ? Number(f.categoryId) : null };
      if (bill) await api(`/bills/${bill.id}`, { method: "PATCH", body });
      else await api("/bills", { method: "POST", body });
      toast(bill ? "Bill updated" : "Bill added");
      onDone();
    } catch (x) {
      setErr(x.message);
    }
  }
  async function remove() {
    await api(`/bills/${bill.id}`, { method: "DELETE" });
    toast("Bill removed");
    onDone();
  }
  return (
    <form onSubmit={submit} className="space-y-4">
      <Field label="Name"><input className="input" placeholder="e.g. Electricity, Netflix, Rent" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Amount"><input className="input num" inputMode="decimal" value={f.amount} onChange={(e) => setF({ ...f, amount: e.target.value })} required /></Field>
        <Field label="Repeats"><select className="input" value={f.frequency} onChange={(e) => setF({ ...f, frequency: e.target.value })}>{FREQ.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Next due"><input type="date" className="input" value={f.nextDue} onChange={(e) => setF({ ...f, nextDue: e.target.value })} required /></Field>
        <Field label="Category"><select className="input" value={f.categoryId} onChange={(e) => setF({ ...f, categoryId: e.target.value })}><option value="">—</option>{categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select></Field>
      </div>
      {err && <p className="text-sm text-rose-700">{err}</p>}
      <div className="flex gap-2">
        {bill && <button type="button" className="btn-ghost text-rose-700" onClick={remove} aria-label="Delete bill"><Trash2 size={17} /></button>}
        <button type="submit" className="btn-primary flex-1">{bill ? "Save" : "Add bill"}</button>
      </div>
    </form>
  );
}

export default function Bills() {
  const { currency, categoryById, refresh } = useSession();
  const toast = useToast();
  const { data, loading, reload } = useData("/bills");
  const [sheet, setSheet] = useState(null);
  const bills = data?.bills || [];
  const monthly = bills.filter((b) => b.active).reduce((s, b) => s + perMonth(b), 0);

  async function pay(b) {
    try {
      await api(`/bills/${b.id}/pay`, { method: "POST" });
      toast(`${b.name} marked as paid and added to spending`);
      refresh();
      reload();
    } catch (e) {
      toast(e.message, "error");
    }
  }

  return (
    <div>
      <PageHeader title="Bills & subscriptions" subtitle={bills.length ? `About ${money(monthly, currency)} a month in regular payments` : "Never miss a due date again"}
        right={<button type="button" className="btn-primary" onClick={() => setSheet({})}><Plus size={17} /> Add bill</button>} />
      {loading && !data ? (
        <Skeleton className="h-72" />
      ) : bills.length ? (
        <section className="card divide-y divide-line px-4">
          {bills.map((b) => {
            const d = daysUntil(b.nextDue);
            const cat = categoryById(b.categoryId);
            return (
              <div key={b.id} className="flex flex-wrap items-center gap-3 py-4">
                <button type="button" onClick={() => setSheet({ bill: b })} className="flex min-w-0 basis-full items-center gap-3 text-left sm:basis-0 sm:flex-1">
                  {cat ? <CategoryIcon category={cat} size={42} /> : <span className="grid h-[42px] w-[42px] place-items-center rounded-xl bg-paper"><CalendarClock size={19} /></span>}
                  <span className="min-w-0">
                    <span className="block truncate font-semibold">{b.name}</span>
                    <span className={`block text-[13px] ${d < 0 ? "text-rose-700" : d <= 3 ? "text-sun-700" : "text-ink-3"}`}>
                      {d < 0 ? `Overdue · was due ${prettyDate(b.nextDue)}` : d === 0 ? "Due today" : `Due ${prettyDate(b.nextDue)} · in ${d} day${d === 1 ? "" : "s"}`} · {FREQ.find((x) => x[0] === b.frequency)?.[1].toLowerCase()}
                    </span>
                  </span>
                </button>
                <span className="num ml-[54px] font-semibold sm:ml-0">{money(b.amount, currency)}</span>
                <button type="button" onClick={() => pay(b)} className="btn-ghost ml-auto h-9 text-brand-700 sm:ml-0"><CheckCircle2 size={16} /> Paid</button>
              </div>
            );
          })}
        </section>
      ) : (
        <div className="card"><Empty icon={CalendarClock} title="No bills yet" text="Add rent, utilities, school fees and subscriptions. Spendly counts them in your forecast and reminds you before they're due." action={<button type="button" className="btn-primary" onClick={() => setSheet({})}>Add your first bill</button>} /></div>
      )}
      <Sheet open={Boolean(sheet)} onClose={() => setSheet(null)} title={sheet?.bill ? "Edit bill" : "Add bill"}>
        {sheet && <BillForm bill={sheet.bill} onDone={() => { setSheet(null); reload(); refresh(); }} />}
      </Sheet>
    </div>
  );
}
