import { Download, EyeOff, LogOut, Plus } from "lucide-react";
import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Field, PageHeader } from "../components/ui";
import { api, download } from "../lib/api";
import { CURRENCIES, toMajor } from "../lib/format";
import { CategoryIcon, ICONS } from "../lib/icons";
import { auth, resetPassword } from "../lib/firebase";
import { useSession } from "../lib/session";
import { useToast } from "../lib/toast";

const COLORS = ["#16A34A", "#F97316", "#0EA5E9", "#EAB308", "#8B5CF6", "#EC4899", "#EF4444", "#6366F1", "#14B8A6", "#64748B"];

function Section({ title, text, children }) {
  return (
    <section className="card grid gap-5 p-5 md:grid-cols-[240px_1fr] md:p-6">
      <div>
        <h2 className="text-base font-bold">{title}</h2>
        {text && <p className="mt-1 text-sm text-ink-3">{text}</p>}
      </div>
      <div>{children}</div>
    </section>
  );
}

export default function Settings() {
  const { user, setUser, categories, reloadCategories, signOut, refresh } = useSession();
  const toast = useToast();
  const navigate = useNavigate();
  const [p, setP] = useState({ name: user.name, currency: user.currency, monthlyIncome: toMajor(user.monthlyIncome) });
  const [resetSent, setResetSent] = useState(false);
  const [cat, setCat] = useState({ name: "", icon: "circle", color: COLORS[0] });

  async function saveProfile(e) {
    e.preventDefault();
    try {
      const r = await api("/me", { method: "PATCH", body: p });
      setUser(r.user);
      refresh();
      toast("Profile saved");
    } catch (x) { toast(x.message, "error"); }
  }
  async function sendReset() {
    try {
      await resetPassword(user.email);
      setResetSent(true);
      toast("Reset link sent to your email");
    } catch { toast("Couldn't send the email. Please try again.", "error"); }
  }
  async function addCategory(e) {
    e.preventDefault();
    try {
      await api("/categories", { method: "POST", body: cat });
      setCat({ name: "", icon: "circle", color: COLORS[0] });
      await reloadCategories();
      toast("Category added");
    } catch (x) { toast(x.message, "error"); }
  }
  async function toggleArchive(c) {
    await api(`/categories/${c.id}`, { method: "PATCH", body: { archived: !c.archived } });
    await reloadCategories();
  }
  async function deleteAccount() {
    if (!window.confirm("Delete your account and all your data, including receipts? This can't be undone.")) return;
    try {
      await api("/me", { method: "DELETE" });
    } catch { toast("Couldn't delete your account. Please try again.", "error"); return; }
    await auth.currentUser?.delete().catch(() => {});
    signOut();
    navigate("/");
  }

  return (
    <div className="space-y-5">
      <PageHeader title="Settings" />
      <Section title="Profile" text="Your income is used to work out what's safe to spend each day.">
        <form onSubmit={saveProfile} className="grid gap-4 sm:grid-cols-2">
          <Field label="Name"><input className="input" value={p.name} onChange={(e) => setP({ ...p, name: e.target.value })} /></Field>
          <Field label="Email"><input className="input bg-paper" value={user.email} disabled /></Field>
          <Field label="Currency"><select className="input" value={p.currency} onChange={(e) => setP({ ...p, currency: e.target.value })}>{CURRENCIES.map(([c, n]) => <option key={c} value={c}>{c} · {n}</option>)}</select></Field>
          <Field label="Monthly income (after tax)"><input className="input num" inputMode="decimal" value={p.monthlyIncome} onChange={(e) => setP({ ...p, monthlyIncome: e.target.value })} /></Field>
          <div className="sm:col-span-2"><button type="submit" className="btn-primary">Save profile</button></div>
        </form>
      </Section>

      <Section title="Categories" text="Hide categories you don't use. Hidden ones keep their history.">
        <ul className="grid gap-2 sm:grid-cols-2">
          {categories.map((c) => (
            <li key={c.id} className={`flex items-center gap-3 rounded-xl border border-line p-2.5 ${c.archived ? "opacity-50" : ""}`}>
              <CategoryIcon category={c} size={34} />
              <span className="flex-1 truncate text-sm font-medium">{c.name}</span>
              <button type="button" onClick={() => toggleArchive(c)} className="rounded-lg px-2 py-1 text-xs font-semibold text-ink-3 hover:bg-paper">{c.archived ? "Show" : <EyeOff size={15} aria-label="Hide" />}</button>
            </li>
          ))}
        </ul>
        <form onSubmit={addCategory} className="mt-4 rounded-xl bg-paper p-4">
          <p className="mb-3 text-sm font-semibold">New category</p>
          <input className="input" placeholder="Name, e.g. Pets" value={cat.name} onChange={(e) => setCat({ ...cat, name: e.target.value })} required />
          <div className="mt-3 flex flex-wrap gap-1.5">
            {Object.keys(ICONS).filter((k) => !["circle-help", "circle-dashed"].includes(k)).map((k) => {
              const I = ICONS[k];
              return <button key={k} type="button" onClick={() => setCat({ ...cat, icon: k })} className={`grid h-9 w-9 place-items-center rounded-lg border ${cat.icon === k ? "border-brand-500 bg-white" : "border-transparent"}`} aria-label={k}><I size={17} /></button>;
            })}
          </div>
          <div className="mt-3 flex gap-1.5">
            {COLORS.map((c) => <button key={c} type="button" onClick={() => setCat({ ...cat, color: c })} className={`h-7 w-7 rounded-full ring-offset-2 ${cat.color === c ? "ring-2 ring-ink" : ""}`} style={{ background: c }} aria-label={`Colour ${c}`} />)}
          </div>
          <button type="submit" className="btn-primary mt-4"><Plus size={16} /> Add category</button>
        </form>
      </Section>

      <Section title="Sign-in" text={user.provider === "google.com" ? "You sign in with your Google account." : "You sign in with your email and password."}>
        {user.provider === "google.com" ? (
          <p className="text-sm text-ink-2">Signed in as <b>{user.email}</b>. Manage your password in your Google account.</p>
        ) : (
          <div>
            <p className="text-sm text-ink-2">To change your password, we'll email a secure link to <b>{user.email}</b>.</p>
            <button type="button" className="btn-ghost mt-3" onClick={sendReset} disabled={resetSent}>{resetSent ? "Link sent, check your inbox" : "Email me a reset link"}</button>
          </div>
        )}
      </Section>

      <Section title="Your data" text="Download everything, or delete your account and receipts permanently.">
        <div className="flex flex-wrap gap-2">
          <button type="button" className="btn-ghost" onClick={() => download("/expenses/export.csv", "spendly-expenses.csv")}><Download size={16} /> Export all expenses (CSV)</button>
          <button type="button" className="btn-ghost" onClick={() => { signOut(); navigate("/"); }}><LogOut size={16} /> Sign out</button>
          <button type="button" className="btn-ghost text-rose-700" onClick={deleteAccount}>Delete account</button>
        </div>
      </Section>
    </div>
  );
}
