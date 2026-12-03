import { PageHeader, Skeleton } from "../components/ui";
import { prettyDate } from "../lib/format";
import { useData } from "../lib/session";

export default function Admin() {
  const { data, loading, error } = useData("/admin/stats");
  if (error) return <p className="text-rose-700">{error.message}</p>;
  if (loading && !data) return <Skeleton className="h-64" />;
  const ai = data.ai.reduce((s, r) => ({ calls: s.calls + r.calls, failed: s.failed + r.failed, tin: s.tin + (r.tin || 0), tout: s.tout + (r.tout || 0) }), { calls: 0, failed: 0, tin: 0, tout: 0 });
  return (
    <div className="space-y-5">
      <PageHeader title="Admin" subtitle="Usage across Spendly" />
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {[["Users", data.users.n, `${data.users.week} new this week`], ["Expenses", data.expenses, "all users"], ["Scanned receipts", data.receipts, "saved from a scan"], ["AI calls (30 days)", ai.calls, `${ai.failed} failed · ${(ai.tin + ai.tout).toLocaleString()} tokens`]].map(([k, v, s]) => (
          <div key={k} className="card p-4"><p className="text-xs text-ink-3">{k}</p><p className="num mt-1 text-2xl font-extrabold">{Number(v).toLocaleString()}</p><p className="mt-1 text-xs text-ink-3">{s}</p></div>
        ))}
      </div>
      <section className="card p-5">
        <h2 className="mb-3 text-base font-bold">Newest users</h2>
        <ul className="divide-y divide-line text-sm">
          {data.latestUsers.map((u) => <li key={u.id} className="flex justify-between py-2.5"><span><b className="font-semibold">{u.name}</b> <span className="text-ink-3">{u.email}</span></span><span className="text-ink-3">{prettyDate(u.created_at.slice(0, 10), { full: true })}</span></li>)}
        </ul>
      </section>
    </div>
  );
}
