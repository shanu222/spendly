import { ArrowDownRight, ArrowRight, ArrowUpRight, CalendarClock, Camera, Lightbulb, ReceiptText } from "lucide-react";
import { Link } from "react-router-dom";
import { Area, AreaChart, ResponsiveContainer, Tooltip, XAxis } from "recharts";
import { useAddExpense } from "../components/AppShell";
import ExpenseRow from "../components/ExpenseRow";
import { Bar, Empty, Ring, Skeleton } from "../components/ui";
import { daysUntil, money, monthLabel, prettyDate, thisMonth } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useData, useSession } from "../lib/session";

function greeting() {
  const h = new Date().getHours();
  return h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening";
}

export default function Dashboard() {
  const { user, currency } = useSession();
  const openAdd = useAddExpense();
  const { data, loading } = useData(`/overview?month=${thisMonth()}`);
  const insights = useData(`/insights?month=${thisMonth()}`);

  if (loading && !data) {
    return (
      <div className="space-y-5">
        <Skeleton className="h-9 w-64" />
        <div className="grid gap-5 lg:grid-cols-3"><Skeleton className="h-48 lg:col-span-2" /><Skeleton className="h-48" /></div>
        <Skeleton className="h-64" />
      </div>
    );
  }
  if (!data) return null;
  const s = data.summary;
  const hasIncome = s.income > 0;
  const tip = insights.data?.ai?.tips?.[0] || insights.data?.tips?.[0];
  const change = s.changeVsLastMonth;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-sm text-ink-3">{greeting()}, {user?.name?.split(" ")[0]}</p>
          <h1 className="text-[26px] font-extrabold sm:text-[30px]">{monthLabel(data.month)}</h1>
        </div>
        <button type="button" onClick={() => openAdd()} className="btn-accent hidden sm:inline-flex"><Camera size={17} /> Scan a receipt</button>
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        {/* Safe to spend */}
        <section className="relative overflow-hidden rounded-xl2 bg-brand-900 p-6 text-white shadow-lift lg:col-span-2">
          <div className="absolute -right-16 -top-16 h-56 w-56 rounded-full bg-brand-700/40" aria-hidden="true" />
          <div className="absolute -bottom-24 right-24 h-48 w-48 rounded-full bg-brand-800" aria-hidden="true" />
          <div className="relative">
            <p className="text-sm font-medium text-brand-200">{hasIncome ? "Safe to spend today" : "Spent this month"}</p>
            <p className="num mt-1 font-display text-[44px] font-extrabold leading-none tracking-tight sm:text-[52px]">{money(hasIncome ? s.safeToday : s.spent, currency)}</p>
            <p className="mt-2 text-sm text-white/70">
              {hasIncome
                ? `${s.daysLeft} day${s.daysLeft === 1 ? "" : "s"} left · after bills${s.goalMonthly ? " and savings goals" : ""}`
                : "Add your monthly income in Settings to see what's safe to spend each day."}
            </p>
            <div className="mt-6 grid grid-cols-3 gap-2 border-t border-white/10 pt-5 sm:gap-3">
              <div>
                <p className="text-xs text-white/60">Spent</p>
                <p className="num mt-0.5 text-[15px] font-bold leading-tight sm:text-lg">{money(s.spent, currency)}</p>
              </div>
              <div>
                <p className="text-xs text-white/60">{hasIncome ? "Left of income" : "Daily average"}</p>
                <p className="num mt-0.5 text-[15px] font-bold leading-tight sm:text-lg">{money(hasIncome ? s.remaining : s.dailyAverage, currency)}</p>
              </div>
              <div>
                <p className="text-xs text-white/60">{s.forecastReliable ? "Month-end forecast" : "Early forecast"}</p>
                <p className="num mt-0.5 text-[15px] font-bold leading-tight sm:text-lg">{money(s.forecast, currency)}</p>
              </div>
            </div>
          </div>
        </section>

        {/* Budget ring */}
        <section className="card flex flex-col items-center justify-center p-6 text-center">
          {s.budgetTotal > 0 ? (
            <>
              <Ring value={s.spent} max={s.budgetTotal}>
                <div>
                  <p className="num text-2xl font-extrabold">{Math.round(s.budgetUsed)}%</p>
                  <p className="text-xs text-ink-3">of budget</p>
                </div>
              </Ring>
              <p className="mt-4 text-sm text-ink-2">
                <span className="num font-semibold">{money(Math.max(0, s.budgetTotal - s.spent), currency)}</span> left of {money(s.budgetTotal, currency)}
              </p>
            </>
          ) : (
            <>
              <p className="text-sm font-semibold">Spending vs last month</p>
              <p className={`num mt-3 flex items-center gap-1 font-display text-4xl font-extrabold ${change > 0 ? "text-rose-500" : "text-brand-600"}`}>
                {change == null ? "—" : <>{change > 0 ? <ArrowUpRight size={28} /> : <ArrowDownRight size={28} />}{Math.abs(change)}%</>}
              </p>
              <p className="mt-2 text-sm text-ink-3">{change == null ? "We'll compare once you have last month's data." : `Last month: ${money(s.lastMonthSpent, currency)}`}</p>
              <Link to="/app/budgets" className="mt-4 text-sm font-semibold text-brand-700 hover:underline">Set a budget →</Link>
            </>
          )}
        </section>
      </div>

      {tip && (
        <section className="flex items-start gap-3 rounded-xl2 border border-sun-500/30 bg-sun-100/60 p-4">
          <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-sun-500 text-white"><Lightbulb size={18} /></span>
          <div className="flex-1">
            <p className="text-[15px] font-semibold">{tip.title}</p>
            <p className="mt-0.5 text-sm text-ink-2">{tip.body}</p>
          </div>
          <Link to="/app/insights" className="hidden shrink-0 text-sm font-semibold text-sun-700 hover:underline sm:block">More insights</Link>
        </section>
      )}

      <div className="grid gap-5 lg:grid-cols-5">
        <section className="card p-5 lg:col-span-3">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-base font-bold">Recent spending</h2>
            <Link to="/app/transactions" className="flex items-center gap-1 text-sm font-semibold text-brand-700 hover:underline">See all <ArrowRight size={15} /></Link>
          </div>
          {data.recent.length ? (
            <div className="-mx-2">{data.recent.map((e) => <ExpenseRow key={e.id} e={e} />)}</div>
          ) : (
            <Empty icon={ReceiptText} title="No expenses yet" text="Scan your first receipt or add a cash expense. It takes seconds." action={<button type="button" className="btn-primary" onClick={() => openAdd()}>Add your first expense</button>} />
          )}
        </section>

        <section className="card p-5 lg:col-span-2">
          <h2 className="mb-4 text-base font-bold">Where it went</h2>
          {data.categories.filter((c) => c.spent > 0).length ? (
            <ul className="space-y-3.5">
              {data.categories.filter((c) => c.spent > 0).slice(0, 6).map((c) => (
                <li key={c.id ?? "none"} className="flex items-center gap-3">
                  <CategoryIcon category={c} size={34} />
                  <div className="min-w-0 flex-1">
                    <div className="flex justify-between gap-2 text-sm">
                      <span className="truncate font-medium">{c.name}</span>
                      <span className="num font-semibold">{money(c.spent, currency)}</span>
                    </div>
                    <div className="mt-1.5"><Bar value={c.spent} max={c.budget || data.summary.spent} color={c.color} height={6} /></div>
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p className="py-8 text-center text-sm text-ink-3">Your categories will appear here.</p>
          )}
        </section>
      </div>

      <div className="grid gap-5 lg:grid-cols-5">
        <section className="card p-5 lg:col-span-3">
          <div className="mb-2 flex items-center justify-between">
            <h2 className="text-base font-bold">This month, day by day</h2>
            <span className="text-xs text-ink-3">Running total</span>
          </div>
          <div className="h-48">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={data.daily} margin={{ top: 8, right: 4, left: 4, bottom: 0 }}>
                <defs>
                  <linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#12A67A" stopOpacity={0.28} /><stop offset="100%" stopColor="#12A67A" stopOpacity={0} /></linearGradient>
                </defs>
                <XAxis dataKey="day" tickLine={false} axisLine={false} tick={{ fontSize: 11, fill: "#6B7C8F" }} interval={4} />
                <Tooltip cursor={{ stroke: "#E4E7E1" }} formatter={(v) => [money(v, currency), "Spent so far"]} labelFormatter={(d) => `Day ${d}`} contentStyle={{ borderRadius: 12, border: "1px solid #E4E7E1", fontSize: 13 }} />
                <Area type="monotone" dataKey="cumulative" stroke="#0B8A66" strokeWidth={2.5} fill="url(#g)" connectNulls={false} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </section>

        <section className="card p-5 lg:col-span-2">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-base font-bold">Coming up</h2>
            <Link to="/app/bills" className="text-sm font-semibold text-brand-700 hover:underline">Bills</Link>
          </div>
          {data.bills.length ? (
            <ul className="divide-y divide-line">
              {data.bills.slice(0, 4).map((b) => {
                const d = daysUntil(b.nextDue);
                return (
                  <li key={b.id} className="flex items-center gap-3 py-2.5">
                    <span className="grid h-9 w-9 place-items-center rounded-xl bg-paper text-ink-2"><CalendarClock size={17} /></span>
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-semibold">{b.name}</p>
                      <p className={`text-xs ${d < 0 ? "text-rose-700" : d <= 3 ? "text-sun-700" : "text-ink-3"}`}>{d < 0 ? `Overdue since ${prettyDate(b.nextDue)}` : d === 0 ? "Due today" : `Due in ${d} day${d === 1 ? "" : "s"}`}</p>
                    </div>
                    <span className="num text-sm font-semibold">{money(b.amount, currency)}</span>
                  </li>
                );
              })}
            </ul>
          ) : (
            <p className="py-6 text-center text-sm text-ink-3">Add rent, utilities and subscriptions to get reminders before they're due.</p>
          )}
        </section>
      </div>
    </div>
  );
}
