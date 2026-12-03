export const CURRENCIES = [
  ["PKR", "Pakistani rupee"], ["USD", "US dollar"], ["EUR", "Euro"], ["GBP", "British pound"], ["AED", "UAE dirham"], ["SAR", "Saudi riyal"],
  ["INR", "Indian rupee"], ["BDT", "Bangladeshi taka"], ["CAD", "Canadian dollar"], ["AUD", "Australian dollar"], ["MYR", "Malaysian ringgit"], ["TRY", "Turkish lira"],
];

/** Formats an amount in minor units (paisa / cents). */
export function money(minor, currency = "PKR", { compact = false, sign = false } = {}) {
  const v = (Number(minor) || 0) / 100;
  const decimals = Math.abs(v) >= 1000 || currency === "PKR" || Number.isInteger(v) ? 0 : 2;
  let s;
  try {
    s = new Intl.NumberFormat("en-US", { style: "currency", currency, currencyDisplay: "narrowSymbol", maximumFractionDigits: compact ? 1 : decimals, minimumFractionDigits: 0, notation: compact && Math.abs(v) >= 10000 ? "compact" : "standard" }).format(v);
  } catch {
    s = `${currency} ${v.toLocaleString("en-US", { maximumFractionDigits: decimals })}`;
  }
  if (currency === "PKR") s = s.replace(/PKR\s?|₨\s?/, "Rs ");
  return sign && v > 0 ? `+${s}` : s;
}

export const toMajor = (minor) => (minor == null ? "" : String(Math.round(Number(minor)) / 100));

export const todayISO = () => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};
export const thisMonth = () => todayISO().slice(0, 7);

export function prettyDate(iso, opts = {}) {
  if (!iso) return "";
  const d = new Date(`${iso}T00:00:00`);
  const t = todayISO();
  if (!opts.full) {
    if (iso === t) return "Today";
    const y = new Date(`${t}T00:00:00`); y.setDate(y.getDate() - 1);
    if (d.getTime() === y.getTime()) return "Yesterday";
  }
  return d.toLocaleDateString("en-GB", { day: "numeric", month: "short", ...(d.getFullYear() !== new Date().getFullYear() || opts.full ? { year: "numeric" } : {}) });
}

export const monthLabel = (m, short = false) => new Date(`${m}-01T00:00:00`).toLocaleDateString("en-GB", { month: short ? "short" : "long", year: short ? undefined : "numeric" });

export function shiftMonth(m, delta) {
  const [y, mo] = m.split("-").map(Number);
  const d = new Date(y, mo - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

export const daysUntil = (iso) => Math.round((new Date(`${iso}T00:00:00`) - new Date(`${todayISO()}T00:00:00`)) / 86400000);

export const PAYMENT_METHODS = [["cash", "Cash"], ["card", "Card"], ["bank_transfer", "Bank transfer"], ["wallet", "Mobile wallet"]];
