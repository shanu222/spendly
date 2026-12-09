import { BarChart3, Ban, Bot, Mail, MailCheck, Smartphone, CheckCircle2, Loader2, LogOut, RotateCcw, Search, Trash2, Users, XCircle } from "lucide-react";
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

function AiTab({ call }) {
  const toast = useToast();
  const [keys, setKeys] = useState(null);
  const [key, setKey] = useState("");
  const [model, setModel] = useState("");
  const [showModel, setShowModel] = useState(false);
  const [busy, setBusy] = useState("");
  const [err, setErr] = useState("");
  const [editing, setEditing] = useState(null);

  useEffect(() => { call("/admin/ai").then((r) => setKeys(r.keys)).catch(() => {}); }, [call]);

  async function add(e) {
    e.preventDefault();
    setBusy("add");
    setErr("");
    try {
      const r = await api("/admin/ai/keys", { method: "POST", body: { key, model }, token: call.token });
      setKeys(r.keys);
      setKey(""); setModel(""); setShowModel(false);
      toast("Key added and working");
    } catch (x) {
      if (x.status === 401) call.signOut(); else setErr(x.message);
    } finally {
      setBusy("");
    }
  }
  const act = (id, path, opts, done) => async () => {
    setBusy(id);
    try {
      const r = await call(`/admin/ai/keys/${id}${path}`, opts);
      setKeys(r.keys);
      if (done) toast(typeof done === "function" ? done(r) : done, r.ok === false ? "error" : undefined);
    } catch { /* toast shown by call() */ } finally { setBusy(""); }
  };

  if (!keys) return <Skeleton className="h-80" />;
  const own = keys.filter((k) => !k.fromServer);
  return (
    <div className="max-w-3xl space-y-5">
      <section className="card p-6">
        <h2 className="flex items-center gap-2 text-base font-bold"><Bot size={18} className="text-brand-600" /> AI keys</h2>
        <p className="mt-1 text-sm text-ink-3">Paste an API key from any supported provider. Spendly finds the provider and a suitable model by itself, checks the key works, and uses your keys in order: if one stops working, the next one takes over.</p>
        <form onSubmit={add} className="mt-5">
          <div className="flex flex-col gap-2 sm:flex-row">
            <input type="password" className="input font-mono text-[13px]" placeholder="Paste API key" value={key} onChange={(e) => setKey(e.target.value)} autoComplete="off" aria-label="API key" required />
            <button type="submit" className="btn-primary shrink-0" disabled={busy === "add" || !key.trim()}>{busy === "add" ? <><Loader2 size={16} className="animate-spin" /> Checking…</> : "Add key"}</button>
          </div>
          {showModel ? (
            <input className="input mt-2 font-mono text-[13px]" placeholder="Model name (optional), e.g. gpt-4o-mini" value={model} onChange={(e) => setModel(e.target.value)} aria-label="Model" />
          ) : (
            <button type="button" className="mt-2 text-xs font-medium text-ink-3 hover:text-ink" onClick={() => setShowModel(true)}>Use a specific model (optional)</button>
          )}
          {err && <p className="mt-3 rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
        </form>
        <p className="mt-4 text-xs text-ink-3">Works with Anthropic (Claude), OpenAI, Google Gemini, Groq, OpenRouter, xAI (Grok) and DeepSeek.</p>
      </section>

      <section className="card p-2 sm:p-3">
        {keys.length === 0 && <p className="px-4 py-8 text-center text-sm text-ink-3">No keys yet. Receipt reading and AI tips are off until you add one.</p>}
        <ul className="divide-y divide-line">
          {keys.map((k, i) => {
            const st = k.status;
            const idx = own.findIndex((x) => x.id === k.id);
            return (
              <li key={k.id} className="px-3 py-4 sm:px-4">
                <div className="flex flex-wrap items-start gap-3">
                  <span className="grid h-8 w-8 shrink-0 place-items-center rounded-lg bg-paper text-sm font-bold text-ink-2">{i + 1}</span>
                  <div className="min-w-0 flex-1">
                    <p className="font-semibold">{k.providerName}{i === 0 && <span className="ml-2 rounded-full bg-brand-50 px-2 py-0.5 text-[11px] font-semibold text-brand-800">Used first</span>}</p>
                    <p className="mt-0.5 break-all font-mono text-xs text-ink-3">{k.key} · {k.model}</p>
                    <p className={`mt-1.5 flex flex-wrap items-center gap-x-1.5 text-xs font-medium ${st == null ? "text-ink-3" : st.ok ? "text-brand-700" : "text-rose-700"}`}>
                      {st == null ? "Not tested yet" : st.ok ? <><CheckCircle2 size={13} /> Working</> : <><XCircle size={13} /> {st.error}</>}
                      {!k.images && <span className="text-ink-3"> · text only, skipped for receipt photos</span>}
                      {k.fromServer && <span className="text-ink-3"> · from server variables</span>}
                    </p>
                    {editing === k.id && (
                      <form className="mt-3 flex gap-2" onSubmit={(e) => { e.preventDefault(); act(k.id, "", { method: "PATCH", body: { model: e.target.model.value } }, "Model updated")().then(() => setEditing(null)); }}>
                        <input name="model" className="input h-9 font-mono text-[13px]" defaultValue={k.model} aria-label="Model" />
                        <button type="submit" className="btn-primary h-9 shrink-0 px-3 text-sm" disabled={busy === k.id}>Save</button>
                      </form>
                    )}
                  </div>
                  <div className="flex basis-full items-center gap-1 pl-11 sm:basis-auto sm:pl-0">
                    <button type="button" className="btn-ghost h-8 px-2.5 text-xs" onClick={act(k.id, "/test", { method: "POST" }, (r) => (r.ok ? "Key is working" : r.message))} disabled={busy === k.id}>{busy === k.id ? <Loader2 size={14} className="animate-spin" /> : "Test"}</button>
                    {!k.fromServer && (
                      <>
                        <button type="button" className="btn-ghost h-8 px-2 text-xs" title="Move up" onClick={act(k.id, "", { method: "PATCH", body: { move: "up" } })} disabled={idx <= 0}>↑</button>
                        <button type="button" className="btn-ghost h-8 px-2 text-xs" title="Move down" onClick={act(k.id, "", { method: "PATCH", body: { move: "down" } })} disabled={idx === own.length - 1}>↓</button>
                        <button type="button" className="btn-ghost h-8 px-2 text-xs" onClick={() => setEditing(editing === k.id ? null : k.id)}>Model</button>
                        <button type="button" className="btn-ghost h-8 px-2 text-rose-700 hover:bg-rose-50" title="Remove key" onClick={act(k.id, "", { method: "DELETE" }, "Key removed")}><Trash2 size={15} /></button>
                      </>
                    )}
                  </div>
                </div>
              </li>
            );
          })}
        </ul>
      </section>
    </div>
  );
}

function EmailTab({ call }) {
  const toast = useToast();
  const [s, setS] = useState(null);
  const [to, setTo] = useState("");
  const [testing, setTesting] = useState(false);
  const [testErr, setTestErr] = useState("");
  const [email, setEmail] = useState("");
  const [confirming, setConfirming] = useState(false);
  const load = useCallback(() => call("/admin/mail").then(setS).catch(() => {}), [call]);
  useEffect(() => { load(); }, [load]);

  async function test(e) {
    e.preventDefault();
    setTesting(true); setTestErr("");
    try {
      await call("/admin/mail/test", { method: "POST", body: { to } });
      toast(`Test email sent to ${to}. Check the inbox and Spam.`);
    } catch (x) {
      setTestErr(x.message);
    } finally {
      setTesting(false); load();
    }
  }
  async function confirmEmail(e) {
    e.preventDefault();
    setConfirming(true);
    try {
      const r = await call("/admin/confirm-email", { method: "POST", body: { email } });
      toast(r.already ? `${email} was already confirmed` : `${email} is confirmed. They can now tap "I've confirmed my email" or sign in.`);
      setEmail("");
    } catch (x) {
      toast(x.message);
    } finally {
      setConfirming(false);
    }
  }

  const Row = ({ ok, label, value }) => (
    <li className="flex items-start gap-2.5 py-2">
      {ok ? <CheckCircle2 size={18} className="mt-0.5 shrink-0 text-brand-600" /> : <XCircle size={18} className="mt-0.5 shrink-0 text-rose-600" />}
      <div><p className="font-semibold">{label}</p>{value && <p className="text-sm text-ink-3">{value}</p>}</div>
    </li>
  );

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      <section className="card p-5">
        <h2 className="flex items-center gap-2 text-base font-bold"><Mail size={18} /> Email sending</h2>
        {!s ? <Skeleton className="mt-4 h-24" /> : (
          <>
            <ul className="mt-2 divide-y divide-line">
              <Row ok={s.resendKey} label="Resend API key" value={s.resendKey ? "Set on Railway" : "Add RESEND_API_KEY on Railway"} />
              <Row ok={s.firebaseAdmin} label="Firebase service account" value={s.firebaseAdmin ? "Set on Railway" : "Add FIREBASE_SERVICE_ACCOUNT on Railway"} />
              <Row ok={!s.last} label="Sender" value={s.from} />
            </ul>
            {s.last && (
              <div className="mt-3 rounded-xl bg-rose-50 p-3 text-sm text-rose-800">
                <p className="font-semibold">Last problem: {s.last.where}, {new Date(s.last.at).toLocaleString()}</p>
                <p className="mt-1 break-words font-mono text-xs">{s.last.message}</p>
              </div>
            )}
            <form onSubmit={test} className="mt-4">
              <Field label="Send a test email to">
                <div className="flex gap-2">
                  <input type="email" className="input" value={to} onChange={(e) => setTo(e.target.value)} placeholder="you@gmail.com" required />
                  <button className="btn-primary shrink-0" disabled={testing}>{testing && <Loader2 size={16} className="animate-spin" />} Send test</button>
                </div>
              </Field>
              {testErr && <p className="mt-2 break-words rounded-xl bg-rose-50 p-3 font-mono text-xs text-rose-800">{testErr}</p>}
            </form>
          </>
        )}
      </section>
      <section className="card p-5">
        <h2 className="flex items-center gap-2 text-base font-bold"><MailCheck size={18} /> Confirm a user's email</h2>
        <p className="mt-2 text-sm text-ink-3">If someone signed up with email and the confirmation email didn't reach them, confirm their address here. They can then tap "I've confirmed my email" or sign in normally.</p>
        <form onSubmit={confirmEmail} className="mt-4 flex gap-2">
          <input type="email" className="input" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email they signed up with" required aria-label="Email to confirm" />
          <button className="btn-primary shrink-0" disabled={confirming}>{confirming && <Loader2 size={16} className="animate-spin" />} Confirm</button>
        </form>
      </section>
    </div>
  );
}

function AppTab({ call }) {
  const toast = useToast();
  const [ads, setAds] = useState(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { call("/admin/app").then((r) => setAds(r.adsEnabled)).catch(() => {}); }, [call]);
  async function toggle() {
    setBusy(true);
    try {
      const r = await call("/admin/app", { method: "PUT", body: { adsEnabled: !ads } });
      setAds(r.adsEnabled);
      toast(r.adsEnabled ? "Ads are on in the Android app" : "Ads are off in the Android app");
    } finally { setBusy(false); }
  }
  return (
    <section className="card max-w-2xl p-5">
      <h2 className="flex items-center gap-2 text-base font-bold"><Smartphone size={18} /> Android app</h2>
      {ads === null ? <Skeleton className="mt-4 h-16" /> : (
        <div className="mt-4 flex items-center justify-between gap-4">
          <div>
            <p className="font-semibold">Show ads</p>
            <p className="text-sm text-ink-3">Two small native ads (Home and Insights) and one banner at the end of the Spending list. Changes reach phones the next time people open the app. The web app has no ads.</p>
          </div>
          <button type="button" role="switch" aria-checked={ads} onClick={toggle} disabled={busy}
            className={`relative h-7 w-12 shrink-0 rounded-full transition ${ads ? "bg-brand-600" : "bg-line"}`}>
            <span className={`absolute top-1 h-5 w-5 rounded-full bg-white shadow transition-all ${ads ? "left-6" : "left-1"}`} />
          </button>
        </div>
      )}
    </section>
  );
}

const TABS = [["overview", "Overview", BarChart3], ["users", "Users", Users], ["ai", "AI settings", Bot], ["email", "Email", Mail], ["app", "Android app", Smartphone]];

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
  call.token = token;
  call.signOut = signOut;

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
        {tab === "email" && <EmailTab call={call} />}
        {tab === "app" && <AppTab call={call} />}
      </main>
    </div>
  );
}
