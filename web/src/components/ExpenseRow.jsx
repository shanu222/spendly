import { Paperclip } from "lucide-react";
import { money, prettyDate } from "../lib/format";
import { CategoryIcon } from "../lib/icons";
import { useSession } from "../lib/session";
import { useAddExpense } from "./AppShell";

export default function ExpenseRow({ e, showDate = true }) {
  const { categoryById, currency } = useSession();
  const openAdd = useAddExpense();
  const cat = categoryById(e.categoryId);
  return (
    <button type="button" onClick={() => openAdd(e)} className="flex w-full items-center gap-3 rounded-xl px-2 py-2.5 text-left transition hover:bg-paper">
      <CategoryIcon category={cat} size={40} />
      <div className="min-w-0 flex-1">
        <p className="flex items-center gap-1.5 truncate text-[15px] font-semibold">
          {e.merchant || cat?.name || "Expense"}
          {e.receiptUrl && <Paperclip size={13} className="shrink-0 text-ink-3" aria-label="Has receipt" />}
        </p>
        <p className="truncate text-[13px] text-ink-3">{[cat?.name || "Uncategorised", showDate ? prettyDate(e.date) : null, e.note].filter(Boolean).join(" · ")}</p>
      </div>
      <span className="num shrink-0 text-[15px] font-semibold">−{money(e.amount, currency).replace(/^-/, "")}</span>
    </button>
  );
}
