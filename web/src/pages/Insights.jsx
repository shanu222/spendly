import { ArrowDownRight, ArrowUpRight, Loader2, MessageCircle, Send, Sparkles, TrendingUp } from "lucide-react";
import { useRef, useState } from "react";
import { Bar as RBar, BarChart, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis } from "recharts";
import { Empty, MonthPicker, PageHeader, Skeleton } from "../components/ui";
import { api } from "../lib/api";
import { money, monthLabel, prettyDate, thisMonth } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useData, useSession } from "../lib/session";

const SUGGESTIONS = ["Where did most of my money go this month?", "How does this month compare with last month?", "Can I afford a Rs 20,000 purchase this month?", "Which subscription costs me the most?"];

function Ask() {
  const [msgs, setMsgs] = useState([]);
  const [q, setQ] = useState("");
  const [busy, setBusy] = useState(false);
  const end = useRef(null);
  async function ask(question) {
    const text = (question || q).trim();
    if (!text || busy) return;
    setQ("");
    setMsgs((m) => [...m, { me: true, text }]);
    setBusy(true);
    try {
      const r = await api("/chat", { method: "POST", body: { question: text } });
      setMsgs((m) => [...m, { me: false, text: r.answer }]);
    } catch (e) {
      setMsgs((m) => [...m, { me: false, text: e.message }]);
    } finally {
      setBusy(false);
      setTimeout(() => end.current?.scrollIntoView({ behavior: "smooth", block: "nearest" }), 50);
    }
  }
  return (
    <section className="card flex flex-col p-5">
      <h2 className="flex items-center gap-2 text-base font-bold"><MessageCircle size={18} className="text-brand-600" /> Ask Spendly</h2>
      <p className="mt-0.5 text-sm text-ink-3">Questions about your own spending, answered from your data.</p>
      <div className="mt-4 max-h-80 flex-1 space-y-3 overflow-y-auto">
        {!msgs.length && (
          <div className="flex flex-wrap gap-2">
            {SUGGESTIONS.map((s) => <button key={s} type="button" onClick={() => ask(s)} className="rounded-full border border-line px-3 py-1.5 text-left text-[13px] text-ink-2 hover:border-brand-400 hover:bg-brand-50">{s}</button>)}
          </div>
        )}
        {msgs.map((m, i) => (
          <div key={i} className={`flex ${m.me ? "justify-end" : ""}`}>
            <p className={`max-w-[85%] whitespace-pre-line rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed ${m.me ? "rounded-br-md bg-brand-800 text-white" : "rounded-bl-md bg-paper text-ink"}`}>{m.text}</p>
          </div>
        ))}
        {busy && <p className="flex items-center gap-2 text-sm text-ink-3"><Loader2 size={15} className="animate-spin" /> Looking at your numbers…</p>}
        <div ref={end} />
      </div>
      <form className="mt-4 flex gap-2" onSubmit={(e) => { e.preventDefault(); ask(); }}>
        <input className="input" placeholder="Ask about your spending…" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Your question" />
        <button type="submit" className="btn-primary w-11 shrink-0 px-0" disabled={busy || !q.trim()} aria-label="Send"><Send size={17} /></button>
      </form>
    </section>
  );
}

export default function Insights() {
  const { currency } = useSession();
  const [month, setMonth] = useState(thisMonth());
  const { data, loading } = useData(`/insights?month=${month}`);

  if (loading && !data) return <div className="space-y-4"><Skeleton className="h-10 w-56" /><Skeleton className="h-40" /><Skeleton className="h-72" /></div>;
  if (!data) return null;
  const s = data.summary;
  const spentCats = data.categories.filter((c) => c.spent > 0);
  const change = s.changeVsLastMonth;

  return (
    <div className="space-y-5">
      <PageHeader title="Insights" subtitle="What your spending says, and where you can save" right={<MonthPicker value={month} onChange={setMonth} />} />

      {s.spent === 0 ? (
        <div className="card"><Empty icon={TrendingUp} title={`No spending in ${monthLabel(month)}`} text="Add a few expenses and your insights will appear here." /></div>
      ) : (
        <>
          <section className="relative overflow-hidden rounded-xl2 border border-brand-200 bg-gradient-to-br from-brand-50 to-white p-6">
            <p className="flex items-center gap-2 text-sm font-semibold text-brand-700"><Sparkles size={16} /> {data.ai ? "Your month in brief" : "Summary"}</p>
            <h2 className="mt-2 text-xl font-extrabold sm:text-2xl">{data.ai?.headline || `You spent ${money(s.spent, currency)} in ${monthLabel(month)}`}</h2>
            <p className="mt-2 max-w-3xl text-[15px] leading-relaxed text-ink-2">
              {data.ai?.summary ||
                `${spentCats[0] ? `${spentCats[0].name} was your biggest category at ${money(spentCats[0].spent, currency)} (${spentCats[0].share}%). ` : ""}${change != null ? `That's ${Math.abs(change)}% ${change > 0 ? "more" : "less"} than last month overall.` : ""}`}
            </p>
          </section>

          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            {[
              ["Total spent", money(s.spent, currency), change != null ? <span className={`flex items-center gap-0.5 ${change > 0 ? "text-rose-700" : "text-brand-700"}`}>{change > 0 ? <ArrowUpRight size={14} /> : <ArrowDownRight size={14} />}{Math.abs(change)}% vs last month</span> : "First month"],
              ["Daily average", money(s.dailyAverage, currency), "per day so far"],
              ["Month-end forecast", money(s.forecast, currency), s.forecastReliable ? "at your current pace" : "early estimate, firms up after a week"],
              ["Savings rate", s.savingsRate == null ? "—" : `${s.savingsRate}%`, s.income ? `of ${money(s.income, currency)} income` : "add income in Settings"],
            ].map(([k, v, sub]) => (
              <div key={k} className="card p-4">
                <p className="text-xs font-medium text-ink-3">{k}</p>
                <p className="num mt-1 text-xl font-extrabold sm:text-2xl">{v}</p>
                <div className="mt-1 text-xs text-ink-3">{sub}</div>
              </div>
            ))}
          </div>

          <div className="grid gap-5 lg:grid-cols-5">
            <section className="card p-5 lg:col-span-3">
              <h2 className="text-base font-bold">By category</h2>
              <div className="mt-2 grid items-center gap-4 sm:grid-cols-[200px_1fr]">
                <div className="mx-auto h-48 w-48">
                  <ResponsiveContainer>
                    <PieChart>
                      <Pie data={spentCats} dataKey="spent" nameKey="name" innerRadius={58} outerRadius={88} paddingAngle={2} stroke="none">
                        {spentCats.map((c) => <Cell key={c.id ?? "none"} fill={c.color} />)}
                      </Pie>
                      <Tooltip formatter={(v, n) => [money(v, currency), n]} contentStyle={{ borderRadius: 12, border: "1px solid #E4E7E1", fontSize: 13 }} />
                    </PieChart>
                  </ResponsiveContainer>
                </div>
                <ul className="space-y-2.5">
                  {spentCats.slice(0, 7).map((c) => {
                    const d = c.last ? Math.round(((c.spent - c.last) / c.last) * 100) : null;
                    return (
                      <li key={c.id ?? "none"} className="flex items-center gap-3 text-sm">
                        <CategoryIcon category={c} size={30} />
                        <span className="flex-1 truncate font-medium">{c.name}</span>
                        {d != null && <span className={`text-xs ${d > 0 ? "text-rose-700" : "text-brand-700"}`}>{d > 0 ? "+" : ""}{d}%</span>}
                        <span className="num w-24 text-right font-semibold">{money(c.spent, currency)}</span>
                        <span className="num w-10 text-right text-xs text-ink-3">{Math.round(c.share)}%</span>
                      </li>
                    );
                  })}
                </ul>
              </div>
            </section>

            <section className="card p-5 lg:col-span-2">
              <h2 className="text-base font-bold">Last 6 months</h2>
              <div className="mt-3 h-52">
                <ResponsiveContainer>
                  <BarChart data={data.trend} margin={{ top: 8, right: 0, left: 0, bottom: 0 }}>
                    <XAxis dataKey="month" tickFormatter={(m) => monthLabel(m, true)} tickLine={false} axisLine={false} tick={{ fontSize: 12, fill: "#6B7C8F" }} />
                    <Tooltip cursor={{ fill: "#F6F7F3" }} formatter={(v) => [money(v, currency), "Spent"]} labelFormatter={(m) => monthLabel(m)} contentStyle={{ borderRadius: 12, border: "1px solid #E4E7E1", fontSize: 13 }} />
                    <RBar dataKey="total" radius={[8, 8, 8, 8]} maxBarSize={36}>
                      {data.trend.map((t) => <Cell key={t.month} fill={t.month === month ? "#0B8A66" : "#C9EBDD"} />)}
                    </RBar>
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </section>
          </div>

          <div className="grid gap-5 lg:grid-cols-2">
            <section className="card p-5">
              <h2 className="text-base font-bold">Ways to save</h2>
              <ul className="mt-3 space-y-3">
                {(data.ai?.tips?.length ? data.ai.tips : data.tips).map((t, i) => (
                  <li key={i} className="rounded-xl bg-paper p-4">
                    <p className="text-[15px] font-semibold">{t.title}</p>
                    <p className="mt-1 text-sm leading-relaxed text-ink-2">{t.body}</p>
                  </li>
                ))}
              </ul>
              <p className="mt-3 text-xs text-ink-3">General guidance based on your own spending, not financial advice.</p>
            </section>

            <div className="space-y-5">
              <section className="card p-5">
                <h2 className="text-base font-bold">Where you spend most</h2>
                <ul className="mt-3 divide-y divide-line">
                  {data.topMerchants.map((m) => (
                    <li key={m.merchant} className="flex items-center justify-between py-2.5 text-sm">
                      <span className="font-medium">{m.merchant}<span className="ml-2 text-xs text-ink-3">{m.count} visit{m.count === 1 ? "" : "s"}</span></span>
                      <span className="num font-semibold">{money(m.total, currency)}</span>
                    </li>
                  ))}
                  {!data.topMerchants.length && <li className="py-3 text-sm text-ink-3">Add shop names to your expenses to see this.</li>}
                </ul>
              </section>
              <section className="card p-5">
                <h2 className="text-base font-bold">Biggest expenses</h2>
                <ul className="mt-3 divide-y divide-line">
                  {data.biggest.map((b, i) => (
                    <li key={i} className="flex items-center justify-between py-2.5 text-sm">
                      <span className="font-medium">{b.merchant || "Expense"}<span className="ml-2 text-xs text-ink-3">{prettyDate(b.date)}</span></span>
                      <span className="num font-semibold">{money(b.amount, currency)}</span>
                    </li>
                  ))}
                </ul>
              </section>
            </div>
          </div>
        </>
      )}
      <Ask />
    </div>
  );
}
