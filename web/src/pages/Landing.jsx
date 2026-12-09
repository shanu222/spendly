import { motion } from "framer-motion";
import { ArrowRight, BellRing, CalendarClock, Camera, Check, ChevronDown, Lock, MessageCircle, PieChart, PiggyBank, ScanLine, Sparkles, Target, Wallet } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router-dom";
import { Logo } from "../components/ui";
import { useSession } from "../lib/session";

const fade = { initial: { opacity: 0, y: 18 }, whileInView: { opacity: 1, y: 0 }, viewport: { once: true, margin: "-60px" }, transition: { duration: 0.6, ease: [0.22, 1, 0.36, 1] } };

function PhoneMock() {
  const rows = [["Imtiaz Supermarket", "Groceries", "4,250", "#16A34A"], ["Careem", "Transport", "860", "#0EA5E9"], ["Netflix", "Subscriptions", "1,100", "#A855F7"], ["Cheezious", "Eating out", "2,340", "#F97316"]];
  return (
    <div className="relative mx-auto w-[290px] rounded-[44px] border-[10px] border-ink bg-paper p-4 shadow-2xl" aria-hidden="true">
      <div className="mx-auto mb-3 h-5 w-24 rounded-full bg-ink" />
      <div className="rounded-3xl bg-brand-900 p-4 text-white">
        <p className="text-[11px] text-brand-200">Safe to spend today</p>
        <p className="font-display text-3xl font-extrabold">Rs 2,480</p>
        <div className="mt-3 h-1.5 rounded-full bg-white/15"><div className="h-full w-[62%] rounded-full bg-brand-400" /></div>
        <p className="mt-1.5 text-[10px] text-white/60">62% of monthly budget used · 12 days left</p>
      </div>
      <div className="mt-3 rounded-2xl bg-white p-2 shadow-card">
        {rows.map(([m, c, a, col]) => (
          <div key={m} className="flex items-center gap-2.5 px-1.5 py-2">
            <span className="h-8 w-8 rounded-lg" style={{ background: `${col}22` }} />
            <div className="flex-1"><p className="text-[12px] font-semibold">{m}</p><p className="text-[10px] text-ink-3">{c}</p></div>
            <p className="num text-[12px] font-semibold">−Rs {a}</p>
          </div>
        ))}
      </div>
      <div className="mt-3 flex items-center gap-2 rounded-2xl bg-sun-100 p-3">
        <Sparkles size={14} className="text-sun-700" />
        <p className="text-[10.5px] leading-snug text-ink-2">Eating out is up 28% this month. Two home-cooked dinners a week saves about Rs 4,000.</p>
      </div>
    </div>
  );
}

const FEATURES = [
  [ScanLine, "Scan any receipt", "Photos, PDFs and screenshots from your bank, card or mobile wallet. Spendly reads the amount, shop, date and items."],
  [PieChart, "See where it went", "Spending by category, day and month, with clear charts you'll actually understand."],
  [Sparkles, "Advice that fits you", "Plain-language tips based on your own spending, each with an estimate of what you'd save."],
  [Wallet, "Budgets that warn you", "Set limits for the categories that matter and see how much is left before you overspend."],
  [Target, "Goals with a plan", "Tell Spendly what you're saving for and it works out how much to put aside each month."],
  [CalendarClock, "Bills and subscriptions", "Rent, utilities and subscriptions in one place, counted in your forecast before they're due."],
  [MessageCircle, "Ask Spendly", "“How much did I spend on fuel last month?” Ask in plain words and get a straight answer."],
  [BellRing, "Safe-to-spend, daily", "One number each morning: what you can spend today and still hit your goals."],
];

const FAQ = [
  ["Do I need to connect my bank?", "No. You add expenses by scanning receipts, uploading payment screenshots or typing them in. Your bank login never touches Spendly."],
  ["What can it read?", "Printed receipts, invoices, PDF bills and screenshots of payments from banking apps, cards and mobile wallets. You always check the details before they're saved."],
  ["Is my data private?", "Your data is only used to run your account. Receipts are stored privately, and you can export or delete everything at any time."],
  ["Which currencies work?", "Spendly works in PKR, USD, EUR, GBP, AED, SAR, INR and more. Choose yours when you sign up."],
  ["Will there be a phone app?", "Spendly already works on your phone's browser and can be added to your home screen. An Android app is on the way."],
];

export default function Landing() {
  const { user } = useSession();
  const [open, setOpen] = useState(0);
  const cta = user ? { to: "/app", label: "Open Spendly" } : { to: "/signup", label: "Start free" };

  return (
    <div className="overflow-x-clip">
      <header className="sticky top-0 z-40 border-b border-line/70 bg-paper/85 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5">
          <Logo />
          <nav className="hidden items-center gap-8 text-sm font-medium text-ink-2 md:flex">
            <a href="#features" className="hover:text-ink">Features</a>
            <a href="#how" className="hover:text-ink">How it works</a>
            <a href="#pricing" className="hover:text-ink">Pricing</a>
            <a href="#faq" className="hover:text-ink">FAQ</a>
          </nav>
          <div className="flex items-center gap-2">
            {!user && <Link to="/login" className="hidden px-3 text-sm font-semibold text-ink-2 hover:text-ink sm:block">Sign in</Link>}
            <Link to={cta.to} className="btn-primary h-10">{cta.label}</Link>
          </div>
        </div>
      </header>

      <section className="relative">
        <div className="absolute inset-x-0 top-0 -z-10 h-[560px] bg-gradient-to-b from-brand-50 to-paper" />
        <div className="mx-auto grid max-w-6xl items-center gap-14 px-5 pb-20 pt-14 lg:grid-cols-[1.1fr_1fr] lg:pt-20">
          <motion.div {...fade}>
            <span className="chip bg-white text-brand-800 shadow-card"><Sparkles size={13} /> AI receipt scanning · free to start</span>
            <h1 className="mt-5 text-[42px] font-extrabold leading-[1.04] sm:text-[58px]">
              Know where your money goes. <span className="text-brand-600">Keep more of it.</span>
            </h1>
            <p className="mt-5 max-w-xl text-lg leading-relaxed text-ink-2">
              Snap a receipt or a payment screenshot. Spendly reads it, does the maths and shows you exactly where you can save, without spreadsheets.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Link to={cta.to} className="btn-primary h-12 px-6 text-[15px]">{cta.label} <ArrowRight size={18} /></Link>
              <a href="#how" className="btn-ghost h-12 px-6 text-[15px]">See how it works</a>
            </div>
            <ul className="mt-8 flex flex-wrap gap-x-6 gap-y-2 text-sm text-ink-2">
              {["No bank login needed", "Works in any currency", "Export or delete anytime"].map((t) => <li key={t} className="flex items-center gap-1.5"><Check size={16} className="text-brand-600" />{t}</li>)}
            </ul>
          </motion.div>
          <motion.div {...fade} transition={{ ...fade.transition, delay: 0.15 }} className="relative">
            <div className="absolute left-1/2 top-1/2 -z-10 h-80 w-80 -translate-x-1/2 -translate-y-1/2 rounded-full bg-brand-200/50 blur-3xl" />
            <PhoneMock />
            <div className="absolute -left-2 top-16 hidden rounded-2xl bg-white p-3 shadow-lift sm:block lg:-left-10">
              <p className="flex items-center gap-1.5 text-xs font-semibold text-brand-700"><Camera size={14} /> Receipt read</p>
              <p className="num mt-0.5 text-sm font-bold">Rs 4,250 · Groceries</p>
            </div>
          </motion.div>
        </div>
      </section>

      <section id="features" className="mx-auto max-w-6xl scroll-mt-20 px-5 py-20">
        <motion.div {...fade} className="max-w-2xl">
          <p className="text-sm font-semibold text-brand-700">Everything in one place</p>
          <h2 className="mt-2 text-3xl font-extrabold sm:text-[40px] sm:leading-[1.1]">Built for real life, not accountants</h2>
        </motion.div>
        <div className="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {FEATURES.map(([Icon, t, d], i) => (
            <motion.div key={t} {...fade} transition={{ ...fade.transition, delay: (i % 4) * 0.06 }} className="card p-5">
              <span className="grid h-11 w-11 place-items-center rounded-xl bg-brand-50 text-brand-700"><Icon size={21} /></span>
              <h3 className="mt-4 text-[17px] font-bold">{t}</h3>
              <p className="mt-1.5 text-sm leading-relaxed text-ink-3">{d}</p>
            </motion.div>
          ))}
        </div>
      </section>

      <section id="how" className="scroll-mt-20 bg-ink py-20 text-white">
        <div className="mx-auto max-w-6xl px-5">
          <motion.h2 {...fade} className="max-w-xl text-3xl font-extrabold sm:text-[40px] sm:leading-[1.1]">From receipt to insight in three steps</motion.h2>
          <div className="mt-12 grid gap-8 md:grid-cols-3">
            {[
              ["01", "Snap or upload", "Take a photo of a receipt, or upload a PDF or a screenshot of a bank, card or wallet payment."],
              ["02", "Check and save", "Spendly fills in the amount, shop, date, items and category. Fix anything in a tap and save."],
              ["03", "Spend smarter", "Your dashboard, budgets and tips update instantly, so you always know what's safe to spend."],
            ].map(([n, t, d], i) => (
              <motion.div key={n} {...fade} transition={{ ...fade.transition, delay: i * 0.1 }} className="border-t border-white/15 pt-6">
                <p className="font-display text-sm font-bold text-brand-400">{n}</p>
                <h3 className="mt-3 text-xl font-bold">{t}</h3>
                <p className="mt-2 leading-relaxed text-white/70">{d}</p>
              </motion.div>
            ))}
          </div>
        </div>
      </section>

      <section className="mx-auto max-w-6xl px-5 py-20">
        <div className="card grid items-center gap-8 p-8 md:grid-cols-[auto_1fr] md:p-10">
          <span className="grid h-16 w-16 place-items-center rounded-2xl bg-brand-50 text-brand-700"><Lock size={28} /></span>
          <div>
            <h2 className="text-2xl font-extrabold">Your money, your data</h2>
            <p className="mt-2 max-w-3xl leading-relaxed text-ink-2">Spendly never asks for your bank password. Receipts are stored privately and only used to fill in your expenses. Your data is never sold, and you can download or delete it whenever you like.</p>
          </div>
        </div>
      </section>

      <section id="pricing" className="mx-auto max-w-6xl scroll-mt-20 px-5 pb-20">
        <motion.div {...fade} className="text-center">
          <p className="text-sm font-semibold text-brand-700">Pricing</p>
          <h2 className="mt-2 text-3xl font-extrabold sm:text-[40px]">Start free. Upgrade when it pays for itself.</h2>
        </motion.div>
        <div className="mx-auto mt-12 grid max-w-4xl gap-5 md:grid-cols-2">
          <div className="card p-7">
            <h3 className="text-lg font-bold">Free</h3>
            <p className="mt-1 font-display text-4xl font-extrabold">0<span className="text-base font-medium text-ink-3"> / month</span></p>
            <ul className="mt-6 space-y-3 text-sm">
              {["Unlimited manual expenses", "Receipt and screenshot scanning", "Budgets, goals and bills", "Monthly insights and saving tips", "CSV export"].map((t) => <li key={t} className="flex gap-2"><Check size={17} className="text-brand-600" />{t}</li>)}
            </ul>
            <Link to={cta.to} className="btn-ghost mt-7 w-full">{cta.label}</Link>
          </div>
          <div className="relative rounded-xl2 bg-brand-900 p-7 text-white shadow-lift">
            <span className="chip absolute right-5 top-5 bg-sun-500 text-ink">Coming soon</span>
            <h3 className="text-lg font-bold">Pro</h3>
            <p className="mt-1 font-display text-4xl font-extrabold">Soon<span className="text-base font-medium text-white/60"> · price to be announced</span></p>
            <ul className="mt-6 space-y-3 text-sm">
              {["Everything in Free", "Unlimited AI chat with Ask Spendly", "Monthly PDF money report", "Shared budgets with family", "Priority support"].map((t) => <li key={t} className="flex gap-2"><Check size={17} className="text-brand-400" />{t}</li>)}
            </ul>
            <Link to={cta.to} className="btn mt-7 w-full bg-white text-brand-900 hover:bg-brand-50">Start free today</Link>
          </div>
        </div>
      </section>

      <section id="faq" className="mx-auto max-w-3xl scroll-mt-20 px-5 pb-24">
        <h2 className="text-center text-3xl font-extrabold">Questions</h2>
        <div className="mt-8 divide-y divide-line rounded-xl2 border border-line bg-white">
          {FAQ.map(([q, a], i) => (
            <div key={q}>
              <button type="button" onClick={() => setOpen(open === i ? -1 : i)} className="flex w-full items-center justify-between gap-4 px-5 py-4 text-left font-semibold" aria-expanded={open === i}>
                {q}<ChevronDown size={18} className={`shrink-0 transition ${open === i ? "rotate-180" : ""}`} />
              </button>
              {open === i && <p className="px-5 pb-5 text-[15px] leading-relaxed text-ink-2">{a}</p>}
            </div>
          ))}
        </div>
      </section>

      <section className="px-5 pb-20">
        <div className="mx-auto max-w-6xl overflow-hidden rounded-[32px] bg-brand-800 px-8 py-14 text-center text-white">
          <PiggyBank size={40} className="mx-auto text-brand-400" />
          <h2 className="mx-auto mt-4 max-w-2xl text-3xl font-extrabold sm:text-[40px] sm:leading-[1.1]">Your next receipt could be your first step to saving more</h2>
          <Link to={cta.to} className="btn mt-8 h-12 bg-white px-7 text-[15px] text-brand-900 hover:bg-brand-50">{cta.label} <ArrowRight size={18} /></Link>
        </div>
      </section>

      <footer className="border-t border-line">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-5 py-8 text-sm text-ink-3">
          <Logo />
          <p className="flex flex-wrap items-center gap-4"><Link to="/privacy" className="hover:text-ink">Privacy</Link><Link to="/terms" className="hover:text-ink">Terms</Link><span>© {new Date().getFullYear()} Spendly by Resilience Technologies Labs</span></p>
        </div>
      </footer>
    </div>
  );
}
