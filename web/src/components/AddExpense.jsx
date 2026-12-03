import { AnimatePresence, motion } from "framer-motion";
import { AlertTriangle, Camera, ChevronDown, FileImage, Keyboard, Loader2, ScanLine, Sparkles, Trash2 } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { api } from "../lib/api";
import { PAYMENT_METHODS, todayISO, toMajor } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { prepareReceipt } from "../lib/image";
import { useSession } from "../lib/session";
import { useToast } from "../lib/toast";
import { Field, Sheet } from "./ui";

const blank = () => ({ amount: "", date: todayISO(), merchant: "", categoryId: null, paymentMethod: "cash", note: "", items: [] });

function CategoryPicker({ value, onChange, highlight }) {
  const { categories } = useSession();
  return (
    <div className={`grid grid-cols-4 gap-2 rounded-2xl p-1 sm:grid-cols-5 ${highlight ? "ring-2 ring-sun-500/60" : ""}`}>
      {categories.filter((c) => !c.archived).map((c) => (
        <button key={c.id} type="button" onClick={() => onChange(c.id)}
          className={`flex flex-col items-center gap-1.5 rounded-xl border px-1 py-2.5 text-[11px] font-medium leading-tight transition ${value === c.id ? "border-brand-500 bg-brand-50 text-brand-800" : "border-transparent text-ink-2 hover:bg-paper"}`}>
          <CategoryIcon category={c} size={32} />
          <span className="line-clamp-2 text-center">{c.name}</span>
        </button>
      ))}
    </div>
  );
}

/** Add or edit an expense: scan a receipt / payment screenshot, or type it in. */
export default function AddExpense({ open, onClose, editing }) {
  const { features, currency, refresh } = useSession();
  const toast = useToast();
  const [mode, setMode] = useState("choose"); // choose | scanning | form
  const [form, setForm] = useState(blank);
  const [scan, setScan] = useState(null); // { fileId, receiptUrl, confidence, warnings, message, preview }
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [showItems, setShowItems] = useState(false);
  const fileRef = useRef(null);
  const camRef = useRef(null);

  useEffect(() => {
    if (!open) return;
    setError("");
    setShowItems(false);
    if (editing) {
      setForm({ ...blank(), ...editing, amount: toMajor(editing.amount), items: editing.items || [] });
      setScan(editing.receiptUrl ? { receiptUrl: editing.receiptUrl } : null);
      setMode("form");
    } else {
      setForm(blank());
      setScan(null);
      setMode("choose");
    }
  }, [open, editing]);

  const set = (k) => (v) => setForm((f) => ({ ...f, [k]: v?.target ? v.target.value : v }));
  const low = (k) => scan?.confidence && typeof scan.confidence[k] === "number" && scan.confidence[k] < 0.75;

  async function onFile(e) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setError("");
    setMode("scanning");
    try {
      const blob = await prepareReceipt(file);
      const preview = URL.createObjectURL(blob);
      const fd = new FormData();
      fd.append("file", blob, "receipt.jpg");
      const r = await api("/receipts", { method: "POST", form: fd });
      setScan({ fileId: r.fileId, receiptUrl: r.receiptUrl, preview, confidence: r.draft?.confidence, warnings: r.warnings || [], message: r.message });
      if (r.draft) {
        setForm({ ...blank(), ...r.draft, amount: String(r.draft.amount ?? ""), note: "", items: (r.draft.items || []).map((i) => ({ ...i, amount: Math.round(Number(i.amount) * 100) })) });
      } else setForm(blank());
      setMode("form");
    } catch (err) {
      setError(err.message);
      setMode("choose");
    }
  }

  async function save(e) {
    e.preventDefault();
    setBusy(true);
    setError("");
    const body = { ...form, fileId: scan?.fileId, items: (form.items || []).map((i) => ({ name: i.name, qty: i.qty, amount: Number(i.amount) / 100 })) };
    try {
      if (editing?.id) await api(`/expenses/${editing.id}`, { method: "PATCH", body });
      else await api("/expenses", { method: "POST", body });
      toast(editing ? "Expense updated" : "Expense added");
      refresh();
      onClose();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!editing?.id) return;
    setBusy(true);
    try {
      await api(`/expenses/${editing.id}`, { method: "DELETE" });
      toast("Expense deleted");
      refresh();
      onClose();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  const title = editing ? "Edit expense" : mode === "form" && scan ? "Check the details" : "Add expense";

  return (
    <Sheet open={open} onClose={onClose} title={title} wide={mode === "form" && Boolean(scan?.preview || scan?.receiptUrl)}>
      <input ref={fileRef} type="file" accept="image/*,application/pdf,.pdf,.heic" className="hidden" onChange={onFile} />
      <input ref={camRef} type="file" accept="image/*" capture="environment" className="hidden" onChange={onFile} />

      <AnimatePresence mode="wait">
        {mode === "choose" && (
          <motion.div key="choose" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            <div className="rounded-2xl bg-gradient-to-br from-brand-800 to-brand-900 p-5 text-white">
              <div className="flex items-center gap-2 text-sm font-semibold text-brand-200"><Sparkles size={16} /> Smart scan</div>
              <p className="mt-1.5 text-[15px] leading-relaxed text-white/85">Snap a receipt or upload a screenshot of a bank, card or wallet payment. Spendly fills in the amount, shop, date and category for you.</p>
              <div className="mt-4 grid grid-cols-2 gap-2">
                <button type="button" className="btn bg-white text-brand-900 hover:bg-brand-50" onClick={() => camRef.current?.click()}><Camera size={17} /> Take photo</button>
                <button type="button" className="btn border border-white/25 bg-white/10 text-white hover:bg-white/15" onClick={() => fileRef.current?.click()}><FileImage size={17} /> Upload file</button>
              </div>
              {!features.ai && <p className="mt-3 text-xs text-white/60">Automatic reading isn't switched on yet, so you'll fill in the details yourself.</p>}
            </div>
            <button type="button" className="mt-3 flex w-full items-center gap-3 rounded-2xl border border-line p-4 text-left hover:bg-paper" onClick={() => setMode("form")}>
              <span className="grid h-10 w-10 place-items-center rounded-xl bg-paper text-ink-2"><Keyboard size={19} /></span>
              <span>
                <span className="block text-[15px] font-semibold">Type it in</span>
                <span className="block text-sm text-ink-3">For cash spending without a receipt</span>
              </span>
            </button>
            {error && <p className="mt-3 text-sm text-rose-700">{error}</p>}
          </motion.div>
        )}

        {mode === "scanning" && (
          <motion.div key="scan" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="flex flex-col items-center py-10 text-center">
            <div className="relative h-40 w-32 overflow-hidden rounded-xl border-2 border-dashed border-brand-400 bg-brand-50">
              <div className="absolute inset-x-3 top-4 space-y-2">
                {[70, 90, 55, 80, 65, 85, 40].map((w, i) => <div key={i} className="h-1.5 rounded bg-brand-200" style={{ width: `${w}%` }} />)}
              </div>
              <div className="scan-line absolute inset-x-0 top-2 h-3 bg-gradient-to-b from-transparent via-brand-400/70 to-transparent" />
            </div>
            <p className="mt-5 flex items-center gap-2 font-semibold"><ScanLine size={18} className="text-brand-600" /> Reading your receipt…</p>
            <p className="mt-1 text-sm text-ink-3">This usually takes a few seconds.</p>
          </motion.div>
        )}

        {mode === "form" && (
          <motion.form key="form" onSubmit={save} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}
            className={scan?.preview || scan?.receiptUrl ? "grid gap-5 sm:grid-cols-[200px_1fr]" : ""}>
            {(scan?.preview || scan?.receiptUrl) && (
              <a href={scan.preview || scan.receiptUrl} target="_blank" rel="noreferrer" className="block self-start overflow-hidden rounded-2xl border border-line bg-paper">
                <img src={scan.preview || scan.receiptUrl} alt="Receipt" className="max-h-56 w-full object-contain sm:max-h-[420px]" />
              </a>
            )}
            <div className="space-y-4">
              {scan?.confidence && (
                <div className="flex items-start gap-2 rounded-xl bg-brand-50 p-3 text-sm text-brand-800">
                  <Sparkles size={16} className="mt-0.5 shrink-0" />
                  <span>We've filled this in from your receipt. Fields with an amber outline need a quick check.</span>
                </div>
              )}
              {(scan?.warnings || []).concat(scan?.message ? [scan.message] : []).map((w) => (
                <div key={w} className="flex items-start gap-2 rounded-xl bg-sun-100 p-3 text-sm text-sun-700"><AlertTriangle size={16} className="mt-0.5 shrink-0" />{w}</div>
              ))}

              <Field label={`Amount (${currency})`}>
                <input className={`input num h-14 text-2xl font-bold ${low("total") ? "border-sun-500 ring-4 ring-sun-100" : ""}`} inputMode="decimal" placeholder="0" value={form.amount} onChange={set("amount")} autoFocus={!scan} required />
              </Field>
              <div className="grid grid-cols-2 gap-3">
                <Field label="Shop or payee">
                  <input className={`input ${low("merchant") ? "border-sun-500 ring-4 ring-sun-100" : ""}`} placeholder="e.g. Imtiaz" value={form.merchant || ""} onChange={set("merchant")} />
                </Field>
                <Field label="Date">
                  <input type="date" className={`input ${low("date") ? "border-sun-500 ring-4 ring-sun-100" : ""}`} value={form.date} max={todayISO()} onChange={set("date")} required />
                </Field>
              </div>
              <div>
                <span className="label">Category</span>
                <CategoryPicker value={form.categoryId} onChange={set("categoryId")} highlight={low("category")} />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <Field label="Paid with">
                  <select className="input" value={form.paymentMethod} onChange={set("paymentMethod")}>
                    {PAYMENT_METHODS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                  </select>
                </Field>
                <Field label="Note (optional)">
                  <input className="input" placeholder="Anything to remember" value={form.note || ""} onChange={set("note")} />
                </Field>
              </div>

              {form.items?.length > 0 && (
                <div className="rounded-xl border border-line">
                  <button type="button" onClick={() => setShowItems((s) => !s)} className="flex w-full items-center justify-between px-3.5 py-3 text-sm font-semibold">
                    {form.items.length} item{form.items.length === 1 ? "" : "s"} on this receipt
                    <ChevronDown size={16} className={`transition ${showItems ? "rotate-180" : ""}`} />
                  </button>
                  {showItems && (
                    <ul className="divide-y divide-line border-t border-line text-sm">
                      {form.items.map((i, k) => (
                        <li key={k} className="flex justify-between gap-3 px-3.5 py-2">
                          <span className="text-ink-2">{i.qty > 1 ? `${i.qty} × ` : ""}{i.name}</span>
                          <span className="num font-medium">{(Number(i.amount) / 100).toLocaleString("en-US")}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              )}

              {error && <p className="text-sm text-rose-700" role="alert">{error}</p>}
              <div className="flex gap-2 pt-1">
                {editing?.id && <button type="button" className="btn-ghost text-rose-700" onClick={remove} disabled={busy} aria-label="Delete expense"><Trash2 size={17} /></button>}
                {!editing && <button type="button" className="btn-ghost" onClick={() => setMode("choose")}>Back</button>}
                <button type="submit" className="btn-primary flex-1" disabled={busy}>{busy && <Loader2 size={17} className="animate-spin" />}{editing ? "Save changes" : "Save expense"}</button>
              </div>
            </div>
          </motion.form>
        )}
      </AnimatePresence>
    </Sheet>
  );
}
