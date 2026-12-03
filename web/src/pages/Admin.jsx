import { BarChart3, Ban, Bot, CheckCircle2, KeyRound, Loader2, LogOut, RotateCcw, Search, Trash2, Users, XCircle } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import { Field, Logo, Sheet, Skeleton } from "../components/ui";
import { api } from "../lib/api";
import { prettyDate } from "../lib/format";
import { useToast } from "../lib/toast";

const KEY = "spendly-admin";
const readToken = () => {
  try { return sessionStorage.getItem(KEY) || ""; } catch { return ""; }
};
const writeToken = (t) => {
  try { t ? sessionStorage.setItem(KEY, t) : sessionStorage.removeItem(KEY); } catch { /* ignore */ }
};

function useNoIndex() {
  useEffect(() => {
    const m = document.createElement("meta");
    m.name = "robots";
    m.content = "noindex, nofollow";
    document.head.appendChild(m);
    const t = document.title;
    document.title = "Spendly admin";
    return () => { m.remove(); document.title = t; };
  }, []);
}

function Login({ onDone }) {
  const [f, setF] = useState({ email: "", password: "" });
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState("");
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setErr("");
    try {
      const r = await api("/admin/login", { method: "POST", body: f, token: "" });
      writeToken(r.token);
      onDone(r.token);
    } catch (x) {
      setErr(x.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="grid min-h-screen place-items-center bg-paper px-4">
      <form onSubmit={submit} className="card w-full max-w-sm p-7">
        <Logo />
        <h1 className="mt-6 text-2xl font-extrabold">Admin sign in</h1>
        <p className="mt-1 text-sm text-ink-3">Restricted area.</p>
        <div className="mt-6 space-y-4">
          <Field label="Email"><input type="email" className="input" autoComplete="username" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required /></Field>
          <Field label="Password"><input type="password" className="input" autoComplete="current-password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required /></Field>
          {err && <p className="rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
          <button type="submit" className="btn-primary h-11 w-full" disabled={busy}>{busy && <Loader2 size={17} className="animate-spin" />} Sign in</button>
        </div>
      </form>
    </div>
  );
}

const fmtBytes = (b) => (b > 1e9 ? `${(b / 1e9).toFixed(2)} GB` : b > 1e6 ? `${(b / 1e6).toFixed(1)} MB` : `${Math.round(b / 1e3)} KB`);

function Overview({ call }) {
  const [d, setD] = useState(null);
  useEffect(() => { call("/admin/stats").then(setD).catch(() => {}); }, [call]);
  if (!d) return <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">{[1, 2, 3, 4].map((i) => <Skeleton key={i} className="h-24" />)}</div>;
  const ai = d.ai.reduce((s, r) => ({ calls: s.calls + r.calls, failed: s.failed + r.failed, tokens: s.tokens + r.tin + r.tout }), { calls: 0, failed: 0, tokens: 0 });
  const max = Math.max(1, ...d.signups.map((s) => s.signups));
  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {[
          ["Users", d.users.n, `${d.users.week} new this week · ${d.users.disabled} suspended`],
          ["Active (7 days)", d.users.active, "opened the app"],
          ["Expenses", d.expenses, `${d.receipts} from scanned receipts`],
          ["Receipt files", d.files.count, `${fmtBytes(d.files.bytes)} · ${d.system.storage}`],
        ].map(([k, v, s]) => (
          <div key={k} className="card p-4"><p className="text-xs text-ink-3">{k}</p><p className="num mt-1 text-2xl font-extrabold">{Number(v).toLocaleString()}</p><p className="mt-1 text-xs text-ink-3">{s}</p></div>
        ))}
      </div>
      <div className="grid gap-5 lg:grid-cols-5">
        <section className="card p-5 lg:col-span-3">
          <h2 className="text-base font-bold">Sign-ups, last 14 days</h2>
          <div className="mt-4 flex h-36 items-end gap-1.5">
            {d.signups.map((s) => (
              <div key={s.day} className="flex flex-1 flex-col items-center gap-1" title={`${s.day}: ${s.signups}`}>
                <span className="num text-[10px] text-ink-3">{s.signups || ""}</span>
                <div className="w-full rounded-md bg-brand-500" style={{ height: `${Math.max(3, (s.signups / max) * 100)}px`, opacity: s.signups ? 1 : 0.2 }} />
              </div>
            ))}
          </div>
          <div className="mt-2 flex justify-between text-[11px] text-ink-3"><span>{prettyDate(d.signups[0].day)}</span><span>Today</span></div>
        </section>
        <section className="card p-5 lg:col-span-2">
          <h2 className="text-base font-bold">AI, last 30 days</h2>
          <p className={`mt-2 inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${d.system.ai ? "bg-brand-50 text-brand-800" : "bg-rose-50 text-rose-700"}`}>
            {d.system.ai ? <CheckCircle2 size={14} /> : <XCircle size={14} />} {d.system.ai ? `On · ${d.system.provider} · ${d.system.model}` : "Off: add a key in AI settings"}
          </p>
          <ul className="mt-4 divide-y divide-line text-sm">
            {d.ai.map((r) => (
              <li key={r.feature} className="flex justify-between py-2"><span className="capitalize">{r.feature === "chat" ? "Ask Spendly" : r.feature}</span><span className="num text-ink-2">{r.calls} calls{r.failed ? ` · ${r.failed} failed` : ""}</span></li>
            ))}
            {!d.ai.length && <li className="py-2 text-ink-3">No AI calls yet.</li>}
          </ul>
          {ai.calls > 0 && <p className="mt-3 text-xs text-ink-3">{ai.tokens.toLocaleString()} tokens in total</p>}
        </section>
      </div>
    </div>
  );
}

function UsersTab({ call }) {
  const toast = useToast();
  const [q, setQ] = useState("");
  const [page, setPage] = useState(1);
  const [d, setD] = useState(null);
  const [confirm, setConfirm] = useState(null);
  const [busy, setBusy] = useState(false);
  const load = useCallback(() => call(`/admin/users?q=${encodeURIComponent(q)}&page=${page}`).then(setD).catch(() => {}), [call, q, page]);
  useEffect(() => { const t = setTimeout(load, 250); return () => clearTimeout(t); }, [load]);

  async function toggle(u) {
    await call(`/admin/users/${u.id}`, { method: "PATCH", body: { disabled: !u.disabled } });
    toast(u.disabled ? `${u.name} can sign in again` : `${u.name} is suspended`);
    load();
  }
  async function remove() {
    setBusy(true);
    try {
      await call(`/admin/users/${confirm.id}`, { method: "DELETE" });
      toast(`${confirm.name}'s account and data were deleted`);
      setConfirm(null);
      load();
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-base font-bold">Users{d ? <span className="ml-2 text-sm font-medium text-ink-3">{d.total}</span> : null}</h2>
        <label className="relative w-full sm:w-72">
          <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
          <input className="input pl-9" placeholder="Search name or email" value={q} onChange={(e) => { setQ(e.target.value); setPage(1); }} aria-label="Search users" />
        </label>
      </div>
      <ul className="-mx-5 mt-4 divide-y divide-line border-t border-line sm:hidden">
        {d?.users.map((u) => (
          <li key={u.id} className={`px-5 py-3.5 ${u.disabled ? "bg-rose-50/40" : ""}`}>
            <p className="font-semibold">{u.name}{u.disabled && <span className="ml-2 rounded-full bg-rose-100 px-2 py-0.5 text-[11px] font-semibold text-rose-700">Suspended</span>}</p>
            <p className="truncate text-xs text-ink-3">{u.email}</p>
            <p className="mt-1 text-xs text-ink-3">Joined {prettyDate(u.created_at.slice(0, 10), { full: true })} · {u.expenses} expenses · {u.receipts} receipts</p>
            <div className="mt-2.5 flex gap-2">
              <button type="button" className="btn-ghost h-8 flex-1 px-2.5 text-xs" onClick={() => toggle(u)}>{u.disabled ? <><RotateCcw size={14} /> Restore</> : <><Ban size={14} /> Suspend</>}</button>
              <button type="button" className="btn-ghost h-8 flex-1 px-2.5 text-xs text-rose-700 hover:bg-rose-50" onClick={() => setConfirm(u)}><Trash2 size={14} /> Delete</button>
            </div>
          </li>
        ))}
        {d && !d.users.length && <li className="px-5 py-8 text-center text-sm text-ink-3">No users found.</li>}
      </ul>
      <div className="-mx-5 mt-4 hidden overflow-x-auto sm:block">
        <table className="w-full min-w-[720px] text-sm">
          <thead className="border-y border-line bg-paper text-left text-xs text-ink-3">
            <tr><th className="px-5 py-2.5 font-medium">Name</th><th className="px-3 py-2.5 font-medium">Joined</th><th className="px-3 py-2.5 font-medium">Last seen</th><th className="px-3 py-2.5 text-right font-medium">Expenses</th><th className="px-3 py-2.5 text-right font-medium">Receipts</th><th className="px-5 py-2.5 text-right font-medium">Actions</th></tr>
          </thead>
          <tbody className="divide-y divide-line">
            {d?.users.map((u) => (
              <tr key={u.id} className={u.disabled ? "bg-rose-50/40" : ""}>
                <td className="px-5 py-3">
                  <p className="font-semibold">{u.name}{u.disabled && <span className="ml-2 rounded-full bg-rose-100 px-2 py-0.5 text-[11px] font-semibold text-rose-700">Suspended</span>}</p>
                  <p className="text-xs text-ink-3">{u.email} · {u.currency}</p>
                </td>
                <td className="px-3 py-3 text-ink-2">{prettyDate(u.created_at.slice(0, 10), { full: true })}</td>
                <td className="px-3 py-3 text-ink-2">{u.last_seen ? prettyDate(u.last_seen.slice(0, 10), { full: true }) : "—"}</td>
                <td className="num px-3 py-3 text-right">{u.expenses}</td>
                <td className="num px-3 py-3 text-right">{u.receipts}</td>
                <td className="px-5 py-3">
                  <div className="flex justify-end gap-1.5">
                    <button type="button" className="btn-ghost h-8 px-2.5 text-xs" onClick={() => toggle(u)}>{u.disabled ? <><RotateCcw size={14} /> Restore</> : <><Ban size={14} /> Suspend</>}</button>
                    <button type="button" className="btn-ghost h-8 px-2.5 text-xs text-rose-700 hover:bg-rose-50" onClick={() => setConfirm(u)}><Trash2 size={14} /> Delete</button>
                  </div>
                </td>
              </tr>
            ))}
            {d && !d.users.length && <tr><td colSpan={6} className="px-5 py-8 text-center text-ink-3">No users found.</td></tr>}
          </tbody>
        </table>
      </div>
      {d && d.pages > 1 && (
        <div className="mt-4 flex items-center justify-end gap-2 text-sm">
          <button type="button" className="btn-ghost h-8 px-3" disabled={page <= 1} onClick={() => setPage(page - 1)}>Previous</button>
          <span className="text-ink-3">Page {d.page} of {d.pages}</span>
          <button type="button" className="btn-ghost h-8 px-3" disabled={page >= d.pages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}
      <Sheet open={!!confirm} onClose={() => setConfirm(null)} title="Delete this account?">
        {confirm && (
          <div>
            <p className="text-[15px] text-ink-2"><b className="text-ink">{confirm.name}</b> ({confirm.email}) and all their expenses, budgets, goals, bills and receipt images will be deleted permanently. This can't be undone.</p>
            <div className="mt-6 flex justify-end gap-2">
              <button type="button" className="btn-ghost" onClick={() => setConfirm(null)}>Cancel</button>
              <button type="button" className="btn-danger" onClick={remove} disabled={busy}>{busy && <Loader2 size={16} className="animate-spin" />} Delete permanently</button>
            </div>
          </div>
        )}
      </Sheet>
    </section>
  );
}

const MODELS = { anthropic: "claude-sonnet-5-5", openai: "gpt-4o-mini" };

function AiTab({ call }) {
  const toast = useToast();
  const [s, setS] = useState(null);
  const [f, setF] = useState({ provider: "anthropic", model: "", anthropicKey: "", openaiKey: "" });
  const [busy, setBusy] = useState(false);
  const [test, setTest] = useState(null);
  useEffect(() => {
    call("/admin/settings").then((r) => { setS(r); const pv = r.provider === "openai" ? "openai" : "anthropic"; setF((x) => ({ ...x, provider: pv, model: r.provider === "mock" ? MODELS[pv] : r.model })); }).catch(() => {});
  }, [call]);

  async function save(extra = {}) {
    setBusy(true);
    setTest(null);
    try {
      const body = { provider: f.provider, model: f.model, ...extra };
      if (f.anthropicKey) body.anthropicKey = f.anthropicKey;
      if (f.openaiKey) body.openaiKey = f.openaiKey;
      const r = await call("/admin/settings", { method: "PUT", body });
      setS(r);
      setF((x) => ({ ...x, anthropicKey: "", openaiKey: "", model: r.model }));
      toast("AI settings saved");
    } finally {
      setBusy(false);
    }
  }
  async function runTest() {
    setTest({ busy: true });
    const r = await call("/admin/settings/test", { method: "POST" }).catch((e) => ({ ok: false, message: e.message }));
    setTest(r);
  }

  if (!s) return <Skeleton className="h-80" />;
  const keyRow = (id, label, placeholder) => {
    const current = s[id];
    const src = s.source[id === "anthropicKey" ? "anthropic" : "openai"];
    return (
      <Field label={label} hint={current ? `Current: ${current} (${src === "admin" ? "saved here" : "from Railway variables"})` : "Not set"}>
        <div className="flex gap-2">
          <input type="password" className="input font-mono text-[13px]" placeholder={current ? "Paste a new key to replace it" : placeholder} value={f[id]} onChange={(e) => setF({ ...f, [id]: e.target.value })} autoComplete="off" />
          {src === "admin" && <button type="button" className="btn-ghost shrink-0 px-3 text-rose-700" onClick={() => save({ [id]: null })} title="Remove the saved key"><Trash2 size={16} /></button>}
        </div>
      </Field>
    );
  };

  return (
    <section className="card max-w-2xl p-6">
      <h2 className="flex items-center gap-2 text-base font-bold"><Bot size={18} className="text-brand-600" /> AI settings</h2>
      <p className="mt-1 text-sm text-ink-3">Used for reading receipts, monthly insights and Ask Spendly. Keys are stored encrypted and never shown in full.</p>
      <p className={`mt-4 inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${s.enabled ? "bg-brand-50 text-brand-800" : "bg-rose-50 text-rose-700"}`}>
        {s.enabled ? <CheckCircle2 size={14} /> : <XCircle size={14} />} {s.enabled ? `AI is on · ${s.provider} · ${s.model}` : "AI is off"}
      </p>
      <div className="mt-6 space-y-5">
        <Field label="Provider">
          <div className="grid grid-cols-2 gap-2">
            {[["anthropic", "Anthropic (Claude)"], ["openai", "OpenAI"]].map(([v, l]) => (
              <button key={v} type="button" onClick={() => setF({ ...f, provider: v, model: MODELS[v] })} className={`rounded-xl border px-3 py-2.5 text-sm font-semibold ${f.provider === v ? "border-brand-600 bg-brand-50 text-brand-800" : "border-line text-ink-2 hover:bg-paper"}`}>{l}</button>
            ))}
          </div>
        </Field>
        <Field label="Model" hint={`Default: ${MODELS[f.provider]}`}><input className="input font-mono text-[13px]" value={f.model} onChange={(e) => setF({ ...f, model: e.target.value })} /></Field>
        {keyRow("anthropicKey", "Anthropic API key", "sk-ant-…")}
        {keyRow("openaiKey", "OpenAI API key", "sk-…")}
      </div>
      <div className="mt-6 flex flex-wrap items-center gap-2">
        <button type="button" className="btn-primary" onClick={() => save()} disabled={busy}>{busy && <Loader2 size={16} className="animate-spin" />} Save</button>
        <button type="button" className="btn-ghost" onClick={runTest} disabled={test?.busy}>{test?.busy ? <Loader2 size={16} className="animate-spin" /> : <KeyRound size={16} />} Test connection</button>
      </div>
      {test && !test.busy && <p className={`mt-4 rounded-xl px-3 py-2 text-sm ${test.ok ? "bg-brand-50 text-brand-800" : "bg-rose-50 text-rose-700"}`}>{test.message}</p>}
    </section>
  );
}

const TABS = [["overview", "Overview", BarChart3], ["users", "Users", Users], ["ai", "AI settings", Bot]];

export default function Admin() {
  useNoIndex();
  const [token, setToken] = useState(readToken);
  const [tab, setTab] = useState("overview");
  const toast = useToast();
  const signOut = useCallback(() => { writeToken(""); setToken(""); }, []);
  const call = useCallback(async (path, opts = {}) => {
    try {
      return await api(path, { ...opts, token });
    } catch (e) {
      if (e.status === 401) signOut();
      else toast(e.message, "error");
      throw e;
    }
  }, [token, signOut, toast]);

  if (!token) return <Login onDone={setToken} />;
  return (
    <div className="min-h-screen bg-paper">
      <header className="sticky top-0 z-30 border-b border-line bg-white/90 backdrop-blur">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3"><Logo /><span className="rounded-full bg-ink px-2 py-0.5 text-[11px] font-semibold text-white">Admin</span></div>
          <button type="button" className="btn-ghost h-9 px-3 text-sm" onClick={signOut}><LogOut size={16} /> Sign out</button>
        </div>
        <nav className="mx-auto flex max-w-6xl gap-1 overflow-x-auto px-4 sm:px-6">
          {TABS.map(([id, label, Icon]) => (
            <button key={id} type="button" onClick={() => setTab(id)} className={`flex shrink-0 items-center gap-2 border-b-2 px-3 py-2.5 text-sm font-semibold ${tab === id ? "border-brand-600 text-brand-800" : "border-transparent text-ink-3 hover:text-ink"}`}><Icon size={16} /> {label}</button>
          ))}
        </nav>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-6 sm:px-6">
        {tab === "overview" && <Overview call={call} />}
        {tab === "users" && <UsersTab call={call} />}
        {tab === "ai" && <AiTab call={call} />}
      </main>
    </div>
  );
}
