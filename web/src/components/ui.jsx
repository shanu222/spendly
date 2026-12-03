import { AnimatePresence, motion } from "framer-motion";
import { ChevronLeft, ChevronRight, X } from "lucide-react";
import { useEffect } from "react";
import { monthLabel, shiftMonth, thisMonth } from "../lib/format";

export function Logo({ light = false, className = "" }) {
  return (
    <span className={`inline-flex items-center gap-2 font-display text-[19px] font-extrabold tracking-tight ${light ? "text-white" : "text-ink"} ${className}`}>
      <img src="/icon.svg" alt="" className="h-8 w-8" />
      Spendly
    </span>
  );
}

/** Bottom sheet on phones, centred dialog on larger screens. */
export function Sheet({ open, onClose, title, children, wide = false }) {
  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => { document.removeEventListener("keydown", onKey); document.body.style.overflow = prev; };
  }, [open, onClose]);
  return (
    <AnimatePresence>
      {open && (
        <motion.div className="fixed inset-0 z-[60] flex items-end justify-center bg-ink/40 backdrop-blur-[2px] sm:items-center sm:p-6" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onMouseDown={onClose}>
          <motion.div
            role="dialog" aria-modal="true" aria-label={title}
            className={`max-h-[92vh] w-full overflow-y-auto rounded-t-[28px] bg-white shadow-lift sm:rounded-3xl ${wide ? "sm:max-w-3xl" : "sm:max-w-lg"}`}
            initial={{ y: 40, opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: 30, opacity: 0 }} transition={{ type: "spring", damping: 28, stiffness: 320 }}
            onMouseDown={(e) => e.stopPropagation()}
          >
            <div className="sticky top-0 z-10 flex items-center justify-between border-b border-line bg-white/95 px-5 py-4 backdrop-blur">
              <h2 className="text-lg font-bold">{title}</h2>
              <button type="button" onClick={onClose} className="grid h-9 w-9 place-items-center rounded-full text-ink-3 hover:bg-paper" aria-label="Close"><X size={19} /></button>
            </div>
            <div className="p-5 safe-bottom">{children}</div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

export function MonthPicker({ value, onChange }) {
  const isCurrent = value >= thisMonth();
  return (
    <div className="inline-flex items-center rounded-xl border border-line bg-white p-1 shadow-card">
      <button type="button" className="grid h-8 w-8 place-items-center rounded-lg text-ink-2 hover:bg-paper" onClick={() => onChange(shiftMonth(value, -1))} aria-label="Previous month"><ChevronLeft size={17} /></button>
      <span className="min-w-[118px] text-center text-sm font-semibold">{monthLabel(value)}</span>
      <button type="button" className="grid h-8 w-8 place-items-center rounded-lg text-ink-2 hover:bg-paper disabled:opacity-30" disabled={isCurrent} onClick={() => onChange(shiftMonth(value, 1))} aria-label="Next month"><ChevronRight size={17} /></button>
    </div>
  );
}

export function Bar({ value, max, color = "#12A67A", height = 8 }) {
  const p = max > 0 ? Math.min(100, (value / max) * 100) : 0;
  const over = max > 0 && value > max;
  return (
    <div className="w-full overflow-hidden rounded-full bg-paper" style={{ height }}>
      <motion.div className="h-full rounded-full" style={{ background: over ? "#E5484D" : p > 85 ? "#F5A524" : color }} initial={{ width: 0 }} animate={{ width: `${p}%` }} transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }} />
    </div>
  );
}

export function Ring({ value, max, size = 132, stroke = 12, children }) {
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const p = max > 0 ? Math.min(1, value / max) : 0;
  const color = max > 0 && value > max ? "#E5484D" : p > 0.85 ? "#F5A524" : "#12A67A";
  return (
    <div className="relative" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="#EEF1EC" strokeWidth={stroke} />
        <motion.circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke={color} strokeWidth={stroke} strokeLinecap="round" strokeDasharray={c}
          initial={{ strokeDashoffset: c }} animate={{ strokeDashoffset: c * (1 - p) }} transition={{ duration: 1, ease: [0.22, 1, 0.36, 1] }} />
      </svg>
      <div className="absolute inset-0 grid place-items-center text-center">{children}</div>
    </div>
  );
}

export function Empty({ icon: Icon, title, text, action }) {
  return (
    <div className="flex flex-col items-center px-6 py-12 text-center">
      {Icon && <span className="mb-4 grid h-14 w-14 place-items-center rounded-2xl bg-brand-50 text-brand-700"><Icon size={26} /></span>}
      <h3 className="text-base font-bold">{title}</h3>
      {text && <p className="mt-1 max-w-sm text-sm text-ink-3">{text}</p>}
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}

export const Skeleton = ({ className = "" }) => <div className={`skeleton rounded-xl ${className}`} />;

export function PageHeader({ title, subtitle, right }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 className="text-[26px] font-extrabold leading-tight sm:text-[30px]">{title}</h1>
        {subtitle && <p className="mt-1 text-sm text-ink-3">{subtitle}</p>}
      </div>
      {right}
    </div>
  );
}

export function Field({ label, error, children, hint }) {
  return (
    <label className="block">
      <span className="label">{label}</span>
      {children}
      {error ? <span className="mt-1 block text-xs text-rose-700">{error}</span> : hint ? <span className="mt-1 block text-xs text-ink-3">{hint}</span> : null}
    </label>
  );
}
